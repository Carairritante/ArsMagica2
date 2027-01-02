package am2.bosses.orathion.fight;

import am2.bosses.magic.SpellElement;
import am2.bosses.orathion.OrathionPose;
import am2.cinematics.ritual.OrathionRitual;
import am2.network.AMDataWriter;
import am2.network.AMNetHandler;
import am2.network.AMPacketIDs;
import am2.spell.arsenal.ArsenalRules;
import am2.spell.components.Tornado;
import am2.worldgen.orathion.OrathionRealm;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.util.Vec3;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * What Orathion does to the players, one class for each thing. Everything is announced on the ground
 * before it lands, and everything can be walked, jumped or flown out of.
 */
final class OrathionAttacks {
	/** Names shown on the screen (OrathionShow.NAME); the first five are the Golden spells, in the order he uses them. */
	static final int STORM = 0, CUT = 1, ARSENAL = 2, COLOSSUS = 3, PASSAGE = 4, STOP = 5, ALL_TEN = 6;
	static final int FIRST_VOLLEY = ArsenalRules.CHANNEL_TICKS + ArsenalRules.waveTick(0);
	private static final int FLOOR = OrathionRealm.FLOOR_Y;

	private OrathionAttacks() {}

	static OrathionFight.Attack common(OrathionFight f, int which) {
		switch (which) {
			case 0: return new Fists(f, f.phase() == 3 ? 3 : f.phase());
			case 1: return new Sweep(f);
			case 2: return new Planets(f, 4 + 3 * f.phase());
			default: return new Gaze(f);
		}
	}

	static OrathionFight.Attack golden(OrathionFight f, int which) {
		OrathionShow.at(f.world, 0, OrathionShow.NAME, f.cx, FLOOR, 0, which);
		f.sound("phrase", 1.1F);
		switch (which) {
			case STORM: return new Storm(f, f.phase() == 3 ? 3 : 1);
			case CUT: return new Cuts(f, f.phase() == 3 ? 6 : 3);
			case ARSENAL: return new Arsenal(f);
			case COLOSSUS: return new Grasp(f);
			default: return new Passage(f, f.phase() == 3 ? 3 : 1);
		}
	}

	private static double x(OrathionFight f, EntityPlayer p) { return p == null ? f.cx : p.posX; }

	private static double z(EntityPlayer p) { return p == null ? 0D : p.posZ; }

	// ---------------------------------------------------------------- his own

	/** The hand that holds all magic comes down closed. Then a ring runs along the ground, to be jumped. */
	private static final class Fists extends OrathionFight.Attack {
		private static final int WARN = 32, STAY = 60;
		private final int count;
		private final List<double[]> places = new ArrayList<double[]>();
		private final List<Set<UUID>> met = new ArrayList<Set<UUID>>();

		Fists(OrathionFight f, int count) {
			super(f);
			this.count = count;
		}

		@Override
		void tick() {
			if (age == 0) f.boss.setPose(OrathionPose.FIST, 14);
			if (age % 26 == 0 && places.size() < count) {
				EntityPlayerMP p = f.anyone();
				// the first where they stand, the others where they are running to
				double[] at = places.isEmpty() ? f.onDisc(x(f, p), z(p), 8D) : f.ahead(p, OrathionRules.LEAD_FIST, 8D);
				places.add(at);
				met.add(new HashSet<UUID>());
				OrathionShow.at(f.world, 0, OrathionShow.AIM, at[0], FLOOR, at[1], OrathionRules.FIST_RADIUS, WARN);
				f.limb(this, EntityOrathionLimb.Kind.FIST, at[0], FLOOR, at[1], WARN, STAY);
				f.sound("fight.fist_fall", at[0], at[1], 1F);
			}
			for (int i = 0; i < places.size(); i++) {
				double[] at = places.get(i);
				int since = age - i * 26 - WARN;
				if (since == 0) {
					f.hurtCircle(at[0], at[1], OrathionRules.FIST_RADIUS, 16D, OrathionRules.FIST);
					OrathionShow.at(f.world, 0, OrathionShow.IMPACT, at[0], FLOOR, at[1], 1.6D, OrathionRules.WAVE_REACH, 12D);
					f.sound("fight.fist_hit", at[0], at[1], .95F + .1F * f.random.nextFloat());
				}
				if (since <= 0) continue;
				for (EntityPlayerMP p : f.standing()) {
					double dx = p.posX - at[0], dz = p.posZ - at[1];
					if (p.posY < FLOOR + 1D && OrathionRules.waveMeets(Math.sqrt(dx * dx + dz * dz), since) && met.get(i).add(p.getUniqueID()) && f.hurt(p, OrathionRules.WAVE)) OrathionFight.push(p, 0, .75D, 0);
				}
			}
			if (age >= (count - 1) * 26 + WARN + STAY) over = true;
		}
	}

