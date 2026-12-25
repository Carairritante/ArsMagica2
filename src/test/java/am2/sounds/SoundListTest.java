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

	private static void collect(File folder, String path, Set<String> files){
		for (File file : folder.listFiles()){
			if (file.isDirectory()) collect(file, path + file.getName() + "/", files);
			else if (file.getName().endsWith(".ogg")) files.add(path + file.getName().replace(".ogg", ""));
		}
	}
}
