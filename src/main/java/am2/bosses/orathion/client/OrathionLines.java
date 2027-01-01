package am2.bosses.orathion.client;

/** Locale is selected at playback by each client. Custom dialogue is left untouched. */
public enum OrathionLines {
	RESIST("resist", "Ainda não acabou.", "", "It's not over yet.", ""),
	PLANET("planet", "Se eu não comer este mundo,", "ninguém vai viver nele.",
			"If I can't devour this world,", "no one will live on it."),
	VICTORY("victory", "Mais um para a coleção.", "", "One more for the collection.", ""),
	OTHER(null, "Ele foi só o primeiro a ouvir.", "", "He was only the first to hear.", ""),
	WROTE_BOOK(null, "Eu escrevi o seu livro.", "", "I wrote your book.", ""),
	LOOK_UP(null, "Olhe para cima.", "", "Look up.", ""),
	TAKE_ARMS(null, "Levem os meus braços!", "", "Take my arms!", ""),
	HOLD_IF_CAN(null, "Segure, se puder.", "", "Hold it, if you can.", ""),
	FIVE_MASTERS(null, "Cinco mestres.", "Cinco refeições.", "Five masters.", "Five feasts."),
	TEN_GUARDIANS(null, "Dez guardavam a porta.", "Agora guardam a mim.",
			"Ten guarded the door.", "Now they guard me."),
	STILL_HUNGRY(null, "Ainda tenho fome.", "", "I am still hungry.", "");

	private static final String[] NAMES = {"storm", "cut", "arsenal", "grasp", "passage", "stop"};
	private static final OrathionLines[] LINES = values();
	public final String cue;
	private final String[] pt, en;

	OrathionLines(String cue, String first, String second, String english, String sub) {
		this.cue = cue;
		pt = second.isEmpty() ? new String[]{first} : new String[]{first, second};
		en = sub.isEmpty() ? new String[]{english} : new String[]{english, sub};
	}

	public static String language(String code) {
		return code != null && code.length() >= 2 && code.regionMatches(true, 0, "pt", 0, 2)
				&& (code.length() == 2 || code.charAt(2) == '_' || code.charAt(2) == '-') ? "pt" : "en";
	}

	public static String spell(int index) {
		return index >= 0 && index < NAMES.length ? NAMES[index] : null;
	}

	public static OrathionLines find(String first, String second, boolean other) {
		for (OrathionLines line : LINES) {
			if ((line == OTHER) != other) continue;
			if (line == RESIST && "It's not over yet!".equals(first) && "".equals(second)) return line;
			if (matches(line.pt, first, second) || matches(line.en, first, second)) return line;
		}
		return null;
	}

	private static boolean matches(String[] rows, String first, String second) {
		return rows[0].equals(first) && (rows.length == 1 ? "" : rows[1]).equals(second);
	}

	public String[] rows(String code) { return ("pt".equals(language(code)) ? pt : en).clone(); }
}