	/** An open palm sweeps a band of the disc from side to side, and comes back over another. */
	private static final class Sweep extends OrathionFight.Attack {
		private static final int WARN = 34, PASS = 34;
		private double z;
		private int dir;
		private EntityOrathionLimb hand;
		private final Set<UUID> met = new HashSet<UUID>();

		Sweep(OrathionFight f) {
			super(f);
			dir = f.random.nextBoolean() ? 1 : -1;
		}

		@Override
		void tick() {
			int step = age % (WARN + PASS + 6), pass = age / (WARN + PASS + 6);
			if (pass >= 2) {
				over = true;
				return;
			}
			if (step == 0) {
				z = Math.max(-26D, Math.min(26D, z(f.anyone())));
				met.clear();
				dir = -dir;
				f.boss.setPose(OrathionPose.REACH, 18);
				OrathionShow.at(f.world, 0, OrathionShow.LINE, f.cx, FLOOR, z, 1, 0, 46D, OrathionRules.SWEEP_HALF, WARN, PASS - 8);
				hand = f.limb(this, EntityOrathionLimb.Kind.SWEEP, f.cx - dir * OrathionStrike.SWEEP_EDGE,
						FLOOR, z, WARN - OrathionStrike.SWEEP_LEAD, PASS + OrathionStrike.SWEEP_LEAD);
				f.sound("arm", 1F);
			}
			if (step == WARN - 4) f.sound("fight.sweep", 1F);
			if (step < WARN || hand == null) return;
			double at = f.cx + dir * (-OrathionStrike.SWEEP_EDGE + 2 * OrathionStrike.SWEEP_EDGE * (step - WARN) / PASS);
			hand.setPosition(at, FLOOR, z);
			for (EntityPlayerMP p : f.standing()) {
				if (Math.abs(p.posX - at) > 5D || Math.abs(p.posZ - z) > OrathionRules.SWEEP_HALF || p.posY > FLOOR + 13D || !met.add(p.getUniqueID())) continue;
				if (f.hurt(p, OrathionRules.SWEEP)) OrathionFight.push(p, dir * 1.6D, .7D, 0);
			}
		}
	}

	/** Dead worlds out of their orbits, onto the disc. */
	private static final class Planets extends OrathionFight.Attack {
		private static final int FALL = 40, GAP = 9;
		private final int count;
		private final List<double[]> places = new ArrayList<double[]>();

		private final List<Integer> impacts = new ArrayList<Integer>();
		private int next;

		Planets(OrathionFight f, int count) {
			super(f);
			this.count = count;
		}

		@Override
		void tick() {
			if (age == 0) f.boss.setPose(OrathionPose.CAST, 16);
			if (age == next && places.size() < count) {
				List<EntityPlayerMP> ready = f.standing();
				int width = Math.min(count - places.size(), OrathionRules.volley(ready.size()));
				if (width == 1) {
					EntityPlayerMP p = f.anyone();
					double r = places.size() % 2 == 0 ? 2D : 8D + 12D * f.random.nextDouble(), a = f.random.nextDouble() * Math.PI * 2;
					// every fourth falls where they are running to
					if (places.size() % 4 == 2) warn(f.ahead(p, OrathionRules.LEAD_PLANET, 3D));
					else warn(f.onDisc(x(f, p) + Math.cos(a) * r, z(p) + Math.sin(a) * r, 3D));
					next += GAP;
				} else {
					// Consume one time slot per planet. Never add projectiles or shorten the warning.
					int start = places.size();
					for (int j = 0; j < width; j++) {
						EntityPlayerMP target = f.raidTarget(ready);
						if (target == null) break;
						double[] at = f.onDisc(target.posX, target.posZ, 3D);
						warn(at);
						for (java.util.Iterator<EntityPlayerMP> it = ready.iterator(); it.hasNext();) {
							EntityPlayerMP other = it.next();
							double[] point = f.onDisc(other.posX, other.posZ, 3D);
							if (!OrathionRules.separate(point[0], point[1], at)) it.remove();
						}
					}
					next += (places.size() - start) * GAP;
				}
			}
			for (int i = 0; i < places.size(); i++) if (age == impacts.get(i)) {
				double[] at = places.get(i);
				f.hurtCircle(at[0], at[1], OrathionRules.PLANET_RADIUS, 11D, OrathionRules.PLANET);
				OrathionShow.at(f.world, 0, OrathionShow.IMPACT, at[0], FLOOR, at[1], 1.1D, 0, 6.5D);
				f.sound("fight.planet_land", at[0], at[1], .9F + .2F * f.random.nextFloat());
			}
			if (age > count * GAP + FALL) over = true;
		}

		private void warn(double[] at) {
			places.add(at);
			impacts.add(age + FALL);
			OrathionShow.at(f.world, 0, OrathionShow.PLANET, at[0], FLOOR, at[1], OrathionRules.PLANET_RADIUS, FALL, 1 + f.random.nextInt(6));
			// one voice for every two of them, or they are only noise
			if (places.size() % 2 == 1) f.sound("fight.planet_fall", at[0], at[1], .92F + .16F * f.random.nextFloat());
		}
	}

