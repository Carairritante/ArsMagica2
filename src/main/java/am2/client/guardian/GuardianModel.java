package am2.client.guardian;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.ResourceLocation;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A body made of boxes on bones, read from a file that the script in tools/guardians writes together with the textures.
 * Every corner is worked out here and not by the graphics card, so that a box can leave the body and come back.
 */
final class GuardianModel {
	static final int STONE = 0, GOLD = 1, CRYSTAL = 2, CORE = 3, EYE = 4, PLATE = 5;
	private static final String[] MATERIALS = {"stone", "gold", "crystal", "core", "eye"};
	/** The corners of each side, seen from outside, against the clock from the bottom left: down, up, north, south, west, east. */
	static final int[][][] CORNERS = {
			{{-1, -1, -1}, {1, -1, -1}, {1, -1, 1}, {-1, -1, 1}}, {{-1, 1, 1}, {1, 1, 1}, {1, 1, -1}, {-1, 1, -1}},
			{{1, -1, -1}, {-1, -1, -1}, {-1, 1, -1}, {1, 1, -1}}, {{-1, -1, 1}, {1, -1, 1}, {1, 1, 1}, {-1, 1, 1}},
			{{-1, -1, -1}, {-1, -1, 1}, {-1, 1, 1}, {-1, 1, -1}}, {{1, -1, 1}, {1, -1, -1}, {1, 1, -1}, {1, 1, 1}}};
	static final double[][] NORMALS = {{0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}};
	private static final double TEXTURE = 512.0D;

	static final class Bone {
		int parent = -1;
		double x, y, z;
	}

	static final class Box {
		int bone, material;
		/** Of a plate of armour: which one it is of. */
		int plate = -1;
		double x, y, z, hx, hy, hz;
		/** Its own turn, around its middle. */
		double[] turn;
		/** u0, v0, u1, v1 of each side. */
		final double[] uv = new double[24];
	}

	/** One flat side of any shape, for what a box cannot be, such as a pointed leaf. */
	static final class Quad {
		int bone;
		/** x, y, z, u, v of each corner, against the clock seen from outside. */
		final double[][] corners = new double[4][5];
		double nx, ny, nz;
	}

	final List<Quad> quads = new ArrayList<Quad>();
	final List<Bone> bones = new ArrayList<Bone>();
	final List<Box> boxes = new ArrayList<Box>();
	private final Map<String, Integer> names = new HashMap<String, Integer>();

	static GuardianModel load(ResourceLocation where) throws IOException{
		return read(new BufferedReader(new InputStreamReader(Minecraft.getMinecraft().getResourceManager().getResource(where).getInputStream(), "UTF-8")));
	}

	static GuardianModel read(BufferedReader in) throws IOException{
		GuardianModel model = new GuardianModel();
		try {
			for (String line = in.readLine(); line != null; line = in.readLine()){
				String[] w = line.trim().split("\\s+");
				if (w[0].equals("bone")){
					Bone bone = new Bone();
					if (!w[2].equals("-")) bone.parent = model.names.get(w[2]);
					bone.x = Double.parseDouble(w[3]);
					bone.y = Double.parseDouble(w[4]);
					bone.z = Double.parseDouble(w[5]);
					model.names.put(w[1], model.bones.size());
					model.bones.add(bone);
				}else if (w[0].equals("box")) model.boxes.add(model.box(w));
				else if (w[0].equals("quad")) model.quads.add(model.quad(w));
			}
		} finally {
			in.close();
		}
		return model;
	}

	private Quad quad(String[] w){
		Quad quad = new Quad();
		quad.bone = names.get(w[1]);
		for (int i = 0; i < 20; i++) quad.corners[i / 5][i % 5] = Double.parseDouble(w[i + 2]) / (i % 5 > 2 ? TEXTURE : 1);
		double[][] c = quad.corners;
		double ax = c[2][0] - c[0][0], ay = c[2][1] - c[0][1], az = c[2][2] - c[0][2], bx = c[3][0] - c[1][0], by = c[3][1] - c[1][1], bz = c[3][2] - c[1][2];
		double x = ay * bz - az * by, y = az * bx - ax * bz, z = ax * by - ay * bx, size = Math.max(1.0E-9D, Math.sqrt(x * x + y * y + z * z));
		quad.nx = x / size;
		quad.ny = y / size;
		quad.nz = z / size;
		return quad;
	}

