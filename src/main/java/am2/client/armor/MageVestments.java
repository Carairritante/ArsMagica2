package am2.client.armor;

import am2.api.spell.enums.Affinity;
import am2.client.vfx.CastingAnimationState;
import am2.playerextensions.AffinityData;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumAction;
import net.minecraft.item.ItemStack;
import org.lwjgl.opengl.GL11;

/** Client presentation only. No item tags, custom packets or player renderer replacement. */
@SideOnly(Side.CLIENT)
public final class MageVestments extends ModelBiped implements MageMesh.Sink {
    private static final MageVestments[] PIECES=new MageVestments[4];
    private final MageMesh mesh;
    private boolean overlay;

    private MageVestments(int slot) {
        mesh=new MageMesh(slot);
    }

    public static ModelBiped forPiece(int slot) {
        if(slot<0 || slot>=PIECES.length) return null;
        if(PIECES[slot]==null) PIECES[slot]=new MageVestments(slot);
        return PIECES[slot];
    }

    private static int accent(Entity entity) {
        AffinityData data=entity instanceof EntityPlayer ? AffinityData.For((EntityPlayer)entity) : null;
        Affinity[] affinities=data==null ? null : data.getHighestAffinities();
        if(affinities!=null) {
            for(Affinity a:affinities) {
                if(a!=null && a!=Affinity.NONE) return a.color | 0x202020;
            }
        }
        return 0x52e8d2;
    }

    private void follow(int bone,ModelRenderer part) {
        mesh.joint[bone].set(part.rotationPointX,part.rotationPointY,part.rotationPointZ,
                part.rotateAngleX,part.rotateAngleY,part.rotateAngleZ);
    }

    @Override
    public void render(Entity who,float gait,float amount,float age,float yaw,float pitch,float scale) {
        if(who==null) return;
        isSneak=who.isSneaking();
        isRiding=who.isRiding();
        heldItemLeft=heldItemRight=0;
        aimedBow=false;
        float cast=0;
        if(who instanceof EntityLivingBase) {
            EntityLivingBase living=(EntityLivingBase)who;
            ItemStack held=living.getHeldItem();
            if(held!=null) {
                heldItemRight=1;
                if(who instanceof EntityPlayer && ((EntityPlayer)who).getItemInUseCount()>0) {
                    EnumAction action=held.getItemUseAction();
                    if(action==EnumAction.block) heldItemRight=3;
                    if(action==EnumAction.bow) aimedBow=true;
                }
                cast=CastingAnimationState.getOpenProgress(living,held,age-who.ticksExisted);
            }
        }
        setRotationAngles(gait,amount,age,yaw,pitch,scale,who);
        follow(MagePattern.HEAD,bipedHead);
        follow(MagePattern.BODY,bipedBody);
        follow(MagePattern.RIGHT,bipedRightArm);
        follow(MagePattern.LEFT,bipedLeftArm);
        follow(MagePattern.RLEG,bipedRightLeg);
        follow(MagePattern.LLEG,bipedLeftLeg);
        mesh.drape(age,gait,amount,isSneak,isRiding,cast);
        int color=accent(who);
        float bx=OpenGlHelper.lastBrightnessX, by=OpenGlHelper.lastBrightnessY;
        overlay=GL11.glGetInteger(GL11.GL_DEPTH_FUNC)==GL11.GL_EQUAL;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT | GL11.GL_LIGHTING_BIT);
        GL11.glPushMatrix();
        try {
            GL11.glScalef(scale,scale,scale);
            if(!overlay) {
                GL11.glDisable(GL11.GL_TEXTURE_2D);
                GL11.glDisable(GL11.GL_LIGHTING);
            }
            batch(false,color,cast);
            if(!overlay && cast>0) {
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,
                        bx+(240-bx)*cast,by+(240-by)*cast);
            }
            batch(true,color,cast);
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,bx,by);
        }
    }

    private void batch(boolean trim,int accent,double cast) {
        Tessellator.instance.startDrawingQuads();
        try {
            mesh.draw(this,trim,accent,cast);
        } finally {
            Tessellator.instance.draw();
        }
    }

    @Override
    public void tint(int rgb,double shade) {
        if(!overlay) Tessellator.instance.setColorOpaque(Math.min(255,(int)((rgb>>16)*shade)),
                Math.min(255,(int)(((rgb>>8)&255)*shade)),Math.min(255,(int)((rgb&255)*shade)));
    }

    @Override
    public void vertex(double x,double y,double z,int corner) {
        if(overlay) Tessellator.instance.addVertexWithUV(x,y,z,corner==0||corner==3?0:1,corner<2?0:1);
        else Tessellator.instance.addVertex(x,y,z);
    }
}