	/** What he looks at burns. The light follows a player, slower than they run. */
	private static final class Gaze extends OrathionFight.Attack {
		private static final int WARN = 26, LAST = 150;
		private double x, z;

		Gaze(OrathionFight f) {
			super(f);
		}

		@Override
		void tick() {
			if (age == 0) {
				EntityPlayerMP p = f.anyone();
				double[] at = f.onDisc(x(f, p) + 12D * (f.random.nextBoolean() ? 1 : -1), z(p) - 9D, 2D);
				x = at[0];
				z = at[1];
				f.boss.setPose(OrathionPose.POINT, 16);
			}
			f.boss.setGaze(Vec3.createVectorHelper(x, FLOOR, z));
			if (age == 2) f.sound("fight.gaze_charge", 1F);
			if (age > WARN) {
				EntityPlayerMP p = f.nearest(x, z);
				if (p != null) {
					double dx = p.posX - x, dz = p.posZ - z, far = Math.sqrt(dx * dx + dz * dz), k = Math.min(1D, OrathionRules.GAZE_SPEED / Math.max(far, .01D));
					x += dx * k;
					z += dz * k;
				}
				if (age % 5 == 0) f.hurtCircle(x, z, OrathionRules.GAZE_RADIUS, 60D, OrathionRules.GAZE);
			}
			if (age % 2 == 0) OrathionShow.at(f.world, f.boss.getEntityId(), OrathionShow.GAZE, x, FLOOR, z, age > WARN ? 1 : 0);
			if (age >= LAST) stop();
		}

		@Override
		void stop() {
			over = true;
			if (age > WARN) f.sound("fight.gaze_end", x, z, 1F);
			f.boss.setGaze(null);
		}
	}

	// ---------------------------------------------------------------- the five Golden spells

	/** The Tornado: walks after the players and pulls. Blows on its eye scatter it. */
	private static final class Storm extends OrathionFight.Attack {
		private static final int LAST = 300;
		private final int count;
		private final double[][] at;
		private final int[] blows, ids;
		private final EntityOrathionLimb[] eyes;
		private final float radius;

		private final int extra;

		Storm(OrathionFight f, int count) {
			super(f);
			extra = OrathionRules.volley(f.standing().size()) - 1;
			this.count = count;
			at = new double[count][];
			blows = new int[count];
			ids = new int[count];
			eyes = new EntityOrathionLimb[count];
			radius = count == 1 ? 15F : 8F;
		}

		@Override
		void tick() {
			if (age == 0) {
				f.boss.setPose(OrathionPose.CAST, 16);
				for (int i = 0; i < count; i++) {
					double a = Math.PI * 2 * i / count - Math.PI / 2;
					at[i] = new double[]{f.cx + Math.cos(a) * 22D, Math.sin(a) * 22D};
					eyes[i] = f.limb(this, EntityOrathionLimb.Kind.STORM, at[i][0], FLOOR, at[i][1], 30, 0);
					ids[i] = eyes[i].getEntityId();
					eyes[i].signal(required(), 0);
				}
				f.sound("sky_split", 1.2F);
			}
			boolean any = false;
			for (int i = 0; i < count; i++) {
				if (eyes[i] == null) continue;
				any = true;
				blow(i);
			}
			if (!any || age >= LAST) {
				stop();
				if (!any) f.answered();
			}
		}

		private int required() { return OrathionRules.STORM_BLOWS - (count > 1 ? 3 : 0) + extra; }

		private void blow(int i) {
			EntityPlayerMP near = f.nearest(at[i][0], at[i][1]);
			if (near != null && age > 30) {
				double dx = near.posX - at[i][0], dz = near.posZ - at[i][1], far = Math.sqrt(dx * dx + dz * dz), k = Math.min(1D, OrathionRules.STORM_SPEED / Math.max(.01D, far));
				at[i] = f.onDisc(at[i][0] + dx * k, at[i][1] + dz * k, 4D);
				eyes[i].setPosition(at[i][0], FLOOR, at[i][1]);
			}
			// the client walks it from place to place in 3 ticks
			if (age % 3 == 0) show(i);
			if (age < 30) return;
			for (EntityPlayerMP p : f.standing()) {
				if (p.capabilities.disableDamage) continue;
				double dx = at[i][0] - p.posX, dz = at[i][1] - p.posZ, far = Math.sqrt(dx * dx + dz * dz);
				if (far > radius * 2.4D || p.posY > FLOOR + 40D) continue;
				if (far < radius * .55D) {
					// inside: round and up, until it throws them out
					double up = p.posY < FLOOR + 14D ? .34D : -.1D;
					OrathionFight.push(p, -dz / Math.max(far, .5D) * .55D + dx * .06D, up, dx / Math.max(far, .5D) * .55D + dz * .06D);
					if (age % 14 == 0) f.hurt(p, OrathionRules.STORM);
				} else if (age % 2 == 0) {
					double pull = .10D * (1D - far / (radius * 2.4D)) + .03D;
					p.motionX += dx / far * pull;
					p.motionZ += dz / far * pull;
					p.velocityChanged = true;
				}
			}
		}

