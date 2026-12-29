package am2.network;

public class AMPacketIDs{
	public static final byte SPELL_SHAPE_GROUP_CHANGE = 1;
	public static final byte SPELL_CAST = 2;
	public static final byte MAGIC_LEVEL_UP = 3;
	public static final byte CRAFTING_ALTAR_DATA = 4;
	public static final byte PARTICLE_SPAWN_SPECIAL = 5;
	public static final byte PLAYER_VELOCITY_ADD = 7;
	public static final byte PLAYER_REMOVE_ALL_BUFFS = 8;
	public static final byte FLASH_ARMOR_PIECE = 9;
	public static final byte ADD_BUFF_EFFECT = 12;
	public static final byte REMOVE_BUFF_EFFECT = 13;
	public static final byte SPELLBOOK_CHANGE_ACTIVE_SLOT = 14;
	public static final byte CHAIN_LIGHTNING_CAST = 15;
	public static final byte SYNC_EXTENDED_PROPS = 16;
	public static final byte SYNC_BETA_PARTICLES = 17;
	public static final byte SYNC_SPELL_KNOWLEDGE = 27;
	public static final byte POSSIBLE_CLIENT_EXPROP_DESYNC = 29;
	public static final byte REQUEST_BETA_PARTICLES = 31;
	public static final byte SPELL_CUSTOMIZE = 32;
	public static final byte SYNC_AIR_CHANGE = 33;
	public static final byte SYNC_AFFINITY_DATA = 34;
	public static final byte DECO_BLOCK_UPDATE = 35;
	public static final byte INSCRIPTION_TABLE_UPDATE = 36;
	public static final byte CASTER_BLOCK_UPDATE = 60;
	public static final byte ENERVATOR_BLOCK_UPDATE = 61;
	public static final byte CLOAKING = 62;
	public static final byte DEAFEN = 63;
	public static final byte SYNCMAPTOSERVER = 64;
	public static final byte SYNCCOMPENDIUM = 66;
	public static final byte REQUESTWORLDDATACHANGE = 68;
	public static final byte SYNCCOMPENDIUMREQUEST = 69;
	//No longer needed
	//public static final byte SHOW_UI_CUSTOMIZATION = 37;
	public static final byte ENTITY_ACTION_UPDATE = 38;
	public static final byte TK_DISTANCE_SYNC = 39;
	public static final byte SAVE_KEYSTONE_COMBO = 40;
	public static final byte SET_KEYSTONE_COMBO = 41;
	public static final byte PLAYER_LOGIN_DATA = 42;
	public static final byte NBT_DUMP = 43;
	public static final byte SPELL_APPLY_EFFECT = 44;
	public static final byte SET_MAG_WORK_REC = 45;
	public static final byte COMPENDIUM_UNLOCK = 46;
	public static final byte SYNC_WORLD_NAME = 47;
	public static final byte STAR_FALL = 48;
	public static final byte HIDDEN_COMPONENT_UNLOCK = 49;
	public static final byte HECATE_DEATH = 50;
	public static final byte RUNE_BAG_GUI_OPEN = 51;
	public static final byte M_BENCH_LOCK_RECIPE = 52;
	public static final byte REQUEST_PWR_PATHS = 53;
	public static final byte IMBUE_ARMOR = 54;
	public static final byte CAPABILITY_CHANGE = 55;
	public static final byte LECTERN_DATA = 56;
	public static final byte CALEFACTOR_DATA = 57;
	public static final byte OBELISK_DATA = 58;
	public static final byte AFFINITY_ACTIVATE = 59;
	public static final byte SYNCMAPTOCLIENTS = 65;
	public static final byte SYNCWORLDDATATOCLIENTS = 67;
	public static final byte SYNCCOMPENDIUMRESPONSE = 70;
	public static final byte RITUAL_ARCHITECT = 71;
	public static final byte EXPLOSION_IMPACT = 72;
	public static final byte MANA_SHIELD_HIT = 73;
	public static final byte LIGHTNING_IMPACT = 74;
	public static final byte ORBITAL_STORM_STRIKE = 75;
	public static final byte AOE_SHOCKWAVE = 76;
	public static final byte ARCANE_STRIKER_ACTION = 77;
	public static final byte DUMMY_DAMAGE_POPUP = 78;
	public static final byte ASTRAL_COMPASS_ACTION = 79;
	public static final byte ASTRAL_COMPASS_STATUS = 80;
	public static final byte ASTRAL_COMPASS_PROGRESS = 81;
	public static final byte TORNADO_DEBRIS = 82;
	public static final byte VOICE_SPELL_CAST = 83;
	public static final byte VOICE_VAULT_SYNC = 84;
	public static final byte VOICE_VAULT_ACTION = 85;
	public static final byte VOICE_CAST_FX = 86;
	public static final byte COMPENDIUM_BOOK_STATE = 87;
	public static final byte FLIGHT_STATE = 88;
	public static final byte WING_STATE = 89;
	/** Server to the traveller: arriving through the Recall portal. */
	public static final byte PORTAL_ARRIVAL = 90;
	/** Flight wings: a jump beat (client to server), and the beats of others to show (server to client). */
	public static final byte WING_BEAT = 91;
	/** Arcane Hand: what a caster holds (server to client), and throw or wheel (client to server). */
	public static final byte TK_HAND = 92;
	public static final byte TK_ACTION = 93;
	/** To a player held by the Arcane Hand: where the hand wants them and how the escape goes. */
	public static final byte TK_HELD = 94;
	/** Something the Arcane Hand threw or hit: what to show around it. */
	public static final byte TK_FX = 95;
	/** Arsenal of Kings, to the caster: the channel began, was refused, cancelled or completed. */
	public static final byte ARSENAL = 96;
	/** Arsenal of Kings, to everyone near: a show begins, completes or stops (they draw it themselves). */
	public static final byte ARSENAL_SHOW = 97;
	/** Arsenal of Kings, to the caster: rise to a height, come down, or end (its game moves its own player). */
	public static final byte ARSENAL_LIFT = 98;
	/** Etherium arriving at a crafting altar. */
	public static final byte ETHERIUM_FLOW = 99;
	/** Dismantle and World Slash: to the caster, open the screen to draw on; from the caster, what was drawn; to everyone near, the cut. */
	public static final byte SLASH_OPEN = 100, SLASH_DRAW = 101, SLASH_FX = 102, SLASH_HIT = 103;
	/** What a Guardian does, to show it to everyone near. */
	public static final byte GUARDIAN_FX = 104;
	/** Ender Boots, from who wears them: a Shadowstep, please. */
	public static final byte ENDER_STEP = 105;
	/** The key of the Archmage's armour: open the domain. */
	public static final byte ARCHMAGE_DOMAIN = 110;
	/** The progression: to the client, the player's own page; to the server, the step they want to follow. */
	public static final byte MAGE_PROGRESS = 111;
}
