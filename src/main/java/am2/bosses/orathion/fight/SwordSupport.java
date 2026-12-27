package am2.bosses.orathion.fight;

/** One shared allowance per summoned Guardian, independent of weapon stats and party size. */
final class SwordSupport {
	private final float allowance;
	private float spent;
	private int next;

	SwordSupport(float initial) { allowance = initial * .10F; }

	float take(float health, int now) {
		if (!(health > 1F) || now < next || spent >= allowance) return 0;
		float amount = Math.min(health - 1F, Math.min(allowance / 4F, allowance - spent));
		if (!(amount > 0)) return 0;
		spent += amount;
		next = now + 20;
		return amount;
	}
}
