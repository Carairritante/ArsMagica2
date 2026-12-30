package am2.client.vfx;

import am2.LogHelper;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.IResource;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Reusable Blockbench 5.0 (.bbmodel) rig loader and renderer for pixel-art blocks and entities.
 * Supports embedded base64 textures with crisp GL_NEAREST filtering, hierarchical ZYX bone pivots,
 * per-bone runtime transform overrides, keyframe animation playback, and separate translucent pass.
 */
@SideOnly(Side.CLIENT)
public final class BlockbenchRigModel {

	public static final float BLOCK_SCALE = 1.0f / 16.0f;
	private static final float BLANK_UV_THRESHOLD = 0.01f;

	private static final int FACE_NORTH = 0;
	private static final int FACE_SOUTH = 1;
	private static final int FACE_EAST = 2;
	private static final int FACE_WEST = 3;
	private static final int FACE_UP = 4;
	private static final int FACE_DOWN = 5;

	private static final int INTERP_LINEAR = 0;
	private static final int INTERP_CATMULLROM = 1;
	private static final int INTERP_STEP = 2;

	private final ResourceLocation modelLocation;
	private final String texturePrefix;
	private final Set<String> translucentBoneNames = new HashSet<String>();
	private final Set<String> emissiveBoneNames = new HashSet<String>();
	private ResourceLocation[] textures = new ResourceLocation[0];
	private final List<BoneNode> rootBones = new ArrayList<BoneNode>();
	private final Map<String, AnimationClip> animations = new HashMap<String, AnimationClip>();
	private final EvalPose scratchPose = new EvalPose();

	public static final class BoneOverride {
		public float dx, dy, dz; // in pixel units (same as bbmodel position keyframes)
		public float drx, dry, drz; // in degrees
		public float sx = 1.0f, sy = 1.0f, sz = 1.0f;

		public void reset() {
			dx = dy = dz = 0.0f;
			drx = dry = drz = 0.0f;
			sx = sy = sz = 1.0f;
		}
	}

	private static final class FaceQuad {
		int dir;
		int texIndex;
		float u0, v0, u1, v1;
	}

	private static final class CubeData {
		float x0, y0, z0, x1, y1, z1;
		float ox, oy, oz;
		float rx, ry, rz;
		boolean hasRot;
		FaceQuad[] faces;
	}

	private static final class BoneNode {
		String name;
		String lowerName;
		boolean translucent;
		boolean emissive;
		float ox, oy, oz;
		float rx, ry, rz;
		boolean hasRot;
		CubeData[] cubes;
		BoneNode[] children;
		/** Faces of this bone's cubes grouped by texture: x y z u v nx ny nz per vertex, 4 vertices per face. */
		float[][] baked;
		int[] bakedTex;
		/** One display list per texture group (0 = not compiled yet). */
		int[] lists;
	}

	private static final class KeyframePoint {
		float time;
		float x, y, z;
		int interp;
	}

	private static final class ChannelTrack {
		KeyframePoint[] points;
	}

	private static final class BoneTrack {
		ChannelTrack position;
		ChannelTrack rotation;
		ChannelTrack scale;
	}

	private static final class AnimationClip {
		float length;
		boolean loop;
		final Map<String, BoneTrack> tracks = new HashMap<String, BoneTrack>();
	}

	private static final class EvalPose {
		float px, py, pz;
		float rx, ry, rz;
		float sx = 1.0f, sy = 1.0f, sz = 1.0f;
	}

	private BlockbenchRigModel(ResourceLocation modelLocation, String texturePrefix, String... translucentBones) {
		this.modelLocation = modelLocation;
		this.texturePrefix = texturePrefix;
		if (translucentBones != null) {
			for (String b : translucentBones) {
				if (b != null) {
					translucentBoneNames.add(b.toLowerCase(Locale.ROOT));
				}
			}
		}
	}

	public static BlockbenchRigModel load(ResourceLocation location, String texturePrefix, String... translucentBones) {
		InputStreamReader reader = null;
		try {
			IResource res = Minecraft.getMinecraft().getResourceManager().getResource(location);
			reader = new InputStreamReader(res.getInputStream(), StandardCharsets.UTF_8);
			JsonObject root = new JsonParser().parse(reader).getAsJsonObject();

			BlockbenchRigModel model = new BlockbenchRigModel(location, texturePrefix, translucentBones);
			float resW = 256.0f;
			float resH = 256.0f;
			if (root.has("resolution") && root.get("resolution").isJsonObject()) {
				JsonObject resObj = root.getAsJsonObject("resolution");
				resW = getFloat(resObj, "width", 256.0f);
				resH = getFloat(resObj, "height", 256.0f);
			}

			model.loadTextures(root);
			Map<String, CubeData> cubeMap = parseCubes(root, resW, resH);
			model.parseOutliner(root, cubeMap);
			model.parseAnimations(root);

			if (model.rootBones.isEmpty()) {
				LogHelper.warn("Blockbench rig loaded without bones: " + location);
				return null;
			}
			return model;
		} catch (Throwable t) {
			LogHelper.error("Failed to load Blockbench rig " + location + ": " + t.getMessage());
			t.printStackTrace();
			return null;
		} finally {
			if (reader != null) {
				try {
					reader.close();
				} catch (Throwable ignored) {
				}
			}
		}
	}

	/**
	 * Marks the named bones (case-insensitive) to render fullbright (emissive glow at night)
	 * while preserving OpenGL lighting and lightmap state for the rest of the rig.
	 */
	public BlockbenchRigModel setEmissiveBones(String... boneNames) {
		emissiveBoneNames.clear();
		if (boneNames != null) {
			for (String b : boneNames) {
				if (b != null) {
					emissiveBoneNames.add(b.toLowerCase(Locale.ROOT));
				}
			}
		}
		for (int i = 0; i < rootBones.size(); i++) {
			applyEmissiveFlags(rootBones.get(i), false);
		}
		return this;
	}

