package am2.cinematics.ritual;

import java.util.Locale;

/**
 * Como um amigo ajuda a parar o planeta, conforme a magia que ele tem. Não depende do Minecraft.
 * O nome da cena dele é "orathion_ajuda_" mais {@link #title}.
 */
public enum FriendRole {
    /** Qualquer magia sem papel próprio: ergue a mão e sustenta a tela com a própria força. */
    MANA("mana"),
    /** Esfriam as rachaduras: o planeta pesa menos e o escudo gasta menos mana. */
    WATER("agua"), ICE("gelo"),
    /** Escoram o planeta: se o escudo falha, ele desce mais devagar. */
    EARTH("terra"), NATURE("natureza"),
    /** Destroem os pedaços em brasa: a tela se recupera mais depressa. */
    AIR("ar"), LIGHTNING("raio"),
    /** Já completou o ritual: só observa, de mãos nas costas, até a tela não aguentar; então é quem parte o planeta. */
    VETERAN("veterano");

    /** Quanto cada tipo de ajuda muda a conta do escudo. */
    static final double COOLED = 0.75, PROPPED = 0.5, CLEARED = 2;

    /** Onde os amigos ficam na cena do planeta (direita, frente), a partir do meio do disco; o veterano é o primeiro. */
    public static final double[][] MARKS = {
        { 8, -23 }, { -8, -23 }, { 15, -14 }, { -15, -14 },
        { 9, -11 }, { -9, -11 }, { 11, -4 }, { -11, -4 },
        { 21, -6 }, { -21, -6 }, { 16, 1 }, { -16, 1 }, { 24, 3 }, { -24, 3 }
    };
    public static final int MAX_GUESTS = MARKS.length;
    /** Duração da cena de cada um, em que a câmera mostra a pose e a magia. */
    public static final int ACT_TICKS = 94;
    /** Quanto a câmera fica no veterano que só observa, antes de chegar a primeira ajuda. */
    public static final int WATCH_TICKS = 42;

    public final String title;

    FriendRole(String title) {
        this.title = title;
    }

    public boolean cools() {
        return this == WATER || this == ICE;
    }

    public boolean props() {
        return this == EARTH || this == NATURE;
    }

    public boolean clears() {
        return this == AIR || this == LIGHTNING;
    }

    /** O veterano não entra na disputa do escudo. */
    public boolean helps() {
        return this != VETERAN;
    }

    public static FriendRole at(int ordinal) {
        FriendRole[] all = values();
        return ordinal >= 0 && ordinal < all.length ? all[ordinal] : MANA;
    }

    /** @return o papel com este nome, ou nulo */
    static FriendRole named(String title) {
        for (FriendRole role : values()) if (role.title.equals(title.toLowerCase(Locale.ROOT))) return role;
        return null;
    }
}