		private void show(int i) {
			int n = age % 9 == 0 ? 10 : 0;
			int[] ids = new int[n], metas = new int[n], bx = new int[n], by = new int[n], bz = new int[n];
			int found = 0;
			for (int k = 0; k < n; k++) {
				double a = f.random.nextDouble() * Math.PI * 2, r = radius * f.random.nextDouble();
				int x = (int)Math.floor(at[i][0] + Math.cos(a) * r), z = (int)Math.floor(at[i][1] + Math.sin(a) * r);
				Block b = f.world.getBlock(x, FLOOR - 1, z);
				if (b == Blocks.air) continue;
				ids[found] = Block.getIdFromBlock(b);
				metas[found] = f.world.getBlockMetadata(x, FLOOR - 1, z);
				bx[found] = x;
				by[found] = FLOOR - 1;
				bz[found++] = z;
			}
			AMNetHandler.INSTANCE.sendTornadoDebrisToClients(f.world, this.ids[i], at[i][0], FLOOR, at[i][1], radius, Math.max(1, LAST - age), LAST, 0xFFC93C, (byte)0,
					(byte)(count == 1 ? 5 : 3), ids, metas, bx, by, bz, found);
		}

		@Override
		boolean struck(EntityOrathionLimb limb, EntityPlayer by, SpellElement element) {
			for (int i = 0; i < count; i++) if (eyes[i] == limb) {
				if (++blows[i] >= required()) scatter(i);
				else limb.signal(required(), blows[i]);
			}
			return true;
		}

		private void scatter(int i) {
			OrathionShow.at(f.world, 0, OrathionShow.BREAK, at[i][0], FLOOR + 6D, at[i][1], 5D);
			AMNetHandler.INSTANCE.sendTornadoDebrisToClients(f.world, ids[i], at[i][0], FLOOR, at[i][1], radius, 0, LAST, 0xFFC93C, (byte)0, (byte)3, new int[0], new int[0], new int[0], new int[0], new int[0], 0);
			f.sound("guardian.ender.shatter", at[i][0], at[i][1], .8F);
			eyes[i].setDead();
			eyes[i] = null;
		}

		@Override
		void stop() {
			over = true;
			for (int i = 0; i < count; i++) if (eyes[i] != null) scatter(i);
		}
	}

	/** The World Slash: a white line across the disc, and the disc comes apart along it. */
	private static final class Cuts extends OrathionFight.Attack {
		private static final int WARN = 36, HOLD = 170;
		private final int count, gap;
		private final List<double[]> lines = new ArrayList<double[]>();
		private int hits;

		Cuts(OrathionFight f, int count) {
			super(f);
			this.count = count;
			gap = count > 3 ? 22 : 34;
		}

		@Override
		boolean alone() { return true; }

		@Override
		void tick() {
			if (age % gap == 0 && lines.size() < count) {
				EntityPlayerMP p = f.anyone();
				// from him outwards, each one crossing the last
				double a = lines.isEmpty() ? .5D * Math.PI + (f.random.nextDouble() - .5D) * .7D : Math.atan2(lines.get(lines.size() - 1)[3], lines.get(lines.size() - 1)[2]) + 1.1D + f.random.nextDouble();
				double[] on = lines.isEmpty() ? new double[]{x(f, p), z(p)} : f.ahead(p, OrathionRules.LEAD_CUT, 1D);
				double[] line = {on[0], on[1], Math.cos(a), Math.sin(a)};
				lines.add(line);
				f.boss.setPose(lines.size() % 2 == 1 ? OrathionPose.CAST : OrathionPose.POINT, 12);
				OrathionShow.at(f.world, 0, OrathionShow.LINE, line[0], FLOOR, line[1], line[2], line[3], 96D, OrathionRules.CUT_HALF, WARN);
				fan(line);
			}
			for (int i = 0; i < lines.size(); i++) {
				int since = age - i * gap - WARN;
				if (since == 0) land(lines.get(i));
				if (since >= 0 && since < 6) open(lines.get(i), since);
			}
			int end = (count - 1) * gap + WARN;
			if (age == end + 30 && hits == 0) f.answered();
			if (age >= end + HOLD) stop();
		}