	private void applyEmissiveFlags(BoneNode node, boolean parentEmissive) {
		node.emissive = parentEmissive || emissiveBoneNames.contains(node.lowerName);
		for (int i = 0; i < node.children.length; i++) {
			applyEmissiveFlags(node.children[i], node.emissive);
		}
	}

	public void unloadTextures() {
		Minecraft mc = Minecraft.getMinecraft();
		if (mc != null && mc.getTextureManager() != null && textures != null) {
			for (int i = 0; i < textures.length; i++) {
				if (textures[i] != null) {
					mc.getTextureManager().deleteTexture(textures[i]);
				}
			}
		}
	}

	public void render(String animName, float animTimeSec, Map<String, BoneOverride> overrides, float r, float g, float b, float alpha) {
		if (rootBones.isEmpty() || textures.length == 0) {
			return;
		}
		Minecraft mc = Minecraft.getMinecraft();
		if (mc == null || mc.renderEngine == null) {
			return;
		}
		AnimationClip clip = animName != null ? animations.get(animName.toLowerCase(Locale.ROOT)) : null;
		float evalTime = animTimeSec;
		if (clip != null && clip.length > 1e-4f) {
			evalTime = clip.loop ? (animTimeSec % clip.length) : Math.max(0.0f, Math.min(clip.length, animTimeSec));
		}

		Tessellator tess = Tessellator.instance;
		int[] boundTex = new int[] { -1 };

		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
		try {
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			GL11.glEnable(GL11.GL_ALPHA_TEST);
			GL11.glAlphaFunc(GL11.GL_GREATER, 0.05f);
			GL11.glDisable(GL11.GL_CULL_FACE);

			// Pass 1: Opaque geometry
			GL11.glDepthMask(true);
			for (int i = 0; i < rootBones.size(); i++) {
				renderBoneRecursive(rootBones.get(i), clip, evalTime, overrides, false, false, r, g, b, alpha, mc, tess, boundTex);
			}

			// Pass 2: Translucent bones (such as glass tubes) drawn after opaque core
			if (!translucentBoneNames.isEmpty()) {
				GL11.glEnable(GL11.GL_BLEND);
				GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
				GL11.glDepthMask(false);
				for (int i = 0; i < rootBones.size(); i++) {
					renderBoneRecursive(rootBones.get(i), clip, evalTime, overrides, true, false, r, g, b, alpha, mc, tess, boundTex);
				}
				GL11.glDepthMask(true);
			}
		} finally {
			GL11.glColor4f(1.0f, 1.0f, 1.0f, 1.0f);
			GL11.glPopAttrib();
		}
	}

	/** How far the model has come apart while {@link #renderBroken} draws it; 0 is whole. */
	private float broken;

	/**
	 * The model breaking into its own cubes, from the tips to the root: the outer ones leave in the first half, and
	 * those near the middle hang on until the end. It depends on nothing but the arguments, so a scene may stop, jump or go back.
	 * @param broken 0..1; at 1 nothing is left
	 */
	public void renderBroken(String animName, float animTimeSec, Map<String, BoneOverride> overrides, float broken) {
		if (broken >= 1) return;
		this.broken = Math.max(0, broken);
		try {
			render(animName, animTimeSec, overrides, 1, 1, 1, 1);
		} finally {
			this.broken = 0;
		}
	}

	/** Share of the way one cube has flown, below 0 while it still holds. */
	static float flown(float broken, float reach, int seed) {
		float a = noise(seed), b = noise(seed + 71);
		float leaves = reach + .16f * a > .5f ? .38f * (.6f * b + .4f * (1 - reach)) : .58f + .24f * b;
		return (broken - leaves) / .17f;
	}

	/** Farthest cube from the middle of the model, sideways. */
	private float span;

	private float span() {
		if (span == 0) {
			span = 1e-3f;
			for (BoneNode root : rootBones) widen(root);
		}
		return span;
	}

	private void widen(BoneNode node) {
		for (CubeData cube : node.cubes) span = Math.max(span, Math.abs(cube.x0 + cube.x1) / 2);
		for (BoneNode child : node.children) widen(child);
	}

	private static float noise(int n) {
		n = (n ^ 61 ^ n >>> 16) * 9;
		n = (n ^ n >>> 4) * 0x27d4eb2d;
		return ((n ^ n >>> 15) & 0xFFFF) / 65536f;
	}

	private void drawBroken(BoneNode node, float r, float g, float b, float alpha, Minecraft mc, Tessellator tess, int[] boundTex) {
		for (int i = 0; i < node.cubes.length; i++) {
			CubeData cube = node.cubes[i];
			int seed = node.lowerName.hashCode() * 31 + i * 977;
			float gone = flown(broken, Math.abs(cube.x0 + cube.x1) / 2 / span(), seed);
			if (gone >= 1) continue;
			if (gone <= 0) {
				drawCube(cube, r, g, b, alpha, mc, tess, boundTex);
				continue;
			}
			float cx = (cube.x0 + cube.x1) / 2, cy = (cube.y0 + cube.y1) / 2, cz = (cube.z0 + cube.z1) / 2;
			float far = 1.1f * gone * (2 - gone), size = 1 - gone * gone;
			GL11.glPushMatrix();
			GL11.glTranslatef(cx + far * (noise(seed + 1) * 2 - 1), cy + far * (noise(seed + 2) * 1.6f - .5f), cz + far * (noise(seed + 3) * 2 - 1));
			GL11.glRotatef(420 * gone * (.4f + noise(seed + 4)), noise(seed + 5) - .5f, noise(seed + 6) - .5f, noise(seed + 7) - .4f);
			GL11.glScalef(size, size, size);
			GL11.glTranslatef(-cx, -cy, -cz);
			drawCube(cube, r, g, b, alpha, mc, tess, boundTex);
			GL11.glPopMatrix();
		}
	}

