package am2.sounds;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.Test;
import static org.junit.Assert.*;

/** A sound without its file is silent in game, and a file that no sound names only weighs in the JAR. */
public class SoundListTest {
	private static final File ROOT = new File("src/main/resources/assets/arsmagica2");

	@Test public void everySoundHasItsFileAndEveryFileItsSound() throws Exception {
		Set<String> named = new TreeSet<String>(), files = new TreeSet<String>();
		try (InputStreamReader in = new InputStreamReader(new FileInputStream(new File(ROOT, "sounds.json")), "UTF-8")){
			for (Map.Entry<String, JsonElement> sound : new JsonParser().parse(in).getAsJsonObject().entrySet())
				for (JsonElement one : ((JsonObject)sound.getValue()).getAsJsonArray("sounds"))
					named.add(one.isJsonObject() ? one.getAsJsonObject().get("name").getAsString() : one.getAsString());
		}
		collect(new File(ROOT, "sounds"), "", files);
		assertEquals(files, named);
	}

	/** The game plays two channels from everywhere at once: what his body and his place do must have one, what the scenes and the loops play two. */
	@Test public void orathionIsHeardFromWhereHeIs() throws Exception {
		Set<String> placed = new TreeSet<String>(Arrays.asList("idle", "hurt", "helm", "arm", "cast", "point", "fist", "planet", "fall", "arena", "far",
				// what his hands do on the disc in the fight; its spells and Laws are heard from everywhere
				"fight/crush", "fight/echo_gone", "fight/fallen", "fight/fist_fall", "fight/fist_hit", "fight/gaze_end", "fight/passage_burst", "fight/passage_open",
				"fight/planet_fall", "fight/planet_land", "fight/risen", "fight/sweep"));
		File folder = new File(ROOT, "sounds/orathion");
		Set<String> clips = new TreeSet<String>();
		collect(folder, "", clips);
		for (String clip : clips){
			File file = new File(folder, clip + ".ogg");
			byte[] head = new byte[64];
			try (FileInputStream in = new FileInputStream(file)){ assertEquals(64, in.read(head)); }
			String name = clip.replaceAll("\\d$", "");
			// 28 bytes of the first ogg page, then 1, "vorbis", four bytes of version and the channels
			assertEquals(name, placed.contains(name) ? 1 : 2, head[39]);
		}
	}

	/** What the Archmage's armour plays by name is there, and it is heard from where he stands. */
	@Test public void theArchmageHasHisSounds() throws Exception {
		Set<String> played = new TreeSet<String>(), clips = new TreeSet<String>();
		for (String place : new String[]{"armor/archmage/ArchmagePower", "client/guardian/ArchmageAura"}){
			String code = new String(java.nio.file.Files.readAllBytes(new File("src/main/java/am2/" + place + ".java").toPath()), "UTF-8");
			java.util.regex.Matcher name = java.util.regex.Pattern.compile("archmage\\.(\\w+)\"").matcher(code);
			while (name.find()) if (!name.group(1).equals("stone")) played.add(name.group(1));
		}
		played.addAll(Arrays.asList("stone1", "stone2", "stone3", "fire", "earth", "tide", "end"));
		File folder = new File(ROOT, "sounds/archmage");
		collect(folder, "", clips);
		assertEquals(clips, played);
		for (String clip : clips){
			byte[] head = new byte[64];
			try (FileInputStream in = new FileInputStream(new File(folder, clip + ".ogg"))){ assertEquals(64, in.read(head)); }
			assertEquals(clip, 1, head[39]);
		}
	}

	private static void collect(File folder, String path, Set<String> files){
		for (File file : folder.listFiles()){
			if (file.isDirectory()) collect(file, path + file.getName() + "/", files);
			else if (file.getName().endsWith(".ogg")) files.add(path + file.getName().replace(".ogg", ""));
		}
	}
}