		/** The plane through his chest and the line, as rays from him: the same drawing as the players' own cut. */
		private void fan(double[] line) {
			Vec3 eye = f.boss.getCore();
			AMDataWriter w = new AMDataWriter().add(f.boss.getEntityId()).add(1).add((float)eye.xCoord).add((float)eye.yCoord).add((float)eye.zCoord).add(40F).add(190F).add(1);
			int points = 32;
			w.add(points);
			for (int i = 0; i < points; i++) {
				double k = -90D + 180D * i / (points - 1);
				double dx = line[0] + line[2] * k - eye.xCoord, dy = FLOOR - eye.yCoord, dz = line[1] + line[3] * k - eye.zCoord, far = Math.sqrt(dx * dx + dy * dy + dz * dz);
				w.add((float)(dx / far)).add((float)(dy / far)).add((float)(dz / far));
			}
			w.add(8).add(0xFFD76A).add(WARN).add(0);
			AMNetHandler.INSTANCE.sendPacketToAllClientsNear(f.world.provider.dimensionId, f.cx, FLOOR, 0, 320, AMPacketIDs.SLASH_FX, w.generate());
			f.sound("slash.anticipation", .7F);
		}

		private void land(double[] line) {
			for (EntityPlayerMP p : f.standing()) {
				if (p.posY > FLOOR + 40D || OrathionRules.fromLine(p.posX, p.posZ, line[0], line[1], line[2], line[3]) > OrathionRules.CUT_HALF) continue;
				if (f.hurt(p, count > 3 ? OrathionRules.CUTS : OrathionRules.CUT)) hits++;
			}
			// the pieces that fly, drawn by every client
			List<int[]> pieces = new ArrayList<int[]>();
			for (double k = -44D; k <= 44D && pieces.size() < 48; k += 1.8D) {
				int x = (int)Math.floor(line[0] + line[2] * k), z = (int)Math.floor(line[1] + line[3] * k);
				Block b = f.world.getBlock(x, FLOOR - 1, z);
				if (b != Blocks.air) pieces.add(new int[]{x, FLOOR - 1, z, Block.getIdFromBlock(b), f.world.getBlockMetadata(x, FLOOR - 1, z)});
			}
			AMDataWriter w = new AMDataWriter().add(f.boss.getEntityId()).add(1).add(8).add(0xFFD76A).add(0).add(0).add(pieces.size());
			for (int[] piece : pieces) {
				for (int v : piece) w.add(v);
				w.add((float)-line[3]).add(0F).add((float)line[2]).add((float)line[2]).add(0F).add((float)line[3]);
			}
			AMNetHandler.INSTANCE.sendPacketToAllClientsNear(f.world.provider.dimensionId, f.cx, FLOOR, 0, 320, AMPacketIDs.SLASH_HIT, w.generate());
			f.sound("slash.world", 1F);
			f.sound("slash.stone", line[0], line[1], .8F);
		}

		/** The gap in the disc, a sixth of it on each tick. */
		private void open(double[] line, int part) {
			for (int x = -46; x <= 46; x++) for (int z = -46; z <= 46; z++) {
				if (Math.floorMod(x + z * 7, 6) != part) continue;
				int wx = OrathionRealm.centerX(f.slot) + x;
				if (OrathionRules.fromLine(wx + .5D, z + .5D, line[0], line[1], line[2], line[3]) > 1.1D) continue;
				for (int y = FLOOR + 3; y >= FLOOR - 26; y--) if (f.world.getBlock(wx, y, z) != Blocks.air) f.world.setBlock(wx, y, z, Blocks.air, 0, 2);
			}
		}

		@Override
		void stop() {
			over = true;
			OrathionRealm.restore(f.world, f.slot);
		}
	}

	/** The Arsenal of Kings, with him as its king. One circle on the disc is out of its reach. */
	private static final class Arsenal extends OrathionFight.Attack {
		private static final int CHARGE = ArsenalRules.CHANNEL_TICKS, IMPACT = CHARGE + ArsenalRules.IMPACT_TICK;
		/** Where the gates stand, how far ahead the giant sword lands, and how wide. */
		private static final double FROM_Z = -58D, AIM = 62D, GIANT = 30D;
		private double[] shelter;
		private int hits;

		Arsenal(OrathionFight f) {
			super(f);
			shelter = f.takeShelter();
		}

		@Override
		boolean protectsRoute() { return !over; }

		@Override
		boolean alone() { return true; }

		@Override
		void tick() {
			if (age == 0) {
				f.boss.setPose(OrathionPose.PULL_PLANET, 40);
				// Operator-forced casts bypass the planner but still need a visible destination.
				if (shelter == null) shelter = new double[]{f.cx + 34D, 0};
				begin();
				OrathionShow.at(f.world, 0, OrathionShow.SHELTER, shelter[0], FLOOR, shelter[1], OrathionRules.SHELTER_RADIUS, IMPACT + 20);
			}
			if (age == CHARGE) {
				send(new AMDataWriter().add((byte)1).add(f.boss.getEntityId()));
				f.boss.setPose(OrathionPose.POINT, 14);
			}
			for (int k = 0; k < ArsenalRules.WAVES; k++) if (age == CHARGE + ArsenalRules.waveTick(k)) strike(OrathionRules.SWORDS, 100D);
			if (age == IMPACT) {
				strike(OrathionRules.GIANT, GIANT);
				OrathionShow.at(f.world, 0, OrathionShow.IMPACT, f.cx, FLOOR, FROM_Z + AIM, 2.6D, 0, 26D);
			}
			if (age == IMPACT + 24) {
				over = true;
				if (hits == 0) f.answered();
			}
		}

