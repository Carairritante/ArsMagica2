package am2.bosses;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Who really fought one Guardian: those who wounded it, and those whose magic was on them. Kept only while it lives. */
public final class FightRoll{
	/** A blow counts for five minutes; whoever hit once and left does not win. */
	static final long FORGET_TICKS = 6000;
	/** Blows (or spells on a fighter) that make somebody part of the fight: never a single stray one. */
	static final int ENOUGH = 3;

	private static final class Part{
		int blows, help;
		long last;
	}

	private final Map<UUID, Part> parts = new HashMap<UUID, Part>();

	private Part part(UUID player, long tick){
		Part part = parts.get(player);
		if (part == null) parts.put(player, part = new Part());
		if (tick - part.last > FORGET_TICKS) part.blows = part.help = 0;
		part.last = tick;
		return part;
	}

	public void wounded(UUID player, long tick){
		part(player, tick).blows++;
	}

	/** @return whether the one who got the magic is in the fight, so the help counted. */
	public boolean helped(UUID helper, UUID fighter, long tick){
		Part other = parts.get(fighter);
		if (helper.equals(fighter) || other == null || other.blows == 0 || tick - other.last > FORGET_TICKS) return false;
		part(helper, tick).help++;
		return true;
	}

	/** A blow against a fighter is no help. */
	public void betrayed(UUID player){
		Part part = parts.get(player);
		if (part != null) part.help = 0;
	}

	public boolean isEmpty(){
		return parts.isEmpty();
	}

	public List<UUID> winners(long tick){
		List<UUID> winners = new ArrayList<UUID>();
		for (Map.Entry<UUID, Part> entry : parts.entrySet()){
			Part part = entry.getValue();
			if (tick - part.last <= FORGET_TICKS && part.blows + part.help >= ENOUGH) winners.add(entry.getKey());
		}
		return winners;
	}
}