	private Box box(String[] w){
		double[] n = new double[w.length - 3];
		for (int i = 0; i < n.length; i++) n[i] = Double.parseDouble(w[i + 3]);
		Box box = new Box();
		box.bone = names.get(w[1]);
		for (int i = 0; i < MATERIALS.length; i++) if (MATERIALS[i].equals(w[2])) box.material = i;
		if (w[2].startsWith("plate")){
			box.material = PLATE;
			box.plate = Integer.parseInt(w[2].substring(5));
		}
		box.x = n[0];
		box.y = n[1];
		box.z = n[2];
		box.hx = n[3] / 2;
		box.hy = n[4] / 2;
		box.hz = n[5] / 2;
		box.turn = GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.at(0, 0, 0), 2, n[8]), 1, n[7]), 0, n[6]);
		for (int f = 0; f < 6; f++){
			box.uv[f * 4] = n[9 + f * 4] / TEXTURE;
			box.uv[f * 4 + 1] = n[10 + f * 4] / TEXTURE;
			box.uv[f * 4 + 2] = (n[9 + f * 4] + n[11 + f * 4]) / TEXTURE;
			box.uv[f * 4 + 3] = (n[10 + f * 4] + n[12 + f * 4]) / TEXTURE;
		}
		return box;
	}

	boolean has(String name){
		return names.containsKey(name);
	}

	int bone(String name){
		return names.get(name);
	}

	/** Where every bone is, given how each one is turned (x, y, z degrees for each), from the place of the whole body. */
	double[][] bones(double[] body, double[][] turns){
		double[][] out = new double[bones.size()][];
		for (int i = 0; i < out.length; i++){
			Bone b = bones.get(i);
			double[] m = GuardianShapes.moved(b.parent < 0 ? body : out[b.parent], b.x, b.y, b.z);
			if (turns[i] != null) m = GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.turned(m, 1, turns[i][1]), 0, turns[i][0]), 2, turns[i][2]);
			out[i] = GuardianShapes.moved(m, -b.x, -b.y, -b.z);
		}
		return out;
	}

	/** How light a side is: lit from above and a little from one side, like a drawing. */
	static double shade(double nx, double ny, double nz){
		return 0.72D + 0.26D * ny + 0.10D * nz - 0.07D * nx;
	}

	/** The sides of a box as quads. grow pushes them out; shaded darkens them by where they face. */
	static void sides(Tessellator t, double[] m, Box box, double grow, boolean shaded, double r, double g, double b, double a){
		double size = Math.sqrt(m[0] * m[0] + m[4] * m[4] + m[8] * m[8]);
		if (size < 1.0E-6D) return;
		for (int f = 0; f < 6; f++){
			double[] n = NORMALS[f];
			double s = shaded ? shade((m[0] * n[0] + m[1] * n[1] + m[2] * n[2]) / size, (m[4] * n[0] + m[5] * n[1] + m[6] * n[2]) / size, (m[8] * n[0] + m[9] * n[1] + m[10] * n[2]) / size) : 1.0D;
			t.setColorRGBA_F((float)(r * s), (float)(g * s), (float)(b * s), (float)a);
			for (int c = 0; c < 4; c++){
				int[] q = CORNERS[f][c];
				double x = q[0] * (box.hx + grow), y = q[1] * (box.hy + grow), z = q[2] * (box.hz + grow);
				t.addVertexWithUV(m[0] * x + m[1] * y + m[2] * z + m[3], m[4] * x + m[5] * y + m[6] * z + m[7], m[8] * x + m[9] * y + m[10] * z + m[11],
						c == 0 || c == 3 ? box.uv[f * 4] : box.uv[f * 4 + 2], c < 2 ? box.uv[f * 4 + 3] : box.uv[f * 4 + 1]);
			}
		}
	}
}