		private void strike(double share, double reach) {
			for (EntityPlayerMP p : f.standing()) {
				double dx = p.posX - shelter[0], dz = p.posZ - shelter[1], ax = p.posX - f.cx, az = p.posZ - FROM_Z - AIM;
				if (dx * dx + dz * dz <= OrathionRules.SHELTER_RADIUS * OrathionRules.SHELTER_RADIUS || ax * ax + az * az > reach * reach) continue;
				if (f.hurt(p, share)) hits++;
			}
		}

		private void begin() {
			Item[] swords = {Items.diamond_sword, Items.golden_sword, Items.iron_sword, Items.golden_sword, Items.stone_sword, Items.diamond_sword};
			int count = 24;
			AMDataWriter w = new AMDataWriter().add((byte)0).add(f.boss.getEntityId()).add(f.random.nextLong()).add(f.world.provider.dimensionId).add(f.cx).add((double)FLOOR).add(FROM_Z).add(0F).add(count);
			for (int i = 0; i < count; i++) w.add(Item.getIdFromItem(swords[i % swords.length])).add(0).add(false).add((byte)(i % 4));
			w.add(false).add((float)AIM).add((float)GIANT);
			send(w);
		}

		private void send(AMDataWriter w) {
			AMNetHandler.INSTANCE.sendPacketToAllClientsNear(f.world.provider.dimensionId, f.cx, FLOOR, 0, 320, AMPacketIDs.ARSENAL_SHOW, w.generate());
		}

		@Override
		void stop() {
			over = true;
			if (age < CHARGE) send(new AMDataWriter().add((byte)2).add(f.boss.getEntityId()));
		}
	}

	/** The Hand of the Colossus closes on a player and carries them up. Blows on it, from inside too, open it. */
	private static final class Grasp extends OrathionFight.Attack {
		private static final int HUNT = 50, HOLD = 70;
		private int lock, locked = -1;
		private EntityPlayerMP prey;
		private EntityOrathionLimb hand;
		private double[] at;
		private int blows;
		private boolean held;
		private int rescue;

		Grasp(OrathionFight f) {
			super(f);
		}

		@Override
		boolean protectsRoute() { return !over && (locked < 0 || age <= locked + lock); }

		@Override
		void tick() {
			if (age == 0) {
				prey = f.anyone();
				if (prey == null) {
					over = true;
					return;
				}
				f.boss.setPose(OrathionPose.REACH, 24);
				OrathionShow.at(f.world, prey.getEntityId(), OrathionShow.HUNT, prey.posX, FLOOR, prey.posZ, OrathionRules.GRASP_RADIUS, HUNT);
			}
			if (!f.standing().contains(prey)) {
				if (hand != null) hand.signal(0, 0);
				held = false;
				over = true;
				return;
			}
			if (age >= HUNT && locked < 0) {
				at = f.onDisc(prey.posX, prey.posZ, 3D);
				lock = f.gripWarning();
				if (!f.floor().escape(prey.posX, prey.posZ, at[0], at[1], lock)) {
					if (age - HUNT >= 60) {
						over = true;
						return;
					}
					if ((age - HUNT) % 5 == 0) OrathionShow.at(f.world, prey.getEntityId(), OrathionShow.HUNT,
							prey.posX, FLOOR, prey.posZ, OrathionRules.GRASP_RADIUS, 5);
					return;
				}
				locked = age;
				OrathionShow.at(f.world, 0, OrathionShow.AIM, at[0], FLOOR, at[1], OrathionRules.GRASP_RADIUS, lock);
				hand = f.limb(this, EntityOrathionLimb.Kind.GRASP, at[0], FLOOR, at[1], lock, HOLD);
				f.sound("hand_reach", 1.1F);
			}
			if (locked < 0 || age < locked + lock) return;
			if (age == locked + lock) {
				double dx = prey.posX - at[0], dz = prey.posZ - at[1];
				held = !f.isFallen(prey) && !prey.capabilities.disableDamage && dx * dx + dz * dz < OrathionRules.GRASP_RADIUS * OrathionRules.GRASP_RADIUS && prey.posY < FLOOR + 16D;
				OrathionShow.at(f.world, 0, OrathionShow.IMPACT, at[0], FLOOR, at[1], .9D, 0, 8D);
				f.sound("hand_grab", at[0], at[1], 1F);
				rescue = OrathionRules.GRASP_BLOWS + OrathionRules.volley(f.standing().size()) - 1;
				if (held) hand.capture(prey.getEntityId(), OrathionRitual.isVictor(prey));
				hand.signal(held ? rescue : 0, 0);
				if (!held) f.answered();
			}
			if (held) {
				if (prey.isDead || prey.getHealth() <= 0F || f.isFallen(prey)) held = false;
				else if (prey.getDistanceSq(at[0], prey.posY, at[1]) > 100D) held = false;   // a step through the void takes them out
				else {
					double y = FLOOR + 5D;
					if (age % 2 == 0) prey.setPositionAndUpdate(at[0], y, at[1]);
					prey.fallDistance = 0F;
					OrathionFight.push(prey, 0, 0, 0);
				}
				if (!held) {
					hand.signal(0, 0);
					f.answered();
				}
			}
			if (age == locked + lock + HOLD) {
				hand.signal(0, 0);
				if (held) {
					f.hurt(prey, OrathionRules.GRASP);
					OrathionShow.at(f.world, 0, OrathionShow.IMPACT, at[0], FLOOR + 5D, at[1], 1.2D, 0);
					f.sound("fight.crush", at[0], at[1], 1F);
					OrathionFight.push(prey, 0, -.4D, .6D);
				}
				over = true;
			}
		}

