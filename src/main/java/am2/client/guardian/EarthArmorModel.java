package am2.client.guardian;

import java.util.ArrayList;
import java.util.List;

/**
 * The pieces of the Earth Guardian's chestplate, on the bones of a player. They wear the stone, gold and crystal of the
 * Guardian's own texture. Sixteenths of a block, y up, the front towards -z; the body hangs from the neck and each arm
 * from its shoulder.
 */
final class EarthArmorModel {
	static final int BODY = 0, RIGHT = 1, LEFT = 2, PLATES = 3;
	/** Places in the texture: x, y, width, height. The first two have runes that shine. */
	private static final double[] SLATE_RUNE = {137, 1, 38, 40}, STONE_RUNE = {1, 45, 26, 34}, SLATE = {195, 116, 30, 28}, STONE = {323, 116, 48, 28}, GOLD = {73, 148, 26, 28}, CRYSTAL = {401, 148, 10, 28};
	private static final double TEXTURE = 512.0D, DENSE = 3.0D;

	static final class Piece {
		int bone;
		GuardianModel.Box box;
		/** Whether its runes shine, whether it grows to a point, and which floating plate it is of, or -1. */
		boolean rune, shard;
		int plate = -1;
	}

	static final List<Piece> PIECES = new ArrayList<Piece>();

	private EarthArmorModel(){}

