package am2.client.telekinesis;

import am2.AMCore;
import cpw.mods.fml.relauncher.ReflectionHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBox;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RendererLivingEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * A creature torn apart by the Colossus Hand (TK_FX, kind DISMEMBER): its own body, part by part, from its own
 * model and texture, flies off, tumbles, bounces and fades, in a spray of blood. Only the client's picture: nothing
 * of this exists in the world. Anything odd about a model (other mods') just makes fewer pieces, never a crash.
 */
final class HandGibs {
	private static final int LIFE = 90, FADE = 15, MAX_GIBS = 64, MAX_PARTS = 16, TRIES = 10;
	private static final float PIXEL = 0.0625F;

	private static final class Request {
		int entity, colour, tries;
	}

	private static final class Gib {
		ModelRenderer part;
		ResourceLocation texture;
		double x, y, z, px, py, pz, vx, vy, vz;
		float yaw, scale, rx, ry, rz, spinX, spinY, spinZ;
		int age;
		boolean rest;
	}

	private static final List<Request> PENDING = new ArrayList<Request>();
	private static final List<Gib> GIBS = new ArrayList<Gib>();
	private static final Random RANDOM = new Random();
	private static Field modelField;
	private static Method textureMethod;
	private static boolean reflectionFailed;

	private HandGibs(){}

	/** TK_FX packet: this creature is torn apart. May come from the network thread. */
	static void request(int entity, int colour){
		Request request = new Request();
		request.entity = entity;
		request.colour = colour;
		synchronized (PENDING){
			PENDING.add(request);
		}
	}

	static void clear(){
		synchronized (PENDING){
			PENDING.clear();
		}
		GIBS.clear();
	}

	static void tick(Minecraft mc){
		World world = mc.theWorld;
		if (world == null){
			clear();
			return;
		}
		List<Request> todo;
		synchronized (PENDING){
			todo = new ArrayList<Request>(PENDING);
			PENDING.clear();
		}
		for (Request request : todo){
			Entity body = world.getEntityByID(request.entity);
			if (body instanceof EntityLivingBase){
				try {
					spawn(mc, world, (EntityLivingBase)body);
				} catch (Throwable t){
					// a strange model: no pieces, but the blood still flies
				}
			}else if (++request.tries < TRIES){
				synchronized (PENDING){
					PENDING.add(request);
				}
			}
		}
		for (Iterator<Gib> it = GIBS.iterator(); it.hasNext(); ){
			Gib gib = it.next();
			if (++gib.age > LIFE){
				it.remove();
				continue;
			}
			move(world, gib);
			if (gib.age < 30 && gib.age % (AMCore.config.LowGFX() ? 4 : 2) == 0)
				world.spawnParticle("reddust", gib.x, gib.y, gib.z, 0, 0, 0);
		}
	}

	private static void spawn(Minecraft mc, World world, EntityLivingBase body){
		double cx = body.posX, cy = body.posY + body.height / 2, cz = body.posZ;
		int blood = AMCore.config.LowGFX() ? 12 : 26;
		for (int i = 0; i < blood; i++)
			world.spawnParticle("reddust", cx + (RANDOM.nextDouble() - 0.5D) * body.width, cy + (RANDOM.nextDouble() - 0.5D) * body.height,
					cz + (RANDOM.nextDouble() - 0.5D) * body.width, 0, 0, 0);
		List<ModelRenderer> parts = partsOf(body);
		ResourceLocation texture = textureOf(body);
		if (!parts.isEmpty() && texture != null){
			float scale = scaleOf(body, parts);
			float yaw = body.renderYawOffset;
			double turn = Math.toRadians(180.0D - yaw), cos = Math.cos(turn), sin = Math.sin(turn);
			int keep = AMCore.config.LowGFX() ? Math.max(1, parts.size() / 2) : parts.size();
			for (int i = 0; i < keep; i++){
				ModelRenderer part = parts.get(i);
				// where the model draws this part: feet, turned to the body, upside down in its own frame
				double lx = -part.rotationPointX * PIXEL * scale, ly = (24.0F - part.rotationPointY) * PIXEL * scale, lz = part.rotationPointZ * PIXEL * scale;
				double wx = lx * cos + lz * sin, wz = -lx * sin + lz * cos;
				Gib gib = new Gib();
				gib.part = part;
				gib.texture = texture;
				gib.scale = scale;
				gib.yaw = yaw;
				gib.px = gib.x = body.posX + wx;
				gib.py = gib.y = body.posY + ly;
				gib.pz = gib.z = body.posZ + wz;
				double out = Math.sqrt(wx * wx + wz * wz);
				double dx = out > 0.05D ? wx / out : RANDOM.nextDouble() - 0.5D, dz = out > 0.05D ? wz / out : RANDOM.nextDouble() - 0.5D;
				double speed = 0.25D + RANDOM.nextDouble() * 0.25D;
				gib.vx = dx * speed + (RANDOM.nextDouble() - 0.5D) * 0.12D;
				gib.vz = dz * speed + (RANDOM.nextDouble() - 0.5D) * 0.12D;
				gib.vy = 0.22D + RANDOM.nextDouble() * 0.25D;
				gib.spinX = (RANDOM.nextFloat() - 0.5F) * 40.0F;
				gib.spinY = (RANDOM.nextFloat() - 0.5F) * 40.0F;
				gib.spinZ = (RANDOM.nextFloat() - 0.5F) * 40.0F;
				GIBS.add(gib);
			}
			while (GIBS.size() > MAX_GIBS) GIBS.remove(0);
		}
		// the body is gone at once; your own stays so that the death screen works
		if (body != mc.thePlayer) body.setDead();
	}

	private static void move(World world, Gib gib){
		gib.px = gib.x;
		gib.py = gib.y;
		gib.pz = gib.z;
		gib.rx += gib.spinX;
		gib.ry += gib.spinY;
		gib.rz += gib.spinZ;
		if (gib.rest) return;
		gib.vy -= 0.04D;
		double nx = gib.x + gib.vx, ny = gib.y + gib.vy, nz = gib.z + gib.vz;
		if (solid(world, nx, gib.y, gib.z)){
			gib.vx = -gib.vx * 0.5D;
			nx = gib.x;
		}
		if (solid(world, gib.x, gib.y, nz)){
			gib.vz = -gib.vz * 0.5D;
			nz = gib.z;
		}
		if (solid(world, nx, ny - 0.1D, nz)){
			if (gib.vy < -0.15D){
				gib.vy = -gib.vy * 0.35D;
				gib.vx *= 0.7D;
				gib.vz *= 0.7D;
				gib.spinX *= 0.5F;
				gib.spinY *= 0.5F;
				gib.spinZ *= 0.5F;
			}else{
				gib.vx = gib.vy = gib.vz = 0;
				gib.spinX = gib.spinY = gib.spinZ = 0;
				gib.rest = true;
			}
			ny = gib.y;
		}
		gib.x = nx;
		gib.y = ny;
		gib.z = nz;
		gib.vx *= 0.98D;
		gib.vz *= 0.98D;
	}

	private static boolean solid(World world, double x, double y, double z){
		return world.getBlock(MathHelper.floor_double(x), MathHelper.floor_double(y), MathHelper.floor_double(z)).getMaterial().blocksMovement();
	}

	// ------------------------------------------------------------------ the body's model

	/** The parts of the body's model that are not part of another: head, torso, arms, legs, tentacles... */
	private static List<ModelRenderer> partsOf(EntityLivingBase body){
		List<ModelRenderer> out = new ArrayList<ModelRenderer>();
		if (reflectionFailed) return out;
		try {
			Render render = RenderManager.instance.getEntityRenderObject(body);
			if (!(render instanceof RendererLivingEntity)) return out;
			if (modelField == null) modelField = ReflectionHelper.findField(RendererLivingEntity.class, "mainModel", "field_77045_g");
			Object model = modelField.get(render);
			if (!(model instanceof ModelBase)) return out;
			List<Object> children = new ArrayList<Object>();
			for (Object o : ((ModelBase)model).boxList)
				if (o instanceof ModelRenderer) collect((ModelRenderer)o, children);
			for (Object o : ((ModelBase)model).boxList){
				if (!(o instanceof ModelRenderer) || children.contains(o)) continue;
				ModelRenderer part = (ModelRenderer)o;
				if (part.showModel && !part.isHidden && part.cubeList != null && !part.cubeList.isEmpty() && out.size() < MAX_PARTS) out.add(part);
			}
		} catch (Throwable t){
			reflectionFailed = true;
		}
		return out;
	}

	private static void collect(ModelRenderer part, List<Object> children){
		if (part.childModels == null) return;
		for (Object child : part.childModels){
			if (children.contains(child)) continue;
			children.add(child);
			if (child instanceof ModelRenderer) collect((ModelRenderer)child, children);
		}
	}

	private static ResourceLocation textureOf(EntityLivingBase body){
		if (reflectionFailed) return null;
		try {
			Render render = RenderManager.instance.getEntityRenderObject(body);
			if (render == null) return null;
			if (textureMethod == null){
				textureMethod = ReflectionHelper.findMethod(Render.class, null, new String[]{"getEntityTexture", "func_110775_a"}, Entity.class);
				textureMethod.setAccessible(true);
			}
			Object texture = textureMethod.invoke(render, body);
			return texture instanceof ResourceLocation ? (ResourceLocation)texture : null;
		} catch (Throwable t){
			reflectionFailed = true;
			return null;
		}
	}

	/** Models drawn much bigger than they are (a ghast) get their pieces blown up to match; the rest as they are. */
	private static float scaleOf(EntityLivingBase body, List<ModelRenderer> parts){
		float low = Float.MAX_VALUE, high = -Float.MAX_VALUE;
		for (ModelRenderer part : parts){
			for (Object o : part.cubeList){
				if (!(o instanceof ModelBox)) continue;
				ModelBox box = (ModelBox)o;
				low = Math.min(low, part.rotationPointY + Math.min(box.posY1, box.posY2));
				high = Math.max(high, part.rotationPointY + Math.max(box.posY1, box.posY2));
			}
		}
		if (high <= low) return 1.0F;
		float modelHeight = (high - low) * PIXEL;
		float ratio = body.height / modelHeight;
		return ratio > 1.6F ? Math.min(6.0F, ratio * 0.85F) : 1.0F;
	}

	// ------------------------------------------------------------------ drawing

	static void draw(Minecraft mc, float partialTicks){
		if (GIBS.isEmpty() || mc.theWorld == null) return;
		float prevX = OpenGlHelper.lastBrightnessX, prevY = OpenGlHelper.lastBrightnessY;
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_LIGHTING_BIT);
		try {
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			GL11.glEnable(GL12.GL_RESCALE_NORMAL);
			GL11.glEnable(GL11.GL_DEPTH_TEST);
			GL11.glDepthMask(true);
			GL11.glDisable(GL11.GL_BLEND);
			GL11.glEnable(GL11.GL_ALPHA_TEST);
			RenderHelper.enableStandardItemLighting();
			for (Gib gib : GIBS){
				try {
					draw(mc, gib, partialTicks);
				} catch (Throwable t){
					gib.age = LIFE + 1;
				}
			}
		} finally {
			RenderHelper.disableStandardItemLighting();
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, prevX, prevY);
			GL11.glPopAttrib();
		}
	}

	private static void draw(Minecraft mc, Gib gib, float pt){
		double x = gib.px + (gib.x - gib.px) * pt, y = gib.py + (gib.y - gib.py) * pt, z = gib.pz + (gib.z - gib.pz) * pt;
		int light = mc.theWorld.getLightBrightnessForSkyBlocks(MathHelper.floor_double(x), MathHelper.floor_double(y), MathHelper.floor_double(z), 0);
		OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, light % 65536, light / 65536);
		float fade = gib.age > LIFE - FADE ? Math.max(0.05F, (LIFE - gib.age) / (float)FADE) : 1.0F;
		GL11.glColor4f(1.0F, 0.85F, 0.85F, 1.0F);
		mc.renderEngine.bindTexture(gib.texture);
		GL11.glPushMatrix();
		GL11.glTranslated(x - RenderManager.renderPosX, y - RenderManager.renderPosY, z - RenderManager.renderPosZ);
		GL11.glRotatef(gib.rx, 1.0F, 0.0F, 0.0F);
		GL11.glRotatef(gib.ry, 0.0F, 1.0F, 0.0F);
		GL11.glRotatef(gib.rz, 0.0F, 0.0F, 1.0F);
		GL11.glRotatef(180.0F - gib.yaw, 0.0F, 1.0F, 0.0F);
		GL11.glScalef(-1.0F, -1.0F, 1.0F);
		float size = gib.scale * fade;
		GL11.glScalef(size, size, size);
		// the part draws itself from its own pivot: step back so that the pivot is the middle of the piece
		GL11.glTranslatef(-gib.part.rotationPointX * PIXEL, -gib.part.rotationPointY * PIXEL, -gib.part.rotationPointZ * PIXEL);
		gib.part.render(PIXEL);
		GL11.glPopMatrix();
	}
}
