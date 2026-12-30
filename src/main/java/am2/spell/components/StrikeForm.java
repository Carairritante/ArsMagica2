package am2.spell.components;

import am2.api.spell.component.interfaces.ISpellShape;
import am2.spell.SpellUtils;
import am2.spell.shapes.AoE;
import am2.spell.shapes.Beam;
import am2.spell.shapes.Chain;
import am2.spell.shapes.Channel;
import am2.spell.shapes.Contingency_Death;
import am2.spell.shapes.Contingency_Fall;
import am2.spell.shapes.Contingency_Fire;
import am2.spell.shapes.Contingency_Health;
import am2.spell.shapes.Contingency_Hit;
import am2.spell.shapes.Projectile;
import am2.spell.shapes.Self;
import am2.spell.shapes.Touch;
import am2.spell.telekinesis.ArcaneHand;
import net.minecraft.item.ItemStack;

import java.util.Arrays;
import java.util.List;

/**
 * How lightning came to where it hit, so that it can look like it: the clients are told with the hit. Lightning Strike
 * always falls from the sky and the shape only says where; Lightning Damage is lightning in the form of the shape. It
 * changes nothing of what either does.
 */
public final class StrikeForm {
	/** SKY is for any shape not known here, such as those of addons. */
	public static final byte SKY = 0, PROJECTILE = 1, BEAM = 2, TOUCH = 3, SELF = 4, AOE = 5, ZONE = 6, WALL = 7, WAVE = 8, CHAIN = 9, RUNE = 10;
	/** Added to the form when it is Lightning Damage. */
	public static final byte ARC = 32;
	/** Most points of a strike that are told to the clients. */
	public static final int POINTS = 14;

	private StrikeForm(){}

	/** The shape of the stage being cast, or what holds the spell when that is a Zone, a Wall, a Wave or a Rune. */
	public static byte of(ItemStack stack){
		return of(ArcaneHand.effectKind(), stack == null ? null : SpellUtils.instance.getShapeForStage(stack, 0));
	}

	static byte of(int holder, ISpellShape shape){
		switch (holder){
		case ArcaneHand.ZONE:
			return ZONE;
		case ArcaneHand.WALL:
			return WALL;
		case ArcaneHand.WAVE:
			return WAVE;
		case ArcaneHand.RUNE:
			return RUNE;
		default:
		}
		if (shape instanceof Projectile) return PROJECTILE;
		if (shape instanceof Beam) return BEAM;
		if (shape instanceof Touch) return TOUCH;
		if (shape instanceof AoE) return AOE;
		if (shape instanceof Chain) return CHAIN;
		if (shape instanceof Self || shape instanceof Channel || shape instanceof Contingency_Hit || shape instanceof Contingency_Fall
				|| shape instanceof Contingency_Fire || shape instanceof Contingency_Health || shape instanceof Contingency_Death) return SELF;
		return SKY;
	}

	/** Whether any stage of the spell calls lightning from the sky: what holds such a spell is a storm. */
	public static boolean carriedBy(ItemStack stack){
		return carries(stack, LightningStrike.class);
	}

	/** Whether any stage of the spell is Lightning Damage: what carries such a spell is lightning itself. */
	public static boolean arcs(ItemStack stack){
		return carries(stack, LightningDamage.class);
	}

	private static boolean carries(ItemStack stack, Class component){
		if (stack == null || !stack.hasTagCompound()) return false;
		int stages = Math.min(64, SpellUtils.instance.numStages(stack));
		for (int i = 0; i < stages; i++){
			if (SpellUtils.instance.componentIsPresent(stack, component, i)) return true;
		}
		return false;
	}

	/** Which of its points a strike is told with: in their order for a Chain, else spread over the area. */
	public static int[] choose(byte form, List<double[]> points){
		if ((form & ~ARC) != CHAIN) return spread(points.toArray(new double[0][]), POINTS);
		int[] out = new int[Math.min(POINTS, points.size())];
		for (int i = 0; i < out.length; i++) out[i] = i;
		return out;
	}

	/**
	 * Which of the struck points get a bolt: those a creature stands on first, then the one in the middle, then the
	 * ones farthest from all chosen before. Each point is x, y, z and 1 when a creature is there.
	 */
	static int[] spread(double[][] points, int most){
		int n = points.length, want = Math.min(n, Math.max(0, most)), got = 0;
		int[] out = new int[want];
		double[] far = new double[n];
		double mx = 0, mz = 0;
		for (double[] p : points){
			mx += p[0] / n;
			mz += p[2] / n;
		}
		// the first is the nearest to the middle
		for (int i = 0; i < n; i++) far[i] = 1.0E9D - (points[i][0] - mx) * (points[i][0] - mx) - (points[i][2] - mz) * (points[i][2] - mz);
		while (got < want){
			int best = -1;
			for (int i = 0; i < n; i++){
				if (far[i] < 0.01D) continue;
				if (best < 0 || points[i][3] > points[best][3] || points[i][3] == points[best][3] && far[i] > far[best]) best = i;
			}
			if (best < 0) break;
			out[got++] = best;
			for (int i = 0; i < n; i++){
				double dx = points[i][0] - points[best][0], dz = points[i][2] - points[best][2];
				far[i] = Math.min(far[i], dx * dx + dz * dz);
			}
		}
		return got == want ? out : Arrays.copyOf(out, got);
	}
}
