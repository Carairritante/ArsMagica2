package am2.client.vfx;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import cpw.mods.fml.relauncher.ReflectionHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;

import java.lang.reflect.Field;

/**
 * The cloud of a released Storm, and the darker sky while a Storm or a Tornado is alive. Client only.
 * Channeling a Silver spell no longer changes the sky or drops anything (30/12/2026).
 */
@SideOnly(Side.CLIENT)
public final class StormSkyVFX {
    private static final float[] ANIME_WHITE = {.88f, .96f, 1};
    private static final float[] ANIME_BLUE = {.20f, .65f, 1};
    private static double viewX, viewY, viewZ, viewRX, viewRZ, viewUX, viewUY, viewUZ;
    private static final net.minecraftforge.client.IRenderHandler NO_RAIN = new net.minecraftforge.client.IRenderHandler() {
        @Override public void render(float partial, net.minecraft.client.multiplayer.WorldClient world, Minecraft mc) {}
    };
    private static net.minecraftforge.client.IRenderHandler naturalRain;
    private static boolean rainHidden;

	// Precomputed static trigonometry lookup table for 24-segment radial fans (Zero CPU trig calls per frame!)
	private static final double[] GLOW_COS = new double[25];
	private static final double[] GLOW_SIN = new double[25];
	static {
		for (int i = 0; i <= 24; i++) {
			GLOW_COS[i] = Math.cos(i * Math.PI / 12.0);
			GLOW_SIN[i] = Math.sin(i * Math.PI / 12.0);
		}
	}

	private static void glowEllipse(Tessellator t, double x, double y, double z,
			double width, double height, float[] color, float alpha) {
		if (alpha <= .001f) return;
		for (int i = 0; i < 24; i++) {
			double cosA = GLOW_COS[i], sinA = GLOW_SIN[i];
			double cosB = GLOW_COS[i + 1], sinB = GLOW_SIN[i + 1];
			t.setColorRGBA_F(color[0], color[1], color[2], alpha); t.addVertex(x, y, z);
			t.setColorRGBA_F(color[0], color[1], color[2], 0);
			t.addVertex(x + viewRX * cosA * width + viewUX * sinA * height,
					y + viewUY * sinA * height,
					z + viewRZ * cosA * width + viewUZ * sinA * height);
			t.addVertex(x + viewRX * cosB * width + viewUX * sinB * height,
					y + viewUY * sinB * height,
					z + viewRZ * cosB * width + viewUZ * sinB * height);
		}
	}

