package am2.entities.dryad;

import am2.entities.EntityDryad;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

/** What a dryad does for herself, when nobody needs her: she smells flowers, sits by the water, dances in the rain and sleeps against a tree. */
public final class DryadLife {
	private DryadLife(){
	}

	public static boolean night(World world){
		long time = world.getWorldTime() % 24000;
		return !world.provider.hasNoSky && time >= 13000 && time < 23000;
	}

	/** Goes to a place, turns to something and stays there for a while in one pose. */
	private abstract static class Moment extends EntityAIBase {
		final EntityDryad dryad;
		private final int pose;
		/** Where she goes and what she turns to. */
		double x, y, z, seeX, seeZ;
		/** How long she stays. */
		int length;
		private int wait, walk, time;

		Moment(EntityDryad dryad, int pose){
			this.dryad = dryad;
			this.pose = pose;
			wait = rest() / 2;
			setMutexBits(3);
		}

		/** A place for it, close to her. */
		abstract boolean find(World world);

		/** Whether it still makes sense. */
		abstract boolean fits(World world);

		/** Until the next time, in ticks. */
		abstract int rest();

		/** How close she has to come. */
		double reach(){
			return 1.2D;
		}

		private boolean busy(){
			return dryad.getAttackTarget() != null || dryad.order() == EntityDryad.FOLLOWS || dryad.getAITarget() != null;
		}

		@Override
		public boolean shouldExecute(){
			// asked every third tick
			if ((wait -= 3) > 0) return false;
			wait = 60;
			return !busy() && fits(dryad.worldObj) && find(dryad.worldObj);
		}

		@Override
		public void startExecuting(){
			walk = 200;
			time = 0;
			dryad.getNavigator().tryMoveToXYZ(x, y, z, DryadAI.WALK);
		}

		@Override
		public boolean continueExecuting(){
			return walk > 0 && time < length && !busy() && fits(dryad.worldObj);
		}

		@Override
		public void updateTask(){
			double dx = x - dryad.posX, dz = z - dryad.posZ;
			if (time == 0 && (dx * dx + dz * dz > reach() * reach() || Math.abs(y - dryad.posY) > 1.2D)){
				if (--walk % 20 == 0) dryad.getNavigator().tryMoveToXYZ(x, y, z, DryadAI.WALK);
				return;
			}
			if (time++ == 0){
				dryad.getNavigator().clearPathEntity();
				arrive();
			}
			dryad.setHands(pose);
			dryad.turnTo(seeX, seeZ);
			during(time);
		}

		void arrive(){
		}

		void during(int time){
		}

		@Override
		public void resetTask(){
			dryad.setHands(EntityDryad.IDLE);
			dryad.getNavigator().clearPathEntity();
			wait = rest();
		}

		/** Room for her at this block, with ground below. */
		static boolean free(World world, int x, int y, int z){
			return World.doesBlockHaveSolidTopSurface(world, x, y - 1, z) && open(world, x, y, z) && open(world, x, y + 1, z);
		}

		private static boolean open(World world, int x, int y, int z){
			Material material = world.getBlock(x, y, z).getMaterial();
			return !material.blocksMovement() && !material.isLiquid() && material != Material.fire;
		}

		/** The one of these places that is closest to her and that this accepts. */
		boolean search(World world, int r, int up){
			ChunkCoordinates middle = dryad.home();
			int cx = MathHelper.floor_double(dryad.posX), cy = MathHelper.floor_double(dryad.posY), cz = MathHelper.floor_double(dryad.posZ);
			double best = Double.MAX_VALUE, bx = 0, by = 0, bz = 0, sx = 0, sz = 0;
			if (!world.checkChunksExist(cx - r - 1, cy, cz - r - 1, cx + r + 1, cy, cz + r + 1)) return false;
			for (int i = cx - r; i <= cx + r; i++) for (int k = cz - r; k <= cz + r; k++){
				if (middle != null && Math.max(Math.abs(i - middle.posX), Math.abs(k - middle.posZ)) > EntityDryad.STROLL + 7) continue;
				for (int j = cy - up; j <= cy + up; j++){
					double far = dryad.getDistanceSq(i + 0.5D, j, k + 0.5D) + dryad.getRNG().nextInt(12);
					if (far >= best || !accept(world, i, j, k)) continue;
					best = far;
					bx = x;
					by = y;
					bz = z;
					sx = seeX;
					sz = seeZ;
				}
			}
			x = bx;
			y = by;
			z = bz;
			seeX = sx;
			seeZ = sz;
			return best < Double.MAX_VALUE;
		}

		/** Sets the place and what she turns to when this block is one for it. */
		boolean accept(World world, int i, int j, int k){
			return false;
		}
	}

	private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

