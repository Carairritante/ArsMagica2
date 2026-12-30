package am2.sounds;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.Test;
import static org.junit.Assert.*;

/** What the scenes of Orathion play is there, is mixed in the script, and falls on what is seen. */
public class SceneSoundsTest {
	private static final File ASSETS = new File("src/main/resources/assets");
	private static final String MOD = "arsmagica2:";

	private static JsonObject read(File file) throws Exception {
		try (InputStreamReader in = new InputStreamReader(new FileInputStream(file), "UTF-8")){
			return new JsonParser().parse(in).getAsJsonObject();
		}
	}

	private static JsonObject scene(String name) throws Exception {
		return read(new File(ASSETS, "amcinematics/scenes/orathion_" + name + ".json"));
	}

	private static boolean plays(JsonObject scene, int t, String name){
		for (JsonElement one : scene.getAsJsonArray("events")){
			JsonObject event = one.getAsJsonObject();
			if (event.get("t").getAsInt() == t && event.has("name") && event.get("name").getAsString().equals(MOD + name)) return true;
		}
		return false;
	}

	@Test public void everySoundOfAnOrathionSceneIsListed() throws Exception {
		Set<String> listed = new TreeSet<String>(), missing = new TreeSet<String>(), scored = new TreeSet<String>();
		for (Map.Entry<String, JsonElement> sound : read(new File(ASSETS, "arsmagica2/sounds.json")).entrySet()) listed.add(sound.getKey());
		for (File file : new File(ASSETS, "amcinematics/scenes").listFiles()){
			if (!file.getName().startsWith("orathion_")) continue;
			JsonObject scene = read(file);
			boolean music = scene.has("score");
			for (JsonElement one : scene.getAsJsonArray("events")){
				JsonObject event = one.getAsJsonObject();
				if (!"sound".equals(event.get("type").getAsString())) continue;
				String name = event.get("name").getAsString();
				if (name.startsWith(MOD) && !listed.contains(name.substring(MOD.length()))) missing.add(file.getName() + " " + name);
				// without a volume the game would play it at a quarter, or the shield would hush it with the contest
				if (music && name.startsWith(MOD) && !name.startsWith(MOD + "flight.")) assertTrue(file.getName() + " " + event, event.has("volume"));
			}
			if (music) for (JsonElement one : scene.getAsJsonArray("score")){
				String name = "orathion." + one.getAsJsonObject().get("name").getAsString();
				scored.add(name);
				if (!listed.contains(name)) missing.add(file.getName() + " " + name);
			}
		}
		assertEquals(new TreeSet<String>(), missing);
		for (String name : listed) if (name.startsWith("orathion.score.")) assertTrue(name, scored.contains(name));
	}

	@Test public void theCutsAreHeardWhenThePlanetSplits() throws Exception {
		JsonObject cut = scene("corte");
		assertTrue(plays(cut, 268, "slash.golden.world"));
		for (int t : new int[]{306, 322, 336, 348, 358}) assertTrue("cut at " + t, plays(cut, t, "orathion.scene.planet_cut"));
		// the line is drawn .72 s before what it cuts
		assertTrue(plays(cut, 252, "slash.golden.line"));
		assertTrue(plays(cut, 368, "orathion.scene.hush"));
		assertTrue(plays(cut, 416, "orathion.scene.burst"));
	}

	@Test public void theLongSoundsOfTheFallStartOnItsShots() throws Exception {
		JsonObject fall = scene("planeta");
		Set<Integer> cuts = new TreeSet<Integer>();
		for (JsonElement one : fall.getAsJsonArray("camera")){
			JsonObject key = one.getAsJsonObject();
			if (key.has("cut") && key.get("cut").getAsBoolean()) cuts.add(key.get("t").getAsInt());
		}
		String[] names = {"falling", "below", "brace", "worlds", "raise"};
		int[] at = {315, 357, 497, 561, 627};
		for (int i = 0; i < names.length; i++){
			assertTrue(names[i], plays(fall, at[i], "orathion.scene." + names[i]));
			assertTrue(names[i], cuts.contains(at[i]));
		}
		// raise holds its breath for 3.3 s and the planet hits
		assertTrue(plays(fall, 627 + 66, "orathion.planet_hit"));
	}
}