	private void renderBoneRecursive(
			BoneNode node,
			AnimationClip clip,
			float animTime,
			Map<String, BoneOverride> overrides,
			boolean translucentPass,
			boolean parentEmissive,
			float r, float g, float b, float alpha,
			Minecraft mc,
			Tessellator tess,
			int[] boundTex
	) {
		evalPose(clip, node.lowerName, animTime, scratchPose);
		float px = scratchPose.px;
		float py = scratchPose.py;
		float pz = scratchPose.pz;
		float rx = node.rx + scratchPose.rx;
		float ry = node.ry + scratchPose.ry;
		float rz = node.rz + scratchPose.rz;
		float sx = scratchPose.sx;
		float sy = scratchPose.sy;
		float sz = scratchPose.sz;

		if (overrides != null) {
			BoneOverride ov = overrides.get(node.lowerName);
			if (ov != null) {
				px += ov.dx;
				py += ov.dy;
				pz += ov.dz;
				rx += ov.drx;
				ry += ov.dry;
				rz += ov.drz;
				sx *= ov.sx;
				sy *= ov.sy;
				sz *= ov.sz;
			}
		}

		if (sx <= 0.001f || sy <= 0.001f || sz <= 0.001f) {
			return;
		}

		boolean hasTransform = Math.abs(px) > 1e-4f || Math.abs(py) > 1e-4f || Math.abs(pz) > 1e-4f
				|| Math.abs(rx) > 0.001f || Math.abs(ry) > 0.001f || Math.abs(rz) > 0.001f
				|| Math.abs(sx - 1.0f) > 1e-3f || Math.abs(sy - 1.0f) > 1e-3f || Math.abs(sz - 1.0f) > 1e-3f;

		if (hasTransform) {
			GL11.glPushMatrix();
			GL11.glTranslatef(node.ox + px * BLOCK_SCALE, node.oy + py * BLOCK_SCALE, node.oz + pz * BLOCK_SCALE);
			applyZYX(rx, ry, rz);
			GL11.glScalef(sx, sy, sz);
			GL11.glTranslatef(-node.ox, -node.oy, -node.oz);
		}

		boolean enterEmissive = node.emissive && !parentEmissive;
		boolean prevLighting = false;
		float prevBx = 0.0f;
		float prevBy = 0.0f;
		if (enterEmissive) {
			prevLighting = GL11.glIsEnabled(GL11.GL_LIGHTING);
			prevBx = OpenGlHelper.lastBrightnessX;
			prevBy = OpenGlHelper.lastBrightnessY;
			if (prevLighting) {
				GL11.glDisable(GL11.GL_LIGHTING);
			}
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0f, 240.0f);
		}