	/** At night she sleeps with her back against a tree, or where she is when there is none. */
	public static final class Sleep extends Moment {
		private boolean tree;

		public Sleep(EntityDryad dryad){
			super(dryad, EntityDryad.SLEEPS);
		}

		@Override
		boolean fits(World world){
			return night(world);
		}

		@Override
		boolean find(World world){
			length = Integer.MAX_VALUE;
			tree = search(world, 12, 3);
			if (!tree){
				x = dryad.posX;
				y = dryad.posY;
				z = dryad.posZ;
				double way = Math.toRadians(dryad.rotationYaw);
				seeX = x - 9 * Math.sin(way);
				seeZ = z + 9 * Math.cos(way);
			}
			return dryad.onGround;
		}

		@Override
		boolean accept(World world, int i, int j, int k){
			if (!world.getBlock(i, j, k).isWood(world, i, j, k) || !world.getBlock(i, j + 1, k).isWood(world, i, j + 1, k)) return false;
			int turn = dryad.getRNG().nextInt(4);
			for (int n = 0; n < 4; n++){
				int[] side = SIDES[(n + turn) % 4];
				if (!free(world, i + side[0], j, k + side[1]) || !free(world, i + 2 * side[0], j, k + 2 * side[1])) continue;
				x = i + 0.5D + 0.86D * side[0];
				y = j;
				z = k + 0.5D + 0.86D * side[1];
				seeX = i + 0.5D + 9 * side[0];
				seeZ = k + 0.5D + 9 * side[1];
				return true;
			}
			return false;
		}

		@Override
		void arrive(){
			if (tree) dryad.setPosition(x, dryad.posY, z);
		}

		@Override
		int rest(){
			return 60;
		}
	}

	/** She dances when it rains on her. */
	public static final class Dance extends Moment {
		public Dance(EntityDryad dryad){
			super(dryad, EntityDryad.DANCES);
		}

		@Override
		boolean fits(World world){
			return dryad.inRain() && !night(world);
		}

		@Override
		boolean find(World world){
			x = dryad.posX;
			y = dryad.posY;
			z = dryad.posZ;
			seeX = x;
			seeZ = z + 9;
			length = 240;
			return dryad.onGround;
		}

		@Override
		int rest(){
			return 200 + dryad.getRNG().nextInt(300);
		}
	}

	/** She kneels at a flower and touches it. */
	public static final class Smell extends Moment {
		public Smell(EntityDryad dryad){
			super(dryad, EntityDryad.TOUCHES);
		}

		@Override
		boolean fits(World world){
			return !dryad.inRain() && !night(world);
		}

		@Override
		boolean find(World world){
			length = 70;
			return search(world, 8, 2);
		}

		@Override
		boolean accept(World world, int i, int j, int k){
			if (!Plants.isFlower(world.getBlock(i, j, k))) return false;
			int turn = dryad.getRNG().nextInt(4);
			for (int n = 0; n < 4; n++){
				int[] side = SIDES[(n + turn) % 4];
				if (!free(world, i + side[0], j, k + side[1])) continue;
				x = i + 0.5D + 0.9D * side[0];
				y = j;
				z = k + 0.5D + 0.9D * side[1];
				seeX = i + 0.5D;
				seeZ = k + 0.5D;
				return true;
			}
			return false;
		}

		@Override
		double reach(){
			return 0.7D;
		}

		@Override
		int rest(){
			return 500 + dryad.getRNG().nextInt(700);
		}
	}

	/** She sits down on the bank and looks at the water. */
	public static final class Bank extends Moment {
		public Bank(EntityDryad dryad){
			super(dryad, EntityDryad.SITS);
		}

		@Override
		boolean fits(World world){
			return !dryad.inRain() && !night(world);
		}

		@Override
		boolean find(World world){
			length = 240 + dryad.getRNG().nextInt(200);
			return search(world, 12, 2);
		}

		@Override
		boolean accept(World world, int i, int j, int k){
			// the ground is j - 1, and so is the water
			if (world.getBlock(i, j - 1, k).getMaterial() != Material.water || !world.isAirBlock(i, j, k)) return false;
			for (int[] side : SIDES){
				Block next = world.getBlock(i - side[0], j - 1, k - side[1]);
				if (next.getMaterial() != Material.water || !free(world, i + side[0], j, k + side[1])) continue;
				x = i + 0.5D + side[0];
				y = j;
				z = k + 0.5D + side[1];
				seeX = i + 0.5D - 4 * side[0];
				seeZ = k + 0.5D - 4 * side[1];
				return true;
			}
			return false;
		}

		@Override
		double reach(){
			return 0.7D;
		}

		@Override
		int rest(){
			return 900 + dryad.getRNG().nextInt(1200);
		}
	}
}