	private static Piece add(int bone, double[] skin, double x, double y, double z, double w, double h, double d, double rx, double ry, double rz){
		Piece piece = new Piece();
		GuardianModel.Box box = new GuardianModel.Box();
		piece.bone = bone;
		piece.box = box;
		piece.rune = skin == SLATE_RUNE || skin == STONE_RUNE;
		box.material = skin == GOLD ? GuardianModel.GOLD : skin == CRYSTAL ? GuardianModel.CRYSTAL : GuardianModel.STONE;
		box.x = x;
		box.y = y;
		box.z = z;
		box.hx = w / 2;
		box.hy = h / 2;
		box.hz = d / 2;
		box.turn = GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.at(0, 0, 0), 2, rz), 1, ry), 0, rx);
		for (int f = 0; f < 6; f++){
			double wide = f < 4 ? w : d, high = f < 2 ? d : h;
			// the drawing of the runes only where there is room for it, plain stone on the thin sides
			double[] s = piece.rune && Math.min(wide, high) < 2.0D ? skin == SLATE_RUNE ? SLATE : STONE : skin;
			boolean whole = s == SLATE_RUNE || s == STONE_RUNE;
			double tw = whole ? s[2] : Math.min(s[2], wide * DENSE), th = whole ? s[3] : Math.min(s[3], high * DENSE);
			double ox = (s[2] - tw) * GuardianShapes.hash(5, PIECES.size(), f);
			box.uv[f * 4] = (s[0] + ox) / TEXTURE;
			box.uv[f * 4 + 1] = s[1] / TEXTURE;
			box.uv[f * 4 + 2] = (s[0] + ox + tw) / TEXTURE;
			box.uv[f * 4 + 3] = (s[1] + th) / TEXTURE;
		}
		PIECES.add(piece);
		return piece;
	}

	/** A crystal that grows to a point, on both sides. */
	private static void shards(int bone, double x, double y, double z, double w, double h, double rx, double rz){
		int from = PIECES.size();
		if (x == 0) add(bone, CRYSTAL, x, y, z, w, h, w, rx, 45, rz);
		else pair(bone, CRYSTAL, x, y, z, w, h, w, rx, 45, rz);
		for (int i = from; i < PIECES.size(); i++) PIECES.get(i).shard = true;
	}

	/** The same on both sides. x and the turns are given for the right one, which is at +x. */
	private static void pair(int bone, double[] skin, double x, double y, double z, double w, double h, double d, double rx, double ry, double rz){
		add(bone, skin, x, y, z, w, h, d, rx, ry, rz);
		add(bone == RIGHT ? LEFT : bone, skin, -x, y, z, w, h, d, rx, -ry, -rz);
	}

	static {
		// ---- the trunk
		add(BODY, SLATE, 0, -5.9D, 0, 8.8D, 11.6D, 4.9D, 0, 0, 0);
		pair(BODY, STONE_RUNE, 2.45D, -3.2D, -3.0D, 4.8D, 5.4D, 1.8D, -6, -16, 0);
		pair(BODY, GOLD, 2.5D, -6.1D, -3.05D, 5.0D, 0.8D, 1.9D, 0, -16, 10);
		pair(BODY, SLATE, 1.75D, -7.7D, -2.75D, 3.0D, 2.0D, 1.0D, 0, -8, 0);
		pair(BODY, SLATE, 1.6D, -9.8D, -2.65D, 2.7D, 1.9D, 0.9D, 0, -8, 0);
		pair(BODY, STONE, 4.3D, -8.4D, 0, 0.9D, 4.6D, 4.4D, 0, 0, 4);
		// the frame of the core and the core: a diamond
		add(BODY, GOLD, 0, -3.7D, -4.0D, 3.5D, 3.5D, 1.2D, 0, 0, 45);
		add(BODY, CRYSTAL, 0, -3.7D, -4.3D, 2.2D, 2.2D, 1.4D, 0, 0, 45).box.material = GuardianModel.CORE;
		// belt and hips
		add(BODY, GOLD, 0, -11.5D, 0, 9.4D, 1.3D, 5.6D, 0, 0, 0);
		add(BODY, STONE_RUNE, 0, -13.0D, -3.0D, 2.8D, 4.0D, 0.9D, 7, 0, 0);
		pair(BODY, STONE, 5.1D, -13.2D, 0, 1.0D, 3.8D, 4.6D, 0, 0, 14);
		// collar
		pair(BODY, STONE, 5.0D, 0.9D, 0.6D, 1.2D, 3.0D, 5.4D, 0, 8, -14);
		pair(BODY, GOLD, 5.35D, 2.5D, 0.6D, 1.4D, 0.6D, 5.6D, 0, 8, -14);
		add(BODY, SLATE_RUNE, 0, 0.6D, 4.7D, 7.6D, 4.2D, 1.2D, 12, 0, 0);
		add(BODY, GOLD, 0, 2.8D, 5.15D, 7.8D, 0.6D, 1.4D, 12, 0, 0);
		// the back, with the crystals of the Guardian growing out of it
		add(BODY, SLATE_RUNE, 0, -5.2D, 3.3D, 7.4D, 7.4D, 2.0D, 0, 0, 0);
		shards(BODY, 0, -2.6D, 6.3D, 2.5D, 10.0D, 34, 0);
		shards(BODY, 3.0D, -2.4D, 5.8D, 2.0D, 8.6D, 30, -30);
		shards(BODY, 2.4D, -7.0D, 5.0D, 1.6D, 5.6D, 40, -44);

		// ---- the shoulders: two layers of rock, a rim of gold, crystals
		pair(RIGHT, STONE, 2.0D, 1.2D, 0, 6.4D, 4.6D, 6.6D, 0, 0, -10);
		pair(RIGHT, SLATE_RUNE, 3.0D, 3.4D, 0, 7.0D, 2.6D, 7.4D, 0, 0, -20);
		pair(RIGHT, GOLD, 2.6D, -1.2D, 0, 6.8D, 0.8D, 7.0D, 0, 0, -10);
		pair(RIGHT, STONE, 6.5D, 3.6D, 0, 2.0D, 4.6D, 4.6D, 0, 0, -38);
		shards(RIGHT, 4.0D, 6.6D, 0.8D, 2.5D, 8.4D, 10, -26);
		shards(RIGHT, 1.8D, 5.8D, 2.0D, 1.9D, 6.0D, 26, -8);
		shards(RIGHT, 6.6D, 5.6D, -0.6D, 1.8D, 6.0D, -6, -52);
		// ---- the arms and the fists
		pair(RIGHT, SLATE, 1.0D, -3.0D, 0, 4.7D, 3.4D, 4.7D, 0, 0, 0);
		pair(RIGHT, STONE_RUNE, 1.2D, -6.4D, 0, 5.8D, 4.6D, 5.8D, 0, 0, 0);
		pair(RIGHT, GOLD, 1.2D, -4.2D, 0, 6.2D, 0.8D, 6.2D, 0, 0, 0);
		pair(RIGHT, GOLD, 1.2D, -8.4D, 0, 5.9D, 0.6D, 5.9D, 0, 0, 0);
		pair(RIGHT, CRYSTAL, 4.7D, -4.6D, 0, 1.2D, 5.0D, 2.0D, 0, 0, -16);
		pair(RIGHT, SLATE, 1.0D, -9.7D, 0, 5.0D, 2.2D, 5.2D, 0, 0, 0);
		pair(RIGHT, STONE, 1.0D, -10.4D, -2.3D, 5.2D, 1.4D, 1.3D, 0, 0, 0);

		// ---- the four plates in the air: each around its own middle
		for (int i = 0; i < am2.armor.earth.EarthArmorRules.PLATES; i++){
			add(PLATES, SLATE_RUNE, 0, 0, 0, 3.8D, 5.8D, 1.1D, 0, 0, 0).plate = i;
			add(PLATES, GOLD, 0, 3.1D, 0, 4.2D, 0.7D, 1.4D, 0, 0, 0).plate = i;
			add(PLATES, STONE, 0, -3.5D, 0, 2.3D, 1.5D, 0.9D, 0, 0, 0).plate = i;
			add(PLATES, CRYSTAL, 0, 0, 0, 1.2D, 1.2D, 1.6D, 0, 0, 45).plate = i;
		}
	}
}