		try {
			if (node.translucent == translucentPass && node.cubes.length > 0) {
				if (broken > 0) drawBroken(node, r, g, b, alpha, mc, tess, boundTex);
				else drawBaked(node, r, g, b, alpha, mc, tess, boundTex);
			}
			for (int i = 0; i < node.children.length; i++) {
				renderBoneRecursive(node.children[i], clip, animTime, overrides, translucentPass, node.emissive, r, g, b, alpha, mc, tess, boundTex);
			}
		} finally {
			if (enterEmissive) {
				OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, prevBx, prevBy);
				if (prevLighting) {
					GL11.glEnable(GL11.GL_LIGHTING);
				}
			}
		}

		if (hasTransform) {
			GL11.glPopMatrix();
		}
	}

	/** One draw per texture for all faces of the bone; same vertices as {@link #drawCube}. */
	private void drawBaked(BoneNode node, float r, float g, float b, float alpha, Minecraft mc, Tessellator tess, int[] boundTex) {
		if (node.baked == null) bake(node);
		for (int k = 0; k < node.baked.length; k++) {
			int texIndex = node.bakedTex[k];
			ResourceLocation loc = textures[texIndex];
			if (loc == null) continue;
			if (boundTex[0] != texIndex) {
				mc.renderEngine.bindTexture(loc);
				GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
				GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
				GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
				GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
				boundTex[0] = texIndex;
			}
			// The faces never change: compile them once into a display list (no colour, so the
			// current glColor applies) and only call it afterwards.
			if (node.lists[k] == 0) {
				int list = net.minecraft.client.renderer.GLAllocation.generateDisplayLists(1);
				GL11.glNewList(list, GL11.GL_COMPILE);
				float[] v = node.baked[k];
				tess.startDrawingQuads();
				tess.disableColor();
				for (int i = 0; i < v.length; i += 8) {
					tess.setNormal(v[i + 5], v[i + 6], v[i + 7]);
					tess.addVertexWithUV(v[i], v[i + 1], v[i + 2], v[i + 3], v[i + 4]);
				}
				tess.draw();
				GL11.glEndList();
				node.lists[k] = list;
			}
			GL11.glColor4f(r, g, b, alpha);
			GL11.glCallList(node.lists[k]);
		}
	}

	/** Bakes the bone's faces (in bone space, cube rotations included), grouped by texture. */
	private void bake(BoneNode node) {
		Map<Integer, List<float[]>> groups = new java.util.TreeMap<Integer, List<float[]>>();
		for (CubeData cube : node.cubes) {
			float x0 = cube.x0, y0 = cube.y0, z0 = cube.z0, x1 = cube.x1, y1 = cube.y1, z1 = cube.z1;
			for (FaceQuad face : cube.faces) {
				if (face.texIndex < 0 || face.texIndex >= textures.length) continue;
				float u0 = face.u0, v0 = face.v0, u1 = face.u1, v1 = face.v1;
				float[][] q;
				float[] n;
				switch (face.dir) {
					case FACE_NORTH: n = new float[]{0, 0, -1}; q = new float[][]{{x1, y1, z0, u0, v0}, {x0, y1, z0, u1, v0}, {x0, y0, z0, u1, v1}, {x1, y0, z0, u0, v1}}; break;
					case FACE_SOUTH: n = new float[]{0, 0, 1}; q = new float[][]{{x0, y1, z1, u0, v0}, {x1, y1, z1, u1, v0}, {x1, y0, z1, u1, v1}, {x0, y0, z1, u0, v1}}; break;
					case FACE_EAST: n = new float[]{1, 0, 0}; q = new float[][]{{x1, y1, z1, u0, v0}, {x1, y1, z0, u1, v0}, {x1, y0, z0, u1, v1}, {x1, y0, z1, u0, v1}}; break;
					case FACE_WEST: n = new float[]{-1, 0, 0}; q = new float[][]{{x0, y1, z0, u0, v0}, {x0, y1, z1, u1, v0}, {x0, y0, z1, u1, v1}, {x0, y0, z0, u0, v1}}; break;
					case FACE_UP: n = new float[]{0, 1, 0}; q = new float[][]{{x0, y1, z0, u0, v0}, {x1, y1, z0, u1, v0}, {x1, y1, z1, u1, v1}, {x0, y1, z1, u0, v1}}; break;
					default: n = new float[]{0, -1, 0}; q = new float[][]{{x0, y0, z1, u0, v0}, {x1, y0, z1, u1, v0}, {x1, y0, z0, u1, v1}, {x0, y0, z0, u0, v1}}; break;
				}
				if (cube.hasRot) {
					// Same as glTranslate(o) glRotate(z) glRotate(y) glRotate(x) glTranslate(-o).
					n = rotateZYX(n, cube.rx, cube.ry, cube.rz);
					for (float[] c : q) {
						float[] p = rotateZYX(new float[]{c[0] - cube.ox, c[1] - cube.oy, c[2] - cube.oz}, cube.rx, cube.ry, cube.rz);
						c[0] = p[0] + cube.ox; c[1] = p[1] + cube.oy; c[2] = p[2] + cube.oz;
					}
				}
				List<float[]> list = groups.get(face.texIndex);
				if (list == null) groups.put(face.texIndex, list = new ArrayList<float[]>());
				for (float[] c : q) list.add(new float[]{c[0], c[1], c[2], c[3], c[4], n[0], n[1], n[2]});
			}
		}
		float[][] baked = new float[groups.size()][];
		int[] tex = new int[groups.size()];
		int k = 0;
		for (Map.Entry<Integer, List<float[]>> e : groups.entrySet()) {
			float[] v = new float[e.getValue().size() * 8];
			int i = 0;
			for (float[] c : e.getValue()) { System.arraycopy(c, 0, v, i, 8); i += 8; }
			baked[k] = v;
			tex[k++] = e.getKey();
		}
		node.bakedTex = tex;
		node.lists = new int[baked.length];
		node.baked = baked;
	}

	/** v rotated as by glRotate(rz, z) glRotate(ry, y) glRotate(rx, x) (x applied first). */
	private static float[] rotateZYX(float[] v, float rx, float ry, float rz) {
		double x = v[0], y = v[1], z = v[2];
		double a = Math.toRadians(rx), c = Math.cos(a), s = Math.sin(a);
		double y1 = y * c - z * s, z1 = y * s + z * c; y = y1; z = z1;
		a = Math.toRadians(ry); c = Math.cos(a); s = Math.sin(a);
		double x1 = x * c + z * s; z1 = -x * s + z * c; x = x1; z = z1;
		a = Math.toRadians(rz); c = Math.cos(a); s = Math.sin(a);
		x1 = x * c - y * s; y1 = x * s + y * c; x = x1; y = y1;
		return new float[]{(float)x, (float)y, (float)z};
	}

	// ------------------------------------------------------------------ bone matrices (for effects)

	/**
	 * Where every bone ended up, in model pixels: row-major 4x4 matrices taking a point of the bone
	 * (in pixels, as in the .bbmodel) to the model's space, with the same order as rendering
	 * (T(origin + position) Rz Ry Rx S T(-origin)). Hidden bones (scale 0) are left out.
	 */
	public void computeBoneMatrices(String animName, float animTimeSec, Map<String, BoneOverride> overrides, Map<String, double[]> out) {
		out.clear();
		AnimationClip clip = animName != null ? animations.get(animName.toLowerCase(Locale.ROOT)) : null;
		float evalTime = animTimeSec;
		if (clip != null && clip.length > 1e-4f) {
			evalTime = clip.loop ? (animTimeSec % clip.length) : Math.max(0.0f, Math.min(clip.length, animTimeSec));
		}
		double[] identity = {1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1};
		EvalPose pose = new EvalPose();
		for (BoneNode root : rootBones) matrixRecursive(root, clip, evalTime, overrides, identity, pose, out);
	}

	private void matrixRecursive(BoneNode node, AnimationClip clip, float animTime, Map<String, BoneOverride> overrides,
			double[] parent, EvalPose pose, Map<String, double[]> out) {
		evalPose(clip, node.lowerName, animTime, pose);
		double px = pose.px, py = pose.py, pz = pose.pz;
		double rx = node.rx + pose.rx, ry = node.ry + pose.ry, rz = node.rz + pose.rz;
		double sx = pose.sx, sy = pose.sy, sz = pose.sz;
		BoneOverride ov = overrides != null ? overrides.get(node.lowerName) : null;
		if (ov != null) {
			px += ov.dx; py += ov.dy; pz += ov.dz;
			rx += ov.drx; ry += ov.dry; rz += ov.drz;
			sx *= ov.sx; sy *= ov.sy; sz *= ov.sz;
		}
		if (sx <= 0.001 || sy <= 0.001 || sz <= 0.001) return;
		double ox = node.ox / BLOCK_SCALE, oy = node.oy / BLOCK_SCALE, oz = node.oz / BLOCK_SCALE;
		double[] m = multiply(parent, translation(ox + px, oy + py, oz + pz));
		m = multiply(m, rotation(2, rz));
		m = multiply(m, rotation(1, ry));
		m = multiply(m, rotation(0, rx));
		m = multiply(m, new double[]{sx, 0, 0, 0, 0, sy, 0, 0, 0, 0, sz, 0, 0, 0, 0, 1});
		m = multiply(m, translation(-ox, -oy, -oz));
		out.put(node.lowerName, m);
		for (BoneNode child : node.children) matrixRecursive(child, clip, animTime, overrides, m, pose, out);
	}

	private static double[] translation(double x, double y, double z) {
		return new double[]{1, 0, 0, x, 0, 1, 0, y, 0, 0, 1, z, 0, 0, 0, 1};
	}

	/** Row-major rotation about axis 0 (x), 1 (y) or 2 (z), in degrees, as glRotatef. */
	private static double[] rotation(int axis, double degrees) {
		double a = Math.toRadians(degrees), c = Math.cos(a), s = Math.sin(a);
		if (axis == 0) return new double[]{1, 0, 0, 0, 0, c, -s, 0, 0, s, c, 0, 0, 0, 0, 1};
		if (axis == 1) return new double[]{c, 0, s, 0, 0, 1, 0, 0, -s, 0, c, 0, 0, 0, 0, 1};
		return new double[]{c, -s, 0, 0, s, c, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1};
	}

	private static double[] multiply(double[] a, double[] b) {
		double[] r = new double[16];
		for (int i = 0; i < 4; i++)
			for (int j = 0; j < 4; j++) {
				double v = 0;
				for (int k = 0; k < 4; k++) v += a[i * 4 + k] * b[k * 4 + j];
				r[i * 4 + j] = v;
			}
		return r;
	}

	/** Point (pixels) through a matrix from {@link #computeBoneMatrices}. */
	public static double[] transform(double[] m, double x, double y, double z) {
		return new double[]{m[0] * x + m[1] * y + m[2] * z + m[3], m[4] * x + m[5] * y + m[6] * z + m[7], m[8] * x + m[9] * y + m[10] * z + m[11]};
	}

	/** Bones and animations only (no textures, no GL): for tests and tools. */
	public static BlockbenchRigModel parseWithoutTextures(java.io.Reader reader) {
		JsonObject root = new JsonParser().parse(reader).getAsJsonObject();
		BlockbenchRigModel model = new BlockbenchRigModel(null, "math");
		float resW = 256.0f, resH = 256.0f;
		if (root.has("resolution") && root.get("resolution").isJsonObject()) {
			JsonObject resObj = root.getAsJsonObject("resolution");
			resW = getFloat(resObj, "width", 256.0f);
			resH = getFloat(resObj, "height", 256.0f);
		}
		Map<String, CubeData> cubeMap = parseCubes(root, resW, resH);
		model.parseOutliner(root, cubeMap);
		model.parseAnimations(root);
		return model;
	}

	private void drawCube(CubeData cube, float r, float g, float b, float alpha, Minecraft mc, Tessellator tess, int[] boundTex) {
		if (cube.hasRot) {
			GL11.glPushMatrix();
			GL11.glTranslatef(cube.ox, cube.oy, cube.oz);
			applyZYX(cube.rx, cube.ry, cube.rz);
			GL11.glTranslatef(-cube.ox, -cube.oy, -cube.oz);
		}

		float x0 = cube.x0, y0 = cube.y0, z0 = cube.z0;
		float x1 = cube.x1, y1 = cube.y1, z1 = cube.z1;

		for (int f = 0; f < cube.faces.length; f++) {
			FaceQuad face = cube.faces[f];
			if (face.texIndex < 0 || face.texIndex >= textures.length) {
				continue;
			}
			ResourceLocation loc = textures[face.texIndex];
			if (loc == null) {
				continue;
			}
			if (boundTex[0] != face.texIndex) {
				mc.renderEngine.bindTexture(loc);
				GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
				GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
				GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
				GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
				boundTex[0] = face.texIndex;
			}

			float u0 = face.u0, v0 = face.v0, u1 = face.u1, v1 = face.v1;
			tess.startDrawingQuads();
			tess.setColorRGBA_F(r, g, b, alpha);
			switch (face.dir) {
				case FACE_NORTH:
					tess.setNormal(0.0f, 0.0f, -1.0f);
					tess.addVertexWithUV(x1, y1, z0, u0, v0);
					tess.addVertexWithUV(x0, y1, z0, u1, v0);
					tess.addVertexWithUV(x0, y0, z0, u1, v1);
					tess.addVertexWithUV(x1, y0, z0, u0, v1);
					break;
				case FACE_SOUTH:
					tess.setNormal(0.0f, 0.0f, 1.0f);
					tess.addVertexWithUV(x0, y1, z1, u0, v0);
					tess.addVertexWithUV(x1, y1, z1, u1, v0);
					tess.addVertexWithUV(x1, y0, z1, u1, v1);
					tess.addVertexWithUV(x0, y0, z1, u0, v1);
					break;
				case FACE_EAST:
					tess.setNormal(1.0f, 0.0f, 0.0f);
					tess.addVertexWithUV(x1, y1, z1, u0, v0);
					tess.addVertexWithUV(x1, y1, z0, u1, v0);
					tess.addVertexWithUV(x1, y0, z0, u1, v1);
					tess.addVertexWithUV(x1, y0, z1, u0, v1);
					break;
				case FACE_WEST:
					tess.setNormal(-1.0f, 0.0f, 0.0f);
					tess.addVertexWithUV(x0, y1, z0, u0, v0);
					tess.addVertexWithUV(x0, y1, z1, u1, v0);
					tess.addVertexWithUV(x0, y0, z1, u1, v1);
					tess.addVertexWithUV(x0, y0, z0, u0, v1);
					break;
				case FACE_UP:
					tess.setNormal(0.0f, 1.0f, 0.0f);
					tess.addVertexWithUV(x0, y1, z0, u0, v0);
					tess.addVertexWithUV(x1, y1, z0, u1, v0);
					tess.addVertexWithUV(x1, y1, z1, u1, v1);
					tess.addVertexWithUV(x0, y1, z1, u0, v1);
					break;
				case FACE_DOWN:
				default:
					tess.setNormal(0.0f, -1.0f, 0.0f);
					tess.addVertexWithUV(x0, y0, z1, u0, v0);
					tess.addVertexWithUV(x1, y0, z1, u1, v0);
					tess.addVertexWithUV(x1, y0, z0, u1, v1);
					tess.addVertexWithUV(x0, y0, z0, u0, v1);
					break;
			}
			tess.draw();
		}

		if (cube.hasRot) {
			GL11.glPopMatrix();
		}
	}

	private void loadTextures(JsonObject root) {
		JsonArray texArr = root.getAsJsonArray("textures");
		if (texArr == null) {
			this.textures = new ResourceLocation[0];
			return;
		}
		Minecraft mc = Minecraft.getMinecraft();
		int count = texArr.size();
		this.textures = new ResourceLocation[count];

		for (int i = 0; i < count; i++) {
			JsonObject texObj = texArr.get(i).getAsJsonObject();
			String source = texObj.has("source") ? texObj.get("source").getAsString() : "";
			int comma = source.indexOf(',');
			if (comma >= 0) {
				try {
					byte[] pngBytes = Base64.getDecoder().decode(source.substring(comma + 1));
					BufferedImage img = ImageIO.read(new ByteArrayInputStream(pngBytes));
					if (img != null) {
						DynamicTexture dyn = new DynamicTexture(img);
						this.textures[i] = mc.getTextureManager().getDynamicTextureLocation(texturePrefix + "_" + i, dyn);
					}
				} catch (Throwable t) {
					LogHelper.warn("Failed decoding texture " + i + " for " + modelLocation + ": " + t.getMessage());
				}
			}
		}
	}

	private static Map<String, CubeData> parseCubes(JsonObject root, float resW, float resH) {
		Map<String, CubeData> map = new HashMap<String, CubeData>();
		JsonArray elements = root.getAsJsonArray("elements");
		if (elements == null) {
			return map;
		}
		for (int i = 0; i < elements.size(); i++) {
			JsonObject el = elements.get(i).getAsJsonObject();
			if (el.has("visibility") && !el.get("visibility").getAsBoolean()) {
				continue;
			}
			String uuid = el.has("uuid") ? el.get("uuid").getAsString() : null;
			if (uuid == null) {
				continue;
			}
			JsonArray fromArr = el.getAsJsonArray("from");
			JsonArray toArr = el.getAsJsonArray("to");
			if (fromArr == null || toArr == null || fromArr.size() < 3 || toArr.size() < 3) {
				continue;
			}
			JsonObject facesObj = el.getAsJsonObject("faces");
			if (facesObj == null) {
				continue;
			}
			List<FaceQuad> faceList = new ArrayList<FaceQuad>(6);
			addFace(facesObj, "north", FACE_NORTH, resW, resH, faceList);
			addFace(facesObj, "south", FACE_SOUTH, resW, resH, faceList);
			addFace(facesObj, "east", FACE_EAST, resW, resH, faceList);
			addFace(facesObj, "west", FACE_WEST, resW, resH, faceList);
			addFace(facesObj, "up", FACE_UP, resW, resH, faceList);
			addFace(facesObj, "down", FACE_DOWN, resW, resH, faceList);
			if (faceList.isEmpty()) {
				continue;
			}

			CubeData cube = new CubeData();
			cube.x0 = fromArr.get(0).getAsFloat() * BLOCK_SCALE;
			cube.y0 = fromArr.get(1).getAsFloat() * BLOCK_SCALE;
			cube.z0 = fromArr.get(2).getAsFloat() * BLOCK_SCALE;
			cube.x1 = toArr.get(0).getAsFloat() * BLOCK_SCALE;
			cube.y1 = toArr.get(1).getAsFloat() * BLOCK_SCALE;
			cube.z1 = toArr.get(2).getAsFloat() * BLOCK_SCALE;

			JsonArray origArr = el.getAsJsonArray("origin");
			if (origArr != null && origArr.size() >= 3) {
				cube.ox = origArr.get(0).getAsFloat() * BLOCK_SCALE;
				cube.oy = origArr.get(1).getAsFloat() * BLOCK_SCALE;
				cube.oz = origArr.get(2).getAsFloat() * BLOCK_SCALE;
			} else {
				cube.ox = 0.5f * (cube.x0 + cube.x1);
				cube.oy = 0.5f * (cube.y0 + cube.y1);
				cube.oz = 0.5f * (cube.z0 + cube.z1);
			}

			JsonArray rotArr = el.getAsJsonArray("rotation");
			if (rotArr != null && rotArr.size() >= 3) {
				cube.rx = rotArr.get(0).getAsFloat();
				cube.ry = rotArr.get(1).getAsFloat();
				cube.rz = rotArr.get(2).getAsFloat();
				cube.hasRot = Math.abs(cube.rx) > 0.001f || Math.abs(cube.ry) > 0.001f || Math.abs(cube.rz) > 0.001f;
			}
			cube.faces = faceList.toArray(new FaceQuad[faceList.size()]);
			map.put(uuid, cube);
		}
		return map;
	}

	private static void addFace(JsonObject facesObj, String key, int dir, float resW, float resH, List<FaceQuad> out) {
		if (!facesObj.has(key) || !facesObj.get(key).isJsonObject()) {
			return;
		}
		JsonObject f = facesObj.getAsJsonObject(key);
		if (!f.has("texture") || f.get("texture").isJsonNull()) {
			return;
		}
		int texIdx = f.get("texture").getAsInt();
		if (texIdx < 0) {
			return;
		}
		JsonArray uv = f.getAsJsonArray("uv");
		if (uv == null || uv.size() < 4) {
			return;
		}
		float u0 = uv.get(0).getAsFloat();
		float v0 = uv.get(1).getAsFloat();
		float u1 = uv.get(2).getAsFloat();
		float v1 = uv.get(3).getAsFloat();
		if (Math.abs(u1 - u0) <= BLANK_UV_THRESHOLD && Math.abs(v1 - v0) <= BLANK_UV_THRESHOLD) {
			return;
		}
		FaceQuad quad = new FaceQuad();
		quad.dir = dir;
		quad.texIndex = texIdx;
		quad.u0 = u0 / resW;
		quad.v0 = v0 / resH;
		quad.u1 = u1 / resW;
		quad.v1 = v1 / resH;
		out.add(quad);
	}

	private void parseOutliner(JsonObject root, Map<String, CubeData> cubeMap) {
		JsonArray outliner = root.getAsJsonArray("outliner");
		if (outliner == null) {
			return;
		}
		for (int i = 0; i < outliner.size(); i++) {
			JsonElement el = outliner.get(i);
			if (el.isJsonObject()) {
				BoneNode node = parseBoneNode(el.getAsJsonObject(), cubeMap);
				if (node != null) {
					rootBones.add(node);
				}
			}
		}
	}

	private BoneNode parseBoneNode(JsonObject obj, Map<String, CubeData> cubeMap) {
		if (obj.has("visibility") && !obj.get("visibility").getAsBoolean()) {
			return null;
		}
		BoneNode node = new BoneNode();
		node.name = obj.has("name") ? obj.get("name").getAsString() : "";
		node.lowerName = node.name.toLowerCase(Locale.ROOT);
		node.translucent = translucentBoneNames.contains(node.lowerName);

		JsonArray orig = obj.getAsJsonArray("origin");
		if (orig != null && orig.size() >= 3) {
			node.ox = orig.get(0).getAsFloat() * BLOCK_SCALE;
			node.oy = orig.get(1).getAsFloat() * BLOCK_SCALE;
			node.oz = orig.get(2).getAsFloat() * BLOCK_SCALE;
		}

		JsonArray rot = obj.getAsJsonArray("rotation");
		if (rot != null && rot.size() >= 3) {
			node.rx = rot.get(0).getAsFloat();
			node.ry = rot.get(1).getAsFloat();
			node.rz = rot.get(2).getAsFloat();
			node.hasRot = Math.abs(node.rx) > 0.001f || Math.abs(node.ry) > 0.001f || Math.abs(node.rz) > 0.001f;
		}

		List<CubeData> localCubes = new ArrayList<CubeData>();
		List<BoneNode> childBones = new ArrayList<BoneNode>();
		JsonArray children = obj.getAsJsonArray("children");
		if (children != null) {
			for (int i = 0; i < children.size(); i++) {
				JsonElement ch = children.get(i);
				if (ch.isJsonPrimitive()) {
					CubeData c = cubeMap.get(ch.getAsString());
					if (c != null) {
						localCubes.add(c);
					}
				} else if (ch.isJsonObject()) {
					BoneNode child = parseBoneNode(ch.getAsJsonObject(), cubeMap);
					if (child != null) {
						childBones.add(child);
					}
				}
			}
		}
		node.cubes = localCubes.toArray(new CubeData[localCubes.size()]);
		node.children = childBones.toArray(new BoneNode[childBones.size()]);
		return node;
	}

	private void parseAnimations(JsonObject root) {
		JsonArray anims = root.getAsJsonArray("animations");
		if (anims == null) {
			return;
		}
		for (int a = 0; a < anims.size(); a++) {
			JsonObject animObj = anims.get(a).getAsJsonObject();
			String name = animObj.has("name") ? animObj.get("name").getAsString() : "";
			if (name.isEmpty()) {
				continue;
			}
			AnimationClip clip = new AnimationClip();
			clip.length = getFloat(animObj, "length", 1.0f);
			String loopMode = animObj.has("loop") ? animObj.get("loop").getAsString() : "once";
			clip.loop = "loop".equalsIgnoreCase(loopMode);

			JsonObject animators = animObj.getAsJsonObject("animators");
			if (animators != null) {
				for (Map.Entry<String, JsonElement> entry : animators.entrySet()) {
					if (!entry.getValue().isJsonObject()) {
						continue;
					}
					JsonObject animNode = entry.getValue().getAsJsonObject();
					String boneName = animNode.has("name") ? animNode.get("name").getAsString() : "";
					JsonArray kfs = animNode.getAsJsonArray("keyframes");
					if (boneName.isEmpty() || kfs == null || kfs.size() == 0) {
						continue;
					}

					List<KeyframePoint> posList = new ArrayList<KeyframePoint>();
					List<KeyframePoint> rotList = new ArrayList<KeyframePoint>();
					List<KeyframePoint> scaleList = new ArrayList<KeyframePoint>();

					for (int k = 0; k < kfs.size(); k++) {
						JsonObject kf = kfs.get(k).getAsJsonObject();
						String channel = kf.has("channel") ? kf.get("channel").getAsString() : "";
						float time = getFloat(kf, "time", 0.0f);
						String interpStr = kf.has("interpolation") ? kf.get("interpolation").getAsString() : "linear";
						int interp = INTERP_LINEAR;
						if ("catmullrom".equalsIgnoreCase(interpStr)) {
							interp = INTERP_CATMULLROM;
						} else if ("step".equalsIgnoreCase(interpStr)) {
							interp = INTERP_STEP;
						}
						JsonArray dps = kf.getAsJsonArray("data_points");
						if (dps == null || dps.size() == 0) {
							continue;
						}
						JsonObject dp = dps.get(0).getAsJsonObject();
						KeyframePoint pt = new KeyframePoint();
						pt.time = time;
						float defVal = "scale".equals(channel) ? 1.0f : 0.0f;
						pt.x = parseJsonNumber(dp.get("x"), defVal);
						pt.y = parseJsonNumber(dp.get("y"), defVal);
						pt.z = parseJsonNumber(dp.get("z"), defVal);
						pt.interp = interp;
						if ("position".equals(channel)) {
							posList.add(pt);
						} else if ("rotation".equals(channel)) {
							rotList.add(pt);
						} else if ("scale".equals(channel)) {
							scaleList.add(pt);
						}
					}

					BoneTrack track = new BoneTrack();
					track.position = toSortedChannel(posList);
					track.rotation = toSortedChannel(rotList);
					track.scale = toSortedChannel(scaleList);
					clip.tracks.put(boneName.toLowerCase(Locale.ROOT), track);
				}
			}
			animations.put(name.toLowerCase(Locale.ROOT), clip);
		}
	}

	private static void evalPose(AnimationClip clip, String lowerBoneName, float time, EvalPose out) {
		out.px = 0.0f; out.py = 0.0f; out.pz = 0.0f;
		out.rx = 0.0f; out.ry = 0.0f; out.rz = 0.0f;
		out.sx = 1.0f; out.sy = 1.0f; out.sz = 1.0f;
		if (clip == null || lowerBoneName == null) {
			return;
		}
		BoneTrack track = clip.tracks.get(lowerBoneName);
		if (track == null) {
			return;
		}
		if (track.position != null) {
			sampleChannel(track.position, time, out, 0);
		}
		if (track.rotation != null) {
			sampleChannel(track.rotation, time, out, 1);
		}
		if (track.scale != null) {
			sampleChannel(track.scale, time, out, 2);
		}
	}

	private static void sampleChannel(ChannelTrack ch, float time, EvalPose out, int kind) {
		KeyframePoint[] pts = ch.points;
		int n = pts.length;
		if (n == 0) {
			return;
		}
		if (n == 1 || time <= pts[0].time) {
			assignPoseValue(out, kind, pts[0].x, pts[0].y, pts[0].z);
			return;
		}
		if (time >= pts[n - 1].time) {
			assignPoseValue(out, kind, pts[n - 1].x, pts[n - 1].y, pts[n - 1].z);
			return;
		}
		int idx = 0;
		for (int i = 0; i < n - 1; i++) {
			if (time >= pts[i].time && time <= pts[i + 1].time) {
				idx = i;
				break;
			}
		}
		KeyframePoint before = pts[idx];
		KeyframePoint after = pts[idx + 1];
		float span = after.time - before.time;
		if (span <= 1e-6f || before.interp == INTERP_STEP) {
			assignPoseValue(out, kind, before.x, before.y, before.z);
			return;
		}
		float alpha = (time - before.time) / span;
		if (before.interp == INTERP_CATMULLROM || after.interp == INTERP_CATMULLROM) {
			KeyframePoint p0 = idx > 0 ? pts[idx - 1] : before;
			KeyframePoint p3 = idx + 2 < n ? pts[idx + 2] : after;
			assignPoseValue(out, kind,
					catmullRom(p0.x, before.x, after.x, p3.x, alpha),
					catmullRom(p0.y, before.y, after.y, p3.y, alpha),
					catmullRom(p0.z, before.z, after.z, p3.z, alpha));
		} else {
			assignPoseValue(out, kind,
					before.x + (after.x - before.x) * alpha,
					before.y + (after.y - before.y) * alpha,
					before.z + (after.z - before.z) * alpha);
		}
	}

	private static float catmullRom(float p0, float p1, float p2, float p3, float t) {
		float t2 = t * t;
		float t3 = t2 * t;
		return 0.5f * ((2.0f * p1)
				+ (-p0 + p2) * t
				+ (2.0f * p0 - 5.0f * p1 + 4.0f * p2 - p3) * t2
				+ (-p0 + 3.0f * p1 - 3.0f * p2 + p3) * t3);
	}

	private static void assignPoseValue(EvalPose out, int kind, float x, float y, float z) {
		if (kind == 0) {
			out.px = x; out.py = y; out.pz = z;
		} else if (kind == 1) {
			out.rx = x; out.ry = y; out.rz = z;
		} else {
			out.sx = x; out.sy = y; out.sz = z;
		}
	}

	private static ChannelTrack toSortedChannel(List<KeyframePoint> list) {
		if (list.isEmpty()) {
			return null;
		}
		for (int i = 1; i < list.size(); i++) {
			KeyframePoint cur = list.get(i);
			int j = i - 1;
			while (j >= 0 && list.get(j).time > cur.time) {
				list.set(j + 1, list.get(j));
				j--;
			}
			list.set(j + 1, cur);
		}
		ChannelTrack track = new ChannelTrack();
		track.points = list.toArray(new KeyframePoint[list.size()]);
		return track;
	}

	private static void applyZYX(float rx, float ry, float rz) {
		if (Math.abs(rz) > 0.001f) {
			GL11.glRotatef(rz, 0.0f, 0.0f, 1.0f);
		}
		if (Math.abs(ry) > 0.001f) {
			GL11.glRotatef(ry, 0.0f, 1.0f, 0.0f);
		}
		if (Math.abs(rx) > 0.001f) {
			GL11.glRotatef(rx, 1.0f, 0.0f, 0.0f);
		}
	}

	private static float getFloat(JsonObject obj, String key, float def) {
		if (obj != null && obj.has(key) && !obj.get(key).isJsonNull()) {
			try {
				return obj.get(key).getAsFloat();
			} catch (Throwable ignored) {
			}
		}
		return def;
	}

	private static float parseJsonNumber(JsonElement el, float def) {
		if (el == null || el.isJsonNull()) {
			return def;
		}
		try {
			return el.getAsFloat();
		} catch (Throwable ignored) {
			try {
				return Float.parseFloat(el.getAsString().trim());
			} catch (Throwable ignored2) {
				return def;
			}
		}
	}
}
