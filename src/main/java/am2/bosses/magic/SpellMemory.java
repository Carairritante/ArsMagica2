package am2.bosses.magic;

/**
 * A Guardian learns the magic it is hit with: the same element again and again does less and less, until another one
 * hits it, or until nothing does for a while.
 */
public final class SpellMemory{
	/** Ticks without magic after which it forgets. */
	public static final int FORGETS = 200;
	private static final float[] FORCE = {1.0F, 1.0F, 0.7F, 0.35F};

	private SpellElement last = SpellElement.NONE;
	private int times, quiet;

	/** How much of a blow of this element gets through now. What is not magic is never learnt. */
	public float force(SpellElement element){
		return element == SpellElement.NONE || element != last ? 1.0F : FORCE[Math.min(times, FORCE.length - 1)];
	}

	/** It was hit. */
	public void take(SpellElement element){
		if (element == SpellElement.NONE) return;
		times = element == last ? times + 1 : 1;
		last = element;
		quiet = 0;
	}

	public void tick(){
		if (last != SpellElement.NONE && ++quiet >= FORGETS) clear();
	}

	public void clear(){
		last = SpellElement.NONE;
		times = quiet = 0;
	}

	public SpellElement element(){
		return last;
	}

	/** 0 when the next blow of the same element does all of its damage, up to 3 when it does the least. */
	public int level(){
		return last == SpellElement.NONE ? 0 : Math.min(3, Math.max(0, times - 1));
	}
}
