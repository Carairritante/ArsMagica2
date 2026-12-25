package am2.spell;

import java.io.File;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.*;

public class SpellIconListTest {
    private static final String ASSETS = "src/main/resources/assets/arsmagica2/";
    /** Icons that existed when the list was made. Spells already made point at these places. */
    private static final int FROZEN = 803;

    private static List<String> lines() throws Exception {
        return Files.readAllLines(new File(ASSETS + "spell_icons.txt").toPath(), StandardCharsets.UTF_8);
    }

    @Test public void iconsKeepThePlaceThatSpellsRemember() throws Exception {
        StringBuilder names = new StringBuilder();
        for (String line : lines().subList(0, FROZEN)) names.append(names.length() == 0 ? "" : "\n").append(line.split("=")[0]);
        byte[] sha = MessageDigest.getInstance("SHA-256").digest(names.toString().getBytes(StandardCharsets.UTF_8));
        assertEquals("Put new icons at the end of spell_icons.txt",
            "f673b1ccdbc351526ab83e6b3c12eb2dd1c295a61864fb97424f21efd95637ca", String.format("%064x", new BigInteger(1, sha)));
    }

    @Test public void everyLineHasAPictureAndEveryPictureALine() throws Exception {
        Set<String> pictures = new HashSet<String>();
        for (String file : new File(ASSETS + "textures/items/spells/icons").list()) pictures.add(file.replace(".png", ""));
        Set<String> listed = new HashSet<String>();
        for (String line : lines()) {
            String picture = line.substring(line.indexOf('=') + 1);
            assertTrue(line, pictures.contains(picture));
            listed.add(picture);
        }
        assertEquals(pictures, listed);
        assertEquals(lines().size(), SpellTextureHelper.getResourceListing().size());
    }
}