    /** Camera-facing ribbon with a bright spine, transparent edges and a fading tail. */
    private static void lightTrail(Tessellator t, double ax, double ay, double az,
            double bx, double by, double bz, double width, float[] color, float alpha) {
        double dx = bx - ax, dy = by - ay, dz = bz - az;
        double mx = (ax + bx) * .5 - viewX, my = (ay + by) * .5 - viewY, mz = (az + bz) * .5 - viewZ;
        double nx = dz * my - dy * mz, ny = dx * mz - dz * mx, nz = dy * mx - dx * my;
        double len = Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < .00001) return;
        nx *= width / len; ny *= width / len; nz *= width / len;
        for (int side = -1; side <= 1; side += 2) {
            t.setColorRGBA_F(color[0], color[1], color[2], alpha); t.addVertex(ax, ay, az);
            t.setColorRGBA_F(color[0], color[1], color[2], alpha * .75f); t.addVertex(bx, by, bz);
            t.setColorRGBA_F(color[0], color[1], color[2], 0); t.addVertex(bx + nx * side, by + ny * side, bz + nz * side);
            t.setColorRGBA_F(color[0], color[1], color[2], alpha); t.addVertex(ax, ay, az);
            t.setColorRGBA_F(color[0], color[1], color[2], 0); t.addVertex(bx + nx * side, by + ny * side, bz + nz * side);
            t.addVertex(ax + nx * side, ay + ny * side, az + nz * side);
        }
    }

    private static double catmull(double a, double b, double c, double d, double f) {
        return .5 * ((2 * b) + (-a + c) * f + (2 * a - 5 * b + 4 * c - d) * f * f
                + (-a + 3 * b - 3 * c + d) * f * f * f);
    }

    private static void smoothLightning(Tessellator t, double[] x, double[] y, double[] z, float alpha) {
        for (int i = 0; i < x.length - 1; i++) {
            int p = Math.max(0, i - 1), n = Math.min(x.length - 1, i + 2);
            for (int step = 0; step < 3; step++) {
                double f = step / 3.0, g = (step + 1) / 3.0;
                double ax = catmull(x[p], x[i], x[i+1], x[n], f), bx = catmull(x[p], x[i], x[i+1], x[n], g);
                double ay = catmull(y[p], y[i], y[i+1], y[n], f), by = catmull(y[p], y[i], y[i+1], y[n], g);
                double az = catmull(z[p], z[i], z[i+1], z[n], f), bz = catmull(z[p], z[i], z[i+1], z[n], g);
                lightTrail(t, ax, ay, az, bx, by, bz, 1.05, ANIME_BLUE, alpha * .25f);
                lightTrail(t, ax, ay, az, bx, by, bz, .24, ANIME_BLUE, alpha * .7f);
                lightTrail(t, ax, ay, az, bx, by, bz, .085, ANIME_WHITE, alpha);
            }
        }
    }

    private static World renderedWorld;
    private static GameSettings renderedSettings;
    private static boolean naturalClouds;
    private static final float[] naturalWeather = new float[4];
    private static final Field[] WEATHER_FIELDS = {
        ReflectionHelper.findField(World.class, "prevRainingStrength", "field_73003_n"),
        ReflectionHelper.findField(World.class, "rainingStrength", "field_73004_o"),
        ReflectionHelper.findField(World.class, "prevThunderingStrength", "field_73018_p"),
        ReflectionHelper.findField(World.class, "thunderingStrength", "field_73017_q")
    };

    private StormSkyVFX() {}

    /** Overlay weather only while drawing; restore all four exact natural values afterwards. */
    public static void beginRender() {
        endRender();
        Minecraft mc = Minecraft.getMinecraft();
        boolean liveStorm=OrbitalStormVFX.hasActiveStorms();
        float tornado=TornadoVFX.skyStrength();
        boolean liveTornado=tornado>0;
        if(mc.theWorld==null||(!liveStorm&&!liveTornado))return;
        renderedWorld = mc.theWorld;
        renderedSettings = mc.gameSettings; naturalClouds = renderedSettings.clouds;
        if (liveStorm || tornado > .06f) renderedSettings.clouds = false;
        try {
            for (int i = 0; i < WEATHER_FIELDS.length; i++) naturalWeather[i] = WEATHER_FIELDS[i].getFloat(renderedWorld);
            for (int i = 0; i < WEATHER_FIELDS.length; i++)
                WEATHER_FIELDS[i].setFloat(renderedWorld, Math.max(naturalWeather[i], tornado));
            if (liveTornado && naturalWeather[1] <= 0 && !TornadoVFX.bringsRain()) {
                // the sky darkens, but its rain is not drawn: it costs more frames than the tornado
                naturalRain = renderedWorld.provider.getWeatherRenderer();
                renderedWorld.provider.setWeatherRenderer(NO_RAIN);
                rainHidden = true;
            }
        } catch (IllegalAccessException exception) {
            endRender();
            throw new IllegalStateException("Cannot apply temporary storm weather", exception);
        }
    }

    public static void endRender() {
        if (renderedWorld == null) return;
        try {
            for (int i = 0; i < WEATHER_FIELDS.length; i++) WEATHER_FIELDS[i].setFloat(renderedWorld, naturalWeather[i]);
            if (rainHidden) renderedWorld.provider.setWeatherRenderer(naturalRain);
            rainHidden = false;
            naturalRain = null;
        } catch (IllegalAccessException exception) {
            throw new IllegalStateException("Cannot restore storm weather", exception);
        } finally {
            if (renderedSettings != null) renderedSettings.clouds = naturalClouds;
            renderedSettings = null; renderedWorld = null;
        }
    }

    private static final double[] activeArcX=new double[9],activeArcY=new double[9],activeArcZ=new double[9];

    private static final int[] stormLobeOrder=new int[12];
    private static final double[] stormLobeX=new double[12],stormLobeZ=new double[12],stormLobeDistance=new double[12];

    // Reusable vertex grid cache for cloudMass / stormEllipsoid so each (row, slice) vertex is
    // evaluated once instead of 6x per quad (~85% fewer trig/pow calls and zero GC allocations).
    private static final int CLOUD_GRID_CAP = 32 * 16;
    private static final double[] cloudVX = new double[CLOUD_GRID_CAP];
    private static final double[] cloudVY = new double[CLOUD_GRID_CAP];
    private static final double[] cloudVZ = new double[CLOUD_GRID_CAP];
    private static final float[] cloudVR = new float[CLOUD_GRID_CAP];
    private static final float[] cloudVG = new float[CLOUD_GRID_CAP];
    private static final float[] cloudVB = new float[CLOUD_GRID_CAP];
    private static final float[] cloudVA = new float[CLOUD_GRID_CAP];

    private static final float[] STORM_HEAVY_BLUE = {.36f, .76f, 1.0f};
    private static final float[] STORM_HEAVY_WHITE = {.95f, .99f, 1.0f};

    private static double fastPow22(double x) {
        if (x <= 0) return 0;
        double x2 = x * x;
        double x4 = x2 * x2;
        double x8 = x4 * x4;
        double x16 = x8 * x8;
        return x16 * x4 * x2;
    }

    /** Cloud geometry is fixed in world space; only draw order depends on the camera. */
    private static void cloudMass(Tessellator t,double cx,double deck,double cz,float alpha,double time,
            int puffs,double scale,double tipY){
        int quality=Minecraft.getMinecraft().gameSettings.particleSetting;
        int slices=quality==0?24:quality==1?18:12,rows=quality==0?10:quality==1?8:6;
        int mainSlices=quality==0?24:quality==1?18:14,mainRows=quality==0?10:quality==1?8:6;
        int lobeSlices=quality==0?12:10,lobeRows=quality==0?6:5;
        stormEllipsoid(t,cx,deck+2,cz,43*scale,9*scale,38*scale,time,0,alpha*.95f,mainSlices,mainRows);
        int count=Math.min(quality==0?6:quality==1?4:3,puffs);
        for(int i=0;i<count;i++){
            double a=i*Math.PI*2/count+time*.16,r=(33+Math.sin(i*2.7)*4)*scale;
            stormLobeX[i]=cx+Math.cos(a)*r;stormLobeZ[i]=cz+Math.sin(a)*r;
            stormLobeDistance[i]=(stormLobeX[i]-viewX)*(stormLobeX[i]-viewX)+(stormLobeZ[i]-viewZ)*(stormLobeZ[i]-viewZ);
            stormLobeOrder[i]=i;
        }
        for(int i=1;i<count;i++){
            int item=stormLobeOrder[i],j=i-1;
            while(j>=0&&stormLobeDistance[stormLobeOrder[j]]<stormLobeDistance[item]){stormLobeOrder[j+1]=stormLobeOrder[j];j--;}
            stormLobeOrder[j+1]=item;
        }
        for(int draw=0;draw<count;draw++){
            int i=stormLobeOrder[draw];double size=(11+Math.sin(i*1.7)*2)*scale;
            stormEllipsoid(t,stormLobeX[i],deck+Math.sin(i*2.4+time*.2)*2,stormLobeZ[i],
                    size,7.2*scale,size*.92,time,i+1,alpha*.92f,lobeSlices,lobeRows);
        }
        emitFunnelMesh(t,cx,tipY,deck,cz,time,scale,alpha,slices,rows,false);
        if(quality<2){
            // Thin outer vapour skirt with lighter tessellation for organic heavy-storm edges.
            emitFunnelMesh(t,cx,tipY,deck,cz,time,scale,alpha,Math.max(12,slices-4),Math.max(6,rows-2),true);
        }
    }

    private static double funnelRadius(double f,double a,double time,double scale){
        double r=1.35+(30*scale-1.35)*Math.pow(f,1.75);
        return r*(1+.065*Math.sin(a*6+f*13-time*1.2)+.025*Math.sin(a*11-f*8+time*.6));
    }

    private static void emitFunnelMesh(Tessellator t,double cx,double tip,double deck,double cz,
            double time,double scale,float alpha,int slices,int rows,boolean vapour){
        int stride=slices+1;
        double height=Math.max(1,deck-tip);
        double bendTime=Math.sin(time*.18)*1.1;
        for(int row=0;row<=rows;row++){
            double f=row/(double)rows;
            double y=tip+height*f;
            double rBase=1.35+(30*scale-1.35)*Math.pow(f,1.75);
            double slope=(30*scale-1.35)*1.75*Math.pow(Math.max(1e-4,f),.75)/height;
            double invNormal=1.0/Math.sqrt(1+slope*slope);
            double ny=-slope*invNormal;
            double bend=Math.sin(f*Math.PI)*bendTime;
            int rowBase=row*stride;
            for(int i=0;i<=slices;i++){
                double angle=i*Math.PI*2/slices;
                double ca=Math.cos(angle),sa=Math.sin(angle);
                double r=rBase*(1+.065*Math.sin(angle*6+f*13-time*1.2)+.025*Math.sin(angle*11-f*8+time*.6))*(vapour?1.08:1.0);
                double nx=ca*invNormal,nz=sa*invNormal;
                float density;
                if(vapour){
                    double s=Math.max(0,Math.sin(angle*5+f*14-time*1.15));
                    density=(float)(.21*s*s);
                }else{
                    // Soft fade near the narrow tip and dense brooding wall near the cloud deck
                    density=(float)(.52+.30*f);
                }
                int idx=rowBase+i;
                cloudVX[idx]=cx+ca*r+bend;
                cloudVY[idx]=y;
                cloudVZ[idx]=cz+sa*r;
                writeStormShade(idx,nx,ny,nz,angle+f*4,time,alpha*density);
            }
        }
        emitCloudGridTriangles(t,rows,slices,stride);
    }

    private static void stormEllipsoid(Tessellator t,double x,double y,double z,double rx,double ry,double rz,
            double time,int seed,float alpha,int slices,int rows){
        int stride=slices+1;
        for(int j=0;j<=rows;j++){
            double p=-Math.PI/2+j*Math.PI/rows;
            double cp=Math.cos(p),sp=Math.sin(p);
            int rowBase=j*stride;
            for(int i=0;i<=slices;i++){
                double a=i*Math.PI*2/slices;
                double ca=Math.cos(a),sa=Math.sin(a);
                double nx=cp*ca,ny=sp,nz=cp*sa;
                double billow=1+.045*Math.sin(a*5+p*4+seed)+.025*Math.sin(a*9-p*6-time*.35+seed);
                int idx=rowBase+i;
                cloudVX[idx]=x+nx*rx*billow;
                cloudVY[idx]=y+ny*ry*billow;
                cloudVZ[idx]=z+nz*rz*billow;
                writeStormShade(idx,nx,ny,nz,a+seed,time,alpha);
            }
        }
        emitCloudGridTriangles(t,rows,slices,stride);
    }

    private static void emitCloudGridTriangles(Tessellator t,int rows,int slices,int stride){
        for(int row=0;row<rows;row++){
            int r0=row*stride;
            int r1=(row+1)*stride;
            for(int i=0;i<slices;i++){
                int a=r0+i,b=r1+i,c=r1+i+1,d=r0+i+1;
                t.setColorRGBA_F(cloudVR[a],cloudVG[a],cloudVB[a],cloudVA[a]); t.addVertex(cloudVX[a],cloudVY[a],cloudVZ[a]);
                t.setColorRGBA_F(cloudVR[b],cloudVG[b],cloudVB[b],cloudVA[b]); t.addVertex(cloudVX[b],cloudVY[b],cloudVZ[b]);
                t.setColorRGBA_F(cloudVR[c],cloudVG[c],cloudVB[c],cloudVA[c]); t.addVertex(cloudVX[c],cloudVY[c],cloudVZ[c]);
                t.setColorRGBA_F(cloudVR[a],cloudVG[a],cloudVB[a],cloudVA[a]); t.addVertex(cloudVX[a],cloudVY[a],cloudVZ[a]);
                t.setColorRGBA_F(cloudVR[c],cloudVG[c],cloudVB[c],cloudVA[c]); t.addVertex(cloudVX[c],cloudVY[c],cloudVZ[c]);
                t.setColorRGBA_F(cloudVR[d],cloudVG[d],cloudVB[d],cloudVA[d]); t.addVertex(cloudVX[d],cloudVY[d],cloudVZ[d]);
            }
        }
    }

    private static void writeStormShade(int idx,double nx,double ny,double nz,double phase,double time,float alpha){
        double shade=.22+.78*Math.max(0,-nx*.4+ny*.65+nz*.55);
        double flash=fastPow22(Math.max(0,Math.sin(time*2.3+phase*1.3)))*.16;
        cloudVR[idx]=(float)Math.min(1.0,.022+shade*.068+flash*.52);
        cloudVG[idx]=(float)Math.min(1.0,.032+shade*.092+flash*.78);
        cloudVB[idx]=(float)Math.min(1.0,.052+shade*.135+flash);
        cloudVA[idx]=alpha;
    }

    private static void stormFunnelLight(Tessellator t,double x,double tip,double deck,double z,
            double time,float alpha,double scale){
        // The neck touches the original 20-block casting pillar exactly.
        double bottom=tip-20.035;
        lightTrail(t,x,bottom+.1,z,x,deck-2,z,.88,STORM_HEAVY_BLUE,alpha*.14f);
        lightTrail(t,x,bottom+.1,z,x,deck-2,z,.22,STORM_HEAVY_BLUE,alpha*.34f);
        lightTrail(t,x,bottom+.1,z,x,deck-2,z,.06,STORM_HEAVY_WHITE,alpha*.58f);
        int steps = 20;
        for(int arm=0;arm<3;arm++)for(int i=0;i<steps;i++){
            double f=i/(double)steps,g=(i+1)/(double)steps,a=arm*Math.PI*2/3+f*Math.PI*4-time*1.15,b=arm*Math.PI*2/3+g*Math.PI*4-time*1.15;
            double r0=funnelRadius(f,a,time,scale)*1.035,r1=funnelRadius(g,b,time,scale)*1.035;
            double ax=x+Math.cos(a)*r0,az=z+Math.sin(a)*r0,bx=x+Math.cos(b)*r1,bz=z+Math.sin(b)*r1;
            float glow=alpha*(float)(.10+.12*f);
            lightTrail(t,ax,tip+(deck-tip)*f,az,bx,tip+(deck-tip)*g,bz,.55,STORM_HEAVY_BLUE,glow);
            lightTrail(t,ax,tip+(deck-tip)*f,az,bx,tip+(deck-tip)*g,bz,.065,STORM_HEAVY_WHITE,glow*.72f);
        }
        glowEllipse(t,x,tip+.1,z,2.4,2.4,STORM_HEAVY_BLUE,alpha*.22f);
    }

    /** Shared cloud artwork for the actual, packet-synchronized Storm after release. */
    public static void renderActiveStormCanopy(Minecraft mc,Tessellator t,double x,double deck,double z,
            double camX,double camY,double camZ,float alpha,double time,boolean overcharged){
        Entity camera=mc.renderViewEntity!=null?mc.renderViewEntity:mc.thePlayer;
        if(camera==null)return;
        double yaw=Math.toRadians(camera.rotationYaw),pitch=Math.toRadians(camera.rotationPitch);
        viewX=camX;viewY=camY;viewZ=camZ;viewRX=Math.cos(yaw);viewRZ=Math.sin(yaw);
        viewUX=-Math.sin(yaw)*Math.sin(pitch);viewUY=Math.cos(pitch);viewUZ=Math.cos(yaw)*Math.sin(pitch);
        GL11.glPushMatrix();
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT|GL11.GL_COLOR_BUFFER_BIT|GL11.GL_DEPTH_BUFFER_BIT
                |GL11.GL_CURRENT_BIT|GL11.GL_TEXTURE_BIT|GL11.GL_LIGHTING_BIT);
        try{
            GL11.glTranslated(-camX,-camY,-camZ);GL11.glShadeModel(GL11.GL_SMOOTH);
            GL11.glDisable(GL11.GL_TEXTURE_2D);GL11.glEnable(GL11.GL_CULL_FACE);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE_MINUS_SRC_ALPHA);
            t.startDrawing(GL11.GL_TRIANGLES);
            cloudMass(t,x,deck,z,alpha,time,mc.gameSettings.particleSetting==0?6:4,overcharged?1.45:1.22,deck-43.965);
            t.draw();GL11.glDisable(GL11.GL_CULL_FACE);GL11.glBlendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE);
            t.startDrawing(GL11.GL_TRIANGLES);
            stormFunnelLight(t,x,deck-43.965,deck,z,time,alpha,overcharged?1.45:1.22);
            double cycle=time*2,phase=cycle-Math.floor(cycle),seed=Math.floor(cycle);
            float pulse=alpha*(float)Math.sin(phase*Math.PI);
            int arcs=mc.gameSettings.particleSetting>=2?1:overcharged?3:2;
            for(int arc=0;arc<arcs;arc++){
                double a=arc*2.1+seed*.71,b=a+1.8;
                double ax=x+Math.cos(a)*34,az=z+Math.sin(a)*29,bx=x+Math.cos(b)*34,bz=z+Math.sin(b)*29;
                for(int k=0;k<9;k++){
                    double f=k/8.0,jitter=Math.sin(f*Math.PI);
                    activeArcX[k]=ax+(bx-ax)*f+Math.sin(k*2.3+seed+arc*7)*3*jitter;
                    activeArcY[k]=deck-2+Math.sin(k*1.3+seed)*1.7;
                    activeArcZ[k]=az+(bz-az)*f+Math.cos(k*2.7+seed+arc*7)*3*jitter;
                }
                smoothLightning(t,activeArcX,activeArcY,activeArcZ,pulse);
            }
            t.draw();
        }finally{GL11.glPopAttrib();GL11.glPopMatrix();}
    }
}
