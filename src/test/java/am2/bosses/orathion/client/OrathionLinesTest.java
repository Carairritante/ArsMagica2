package am2.bosses.orathion.client;

import org.junit.Test;
import static org.junit.Assert.*;

public class OrathionLinesTest {
	@Test public void languagePerClientWithEnglishFallback() {
		for (String code : new String[]{"pt_BR", "pt_PT", "PT-br", "pt"}) assertTrue("pt".equals(OrathionLines.language(code)));
		for (String code : new String[]{"en_US", "en_GB", "es_MX", "ptx", null}) assertTrue("en".equals(OrathionLines.language(code)));
	}

	@Test public void localCaptionsMatchTheirOriginalCue() {
		for (OrathionLines line : OrathionLines.values()) for (String code : new String[]{"pt_BR", "en_US"}) {
			String[] text = line.rows(code);
			assertTrue(line == OrathionLines.find(text[0], text.length == 1 ? "" : text[1], line == OrathionLines.OTHER));
		}
	}

	@Test public void protectCustomScenesAndTheUnknownSpeaker() {
		assertTrue(OrathionLines.find("Ainda não acabou.", "Outra legenda", false) == null);
		assertTrue(OrathionLines.find("Ele foi só o primeiro a ouvir.", "", false) == null);
		assertTrue(OrathionLines.OTHER.cue == null);
	}

	@Test public void onlyFiveGoldensAndFullStopHaveNames() {
		assertTrue(OrathionLines.spell(-1) == null && OrathionLines.spell(6) == null);
		String[] keys = {"storm", "cut", "arsenal", "grasp", "passage", "stop"};
		for (int i = 0; i < keys.length; i++) assertTrue(keys[i].equals(OrathionLines.spell(i)));
	}
}