		@Override
		void stop() {
			if (held && hand != null) hand.signal(0, 0);
			held = false;
		}

		@Override
		boolean struck(EntityOrathionLimb limb, EntityPlayer by, SpellElement element) {
			if (!held) return false;
			if (++blows >= rescue) {
				hand.signal(0, 0);
				held = false;
				OrathionShow.at(f.world, 0, OrathionShow.BREAK, at[0], FLOOR + 6D, at[1], 5D);
				f.sound("shield_crack", at[0], at[1], 1F);
				f.answered();
			} else hand.signal(rescue, blows);
			return true;
		}
	}

	/** The Arcane Passage: a shadow follows someone, and the hand comes up through the disc. */
	private static final class Passage extends OrathionFight.Attack {
		private static final int HUNT = 44, LOCK = 16, STAY = 54, GAP = 40;
		private final int count;
		private final List<EntityPlayerMP> prey = new ArrayList<EntityPlayerMP>();
		private final List<double[]> places = new ArrayList<double[]>();
		private int hits;

		Passage(OrathionFight f, int count) {
			super(f);
			this.count = count;
		}

		@Override
		void tick() {
			if (age == 0) f.boss.setPose(OrathionPose.REACH, 24);
			for (int i = 0; i < count; i++) {
				int since = age - i * GAP;
				if (since == 0) {
					EntityPlayerMP p = f.anyone();
					prey.add(p);
					if (p != null) OrathionShow.at(f.world, p.getEntityId(), OrathionShow.HUNT, p.posX, FLOOR, p.posZ, OrathionRules.PASSAGE_RADIUS, HUNT);
				}
				if (since == HUNT) {
					double[] at = f.onDisc(x(f, prey.get(i)), z(prey.get(i)), 5D);
					places.add(at);
					OrathionShow.at(f.world, 0, OrathionShow.AIM, at[0], FLOOR, at[1], OrathionRules.PASSAGE_RADIUS, LOCK);
					f.limb(this, EntityOrathionLimb.Kind.RISE, at[0], FLOOR, at[1], LOCK, STAY);
					f.sound("fight.passage_open", at[0], at[1], 1F);
				}
				if (since == HUNT + LOCK) {
					double[] at = places.get(i);
					for (EntityPlayerMP p : f.standing()) {
						double dx = p.posX - at[0], dz = p.posZ - at[1];
						if (dx * dx + dz * dz <= OrathionRules.PASSAGE_RADIUS * OrathionRules.PASSAGE_RADIUS && p.posY < FLOOR + 20D && f.hurt(p, OrathionRules.PASSAGE)) {
							hits++;
							OrathionFight.push(p, dx * .08D, 1.5D, dz * .08D);
						}
					}
					OrathionShow.at(f.world, 0, OrathionShow.IMPACT, at[0], FLOOR, at[1], 1.4D, 0, 11D);
					f.sound("fight.passage_burst", at[0], at[1], .95F + .1F * f.random.nextFloat());
				}
			}
			if (age >= (count - 1) * GAP + HUNT + LOCK + STAY) {
				over = true;
				if (hits == 0) f.answered();
			}
		}
	}

	// ---------------------------------------------------------------- the last page

	/** The full stop at the end of the page. Five different elements close it. */
	static final class FullStop extends OrathionFight.Attack {
		private static final int LAST = 260;
		private final Set<SpellElement> used = EnumSet.noneOf(SpellElement.class);
		private double closed;

		FullStop(OrathionFight f) {
			super(f);
		}

		@Override
		boolean alone() { return true; }

		@Override
		void tick() {
			if (age == 0) {
				f.boss.setPose(OrathionPose.PULL_PLANET, 30);
				OrathionShow.at(f.world, 0, OrathionShow.NAME, f.cx, FLOOR, 0, STOP);
				OrathionShow.at(f.world, 0, OrathionShow.STOP, f.cx, FLOOR + 12D, -6D, LAST);
				f.limb(this, EntityOrathionLimb.Kind.STOP, f.cx, FLOOR + 4D, -6D, 30, 0)
						.signal((int)OrathionRules.STOP_NEEDS, 0);
				f.sound("pull", 1F);
			}
			for (EntityPlayerMP p : f.standing()) if (age > 40 && !p.capabilities.disableDamage && age % 2 == 0) {
				double dx = f.cx - p.posX, dz = -6D - p.posZ, far = Math.max(4D, Math.sqrt(dx * dx + dz * dz)), k = .03D + .04D * age / LAST;
				p.motionX += dx / far * k;
				p.motionZ += dz / far * k;
				p.velocityChanged = true;
			}
			if (age == LAST) {
				OrathionShow.at(f.world, 0, OrathionShow.STOP_END, f.cx, FLOOR + 12D, -6D, 0);
				for (EntityPlayerMP p : f.standing()) f.hurt(p, OrathionRules.FULL_STOP);
				f.sound("fight.stop_burst", 1F);
				finish();
			}
		}

		@Override
		boolean struck(EntityOrathionLimb limb, EntityPlayer by, SpellElement element) {
			closed += OrathionRules.closing(used.add(element));
			limb.signal((int)OrathionRules.STOP_NEEDS, closed);
			if (closed >= OrathionRules.STOP_NEEDS && !over) {
				OrathionShow.at(f.world, 0, OrathionShow.STOP_END, f.cx, FLOOR + 12D, -6D, 1);
				f.sound("fight.stop_shut", 1F);
				finish();
				f.answered();
			}
			return true;
		}

		private void finish() {
			over = true;
			f.dismiss(this);
		}

		@Override
		void stop() {
			OrathionShow.at(f.world, 0, OrathionShow.STOP_END, f.cx, FLOOR + 12D, -6D, 1);
		}
	}

	// ---------------------------------------------------------------- what is not an attack

	/** After a Golden spell fails: his hand lies on the disc and his light is bare. The time to hit him. */
	static final class Spent extends OrathionFight.Attack {
		private static final int LAST = CounterWindow.LONG;

		Spent(OrathionFight f) {
			super(f);
		}

		@Override
		boolean alone() { return true; }

		@Override
		void tick() {
			if (age == 0) {
				f.boss.setPose(OrathionPose.EXHAUSTED, 20);
				f.openCounter(this, LAST);
				f.sound("fight.answered", 1F);
			}
			if (age >= LAST) over = true;
		}
	}

	/** A Law in the sky, and the rune that breaks it. */
	static final class Decree extends OrathionFight.Attack {
		private static final SpellElement[] ELEMENTS = {SpellElement.FIRE, SpellElement.FROST, SpellElement.LIGHTNING, SpellElement.ARCANE, SpellElement.WATER, SpellElement.EARTH};
		private final OrathionFight.Law law;
		private int blows;

		Decree(OrathionFight f, OrathionFight.Law law) {
			super(f);
			this.law = law;
		}

		@Override
		void tick() {
			if (age == 0) {
				f.beginLaw(law, law == OrathionFight.Law.SILENCE ? ELEMENTS[f.random.nextInt(ELEMENTS.length)] : SpellElement.NONE);
				double a = Math.PI * 2 * f.random.nextDouble();
				EntityOrathionLimb rune = f.limb(this, EntityOrathionLimb.Kind.RUNE, f.cx + Math.cos(a) * 30D, FLOOR + 1.5D, Math.sin(a) * 30D, 20, 0);
				if (rune != null) rune.signal(OrathionRules.LAW_BLOWS, 0);
			}
			if (law == OrathionFight.Law.WEIGHT && age % 4 == 0) for (EntityPlayerMP p : f.standing()) {
				if (p.capabilities.isCreativeMode || p.onGround || p.posY < FLOOR + 3D && p.posY > FLOOR) continue;
				p.capabilities.isFlying = false;
				p.sendPlayerAbilities();
				p.motionY = Math.min(p.motionY, -1.1D);
				p.velocityChanged = true;
				p.fallDistance = 0F;
			}
			if (age >= OrathionRules.LAW_TICKS) stop();
		}

		@Override
		boolean struck(EntityOrathionLimb limb, EntityPlayer by, SpellElement element) {
			if (++blows >= OrathionRules.LAW_BLOWS && !over) {
				if (limb != null) limb.signal(OrathionRules.LAW_BLOWS, blows);
				OrathionShow.at(f.world, 0, OrathionShow.BREAK, limb.posX, limb.posY + 2D, limb.posZ, 4D);
				stop();
				f.answered();
			} else if (!over && limb != null) {
				limb.signal(OrathionRules.LAW_BLOWS, blows);
			}
			return true;
		}

		@Override
		void stop() {
			over = true;
			f.dismiss(this);
			f.endLaw();
		}
	}
}
