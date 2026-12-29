package am2.configuration;

import am2.LogHelper;
import am2.api.math.AMVector2;
import am2.particles.AMParticle;
import am2.particles.ParticleController;
import cpw.mods.fml.common.Loader;
import net.minecraft.client.Minecraft;
import net.minecraft.potion.Potion;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;

import java.io.File;

public class AMConfig extends Configuration{

	private final String KEY_PlayerSpellsDamageTerrain = "Player_Spells_Destroy_Terrain";
	private final String KEY_NPCSpellsDamageTerrain = "NPC_Spells_Destroy_Terrain";
	private final String KEY_TornadoBreaksBlocks = "Tornado_Breaks_Blocks";
	private final String KEY_TornadoDropsItems = "Tornado_Drops_Items";
	private final String KEY_TowergenGridSize = "Towergen_Grid_Size";
	private final String KEY_EnableWorldGen = "EnableWorldGen";
	private final String KEY_RetroactiveWorldGen = "RetroactiveWorldGen";

	private final String KEY_SecondarySkillTreeTierCap = "SecondarySkillTreeTierCap";
	private final String KEY_DigBreaksTEs = "DigBreaksTileEntities";
	private final String KEY_DisplayManaInInventory = "DisplayManaInInventory";
	private final String KEY_SpellBookUIPosition = "SpellBookUIPosition";
	private final String KEY_ManaCap = "Mana_Cap";
	private final String KEY_mageSpawnRate = "MageSpawnRate";
	private final String KEY_waterElementalSpawnRate = "WaterElementalSpawnRate";
	private final String KEY_hecateSpawnRate = "HecateSpawnRate";
	private final String KEY_dryadSpawnRate = "DryadSpawnRate";
	private final String KEY_manaElementalSpawnRate = "ManaElementalSpawnRate";
	private final String KEY_manaCreeperSpawnRate = "ManaCreeperSpawnRate";
	private final String KEY_darklingSpawnRate = "DarklingSpawnRate";
	private final String KEY_earthElementalSpawnRate = "EarthElementalSpawnRate";
	private final String KEY_fireElementalSpawnRate = "FireElementalSpawnRate";
	private final String KEY_flickerSpawnRate = "FlickerSpawnRate";

	private final String KEY_RandomSpellRecipes = "RandomSpellRecipes";
	private final String KEY_DamageMultiplier = "DamageMultiplier";

	private final String KEY_UseSpecialRenderers = "Use_Special_Renderers";
	private final String KEY_ClassicModels = "Classic_Models";
	private final String KEY_FlightFullBarSecondsMin = "Flight_Full_Bar_Seconds_Min";
	private final String KEY_FlightFullBarSecondsMax = "Flight_Full_Bar_Seconds_Max";
	private final String KEY_FlightReceivedSeconds = "Flight_Received_Seconds";
	// New key names on purpose: configs already written with the old 12 / 8.5 cap keep their file values otherwise.
	private final String KEY_FlightMaxHorizontalSpeed = "Flight_Top_Speed_Horizontal";
	private final String KEY_FlightMaxVerticalSpeed = "Flight_Top_Speed_Vertical";
	private final String KEY_FlightCruiseSpeed = "Flight_Cruise_Speed";
	private final String KEY_FlightWings = "Flight_Wings";
	private final String KEY_FlightPhysics = "Flight_Physics";
	private final String KEY_FlightPose = "Flight_Pose";
	private final String KEY_FlightCameraRoll = "Flight_Camera_Roll";
	private final String KEY_FlightWingBiomes = "Flight_Wing_Biomes";
	private final String KEY_SpellsIgnoreCustomNpcs = "Spells_Ignore_Custom_NPCs";
	private final String KEY_FlightCameraFov = "Flight_Camera_FOV";
	private final String KEY_FlightCameraDistance = "Flight_Camera_Distance";
	private final String KEY_PortalOthers = "Portal_Others";
	private final String KEY_TelekinesisHand = "Telekinesis_Hand";
	private final String KEY_TelekinesisMaxSize = "Telekinesis_Max_Size";
	private final String KEY_TelekinesisPlayers = "Telekinesis_Players";
	private final String KEY_TelekinesisCrushPlayers = "Telekinesis_Crush_Players";
	private final String KEY_ColossusGrabsBosses = "Colossus_Grabs_Bosses";
	private final String KEY_ColossusTerrain = "Colossus_Terrain";
	private final String KEY_TelekinesisBlocks = "Telekinesis_Blocks";
	private final String KEY_SlashBlocks = "Slash_Blocks";
	private final String KEY_WorldSlashManaCost = "World_Slash_Mana_Cost";
	private final String KEY_SlashImpactFrames = "Slash_Impact_Frames";
	private final String KEY_TelekinesisProjectiles = "Telekinesis_Projectiles";
	private final String KEY_TelekinesisSpells = "Telekinesis_Spells";
	private final String KEY_TelekinesisSpellsNotReturned = "Telekinesis_Spells_Not_Returned";
	private final String KEY_TelekinesisMaxBlockHardness = "Telekinesis_Max_Block_Hardness";
	private final String KEY_GuardianScreenEffects = "Guardian_Screen_Effects";
	private final String KEY_PassageEnabled = "Passage_Enabled";
	private final String KEY_PassageScreenEffects = "Passage_Screen_Effects";
	private final String KEY_PassageManaCost = "Passage_Mana_Cost";
	private final String KEY_PassageManaPerSecond = "Passage_Mana_Per_Second";
	private final String KEY_PassageBurnout = "Passage_Burnout";
	private final String KEY_ArsenalEnabled = "Arsenal_Enabled";
	private final String KEY_ArsenalManaCost = "Arsenal_Mana_Cost";
	private final String KEY_ArsenalBurnout = "Arsenal_Burnout";
	private final String KEY_ArsenalCooldown = "Arsenal_Recharge_Seconds";
	private final String KEY_ArsenalCooldownInfinity = "Arsenal_Recharge_With_Infinity_Seconds";
	private final String KEY_ArsenalMaxTypes = "Arsenal_Max_Types";
	private final String KEY_ArsenalExtraWeapons = "Arsenal_Extra_Weapons";
	private final String KEY_ArsenalBlockedWeapons = "Arsenal_Blocked_Weapons";
	private final String KEY_ArsenalDamageMultiplier = "Arsenal_Damage_Multiplier";
	private final String KEY_ArsenalMinDamage = "Arsenal_Min_Damage";
	private final String KEY_ArsenalMaxDamage = "Arsenal_Max_Damage";
	private final String KEY_ArsenalPiercing = "Arsenal_Piercing_Percent";
	private final String KEY_ArsenalMaxTargets = "Arsenal_Max_Targets";
	private final String KEY_ArsenalSpareTamed = "Arsenal_Spare_Tamed";
	private final String KEY_ArsenalPowers = "Arsenal_Powers";
	private final String KEY_ArsenalChains = "Arsenal_Chains";
	private final String KEY_ArsenalFocus = "Arsenal_Boss_Focus";
	private final String KEY_ArsenalInfinityRadius = "Arsenal_Infinity_Radius";
	private final String KEY_ArsenalGiantRadius = "Arsenal_Giant_Radius";
	private final String KEY_ArsenalGiantDamage = "Arsenal_Giant_Damage_Percent";
	private final String KEY_ArsenalSpareBosses = "Arsenal_Spare_Bosses";
	private final String KEY_ArsenalBurst = "Arsenal_Burst_Damage_Percent";
	private final String KEY_ArsenalCrater = "Arsenal_Crater_Radius";
	private final String KEY_ArsenalSky = "Arsenal_Sky";
	private final String KEY_ArsenalNumbers = "Arsenal_Numbers_Version";
	private final String KEY_ArsenalQuality = "Arsenal_Quality";
	private final String KEY_ArsenalCamera = "Arsenal_Camera";
	private final String KEY_SlashCamera = "Slash_Camera";
	private final String KEY_ArsenalLiftHeight = "Arsenal_Lift_Height";
	private final String KEY_ArsenalSounds = "Arsenal_Sounds";
	private final String KEY_ArsenalNetwork = "Arsenal_ME_Network";
	private final String KEY_PortalItems = "Portal_Items";
	private final String KEY_PortalProjectiles = "Portal_Projectiles";
	private final String KEY_PortalMobs = "Portal_Mobs";
	private final String KEY_SpawnHugeTrees = "SpawnHugeTrees";
	private final String KEY_LowResParticles = "Low_Res_Particles";
	private final String KEY_FrictionCoefficient = "FrictionCoefficient";

	private final String KEY_MageVillagerProfessionID = "mage_villager_profession_id";

	private final String KEY_DigDisabledBlocks = "dig_blacklist";
	private final String KEY_WorldgenBlacklist = "worldgen_blacklist";

	private final String KEY_WorldgenWhitelist = "worldgen_whitelist";
	private final String KEY_WorldgenWhitelistEnabled = "worldgen_whitelist_enabled";

	private final String KEY_GetRandomSpellNames = "suggest_spell_names";
	private final String KEY_DisarmAffectsPlayers = "disarm_affects_players";

	private final String KEY_MMFBiomeID = "MMFBiomeID";
	private final String KEY_MMFDimensionID = "MMFDimensionID";
	private final String KEY_OrathionDimensionID = "OrathionDimensionID";
	private final String KEY_WitchwoodForestBiomeID = "WitchwoodForestBiomeID";
	private final String KEY_WitchwoodForestRarity = "Witchwood_Forest_Biome_Rarity";

	private final String KEY_ForgeSmeltsVillagers = "ForgeSmeltsVillagers";
	private final String KEY_EverstoneRepairRate = "EverstoneRepairRate";

	private final String KEY_witchwoodLeavesFall = "WitchwoodLeafParticles";
	private final String KEY_alternativeStart = "AlternativeStart";

	private final String KEY_CandlesAreRovingLights = "CandlesAreRovingLights";
	private final String KEY_Appropriation_Block_Blacklist = "Appropriation_Block_Blacklist";
	private final String KEY_Appropriation_Mob_Blacklist = "Appropriation_Mob_Blacklist";

	private final String KEY_AllowVersionChecks = "Allow_Version_Checks";
	private final String KEY_AllowCompendiumUpdates = "Allow_Compendium_Updates";
	private final String KEY_MeteorMinSpawnLevel = "Meteor_Spawn_Min_Level";
	private final String KEY_HazardousGateways = "Hazardous_Gateways";
	private final String KEY_EnableSpatialVortex = "EnableSpatialVortex";
	private final String KEY_GlobalTime = "Global_Time_Manipulation";
	private final String KEY_CanDryadsDespawn = "Can_Dryads_Despawn";
	private final String KEY_DryadsOnlyAtHome = "Dryads_Only_In_Ars_Biomes", KEY_DryadsGrow = "Dryads_Grow_Plants", KEY_DryadsBlessing = "Dryads_Blessing_Radius";

	private final String KEY_ArmorXPInfusionFactor = "Armor_XP_Infusion_Factor";

	private final String KEY_SavePowerOnWorldSave = "PND_File_WSave";

	private final String KEY_EnableWitchwoodForest = "Enable_Witchwood_Forests";

	private final String KEY_allowCreativeTargets = "Allow_Creative_Targets";
	
	private final String KEY_WitchwoodFrequency = "WitchwoodFrequency";
	private final String KEY_EssenceLakeFrequency = "EssenceLakeFrequency";
	private final String KEY_WakebloomFrequency = "WakebloomFrequency";
	private final String KEY_FlowerGenAttempts = "FlowerGenAttempts";
	
	private final String KEY_VinteumMin = "VinteumMinHeight";
	private final String KEY_VinteumMax = "VinteumMaxHeight";
	private final String KEY_VinteumVein = "VinteumVeinSize";
	private final String KEY_VinteumFreq = "VinteumFrequency";
	
	private final String KEY_ChimeriteMin = "ChimeriteMinHeight";
	private final String KEY_ChimeriteMax = "ChimeriteMaxHeight";
	private final String KEY_ChimeriteVein = "ChimeriteVeinSize";
	private final String KEY_ChimeriteFreq = "ChimeriteFrequency";
	
	private final String KEY_TopazMin = "TopazMinHeight";
	private final String KEY_TopazMax = "TopazMaxHeight";
	private final String KEY_TopazVein = "TopazVeinSize";
	private final String KEY_TopazFreq = "TopazFrequency";
	
	private final String KEY_SunstoneMin = "SunstoneMinHeight";
	private final String KEY_SunstoneMax = "SunstoneMaxHeight";
	private final String KEY_SunstoneVein = "SunstoneVeinSize";
	private final String KEY_SunstoneFreq = "SunstoneFrequency";

	private final String KEY_MoonstoneFreq = "MoonstoneFrequency";

	private final String KEY_blacklistAffectOres = "blacklistAffectOres";
	private final String KEY_blacklistAffectFlora = "blacklistAffectFlora";
	private final String KEY_blacklistAffectTrees = "blacklistAffectTrees";

	private final String KEY_blacklistAffectPools = "blacklistAffectPools";

	/**
	 * Beta Particles
	 **/
	private final String KEY_AuraType = "AuraType";
	private final String KEY_AuraBehaviour = "AuraBehaviour";
	private final String KEY_AuraScale = "AuraScale";
	private final String KEY_AuraColor = "AuraColor";
	private final String KEY_AuraQuanity = "AuraQuantity";
	private final String KEY_AuraDelay = "AuraDelay";
	private final String KEY_AuraSpeed = "AuraSpeed";
	private final String KEY_AuraAlpha = "AuraAlpha";
	private final String KEY_AuraColorRandomize = "AuraColorRandomize";
	private final String KEY_AuraColorDefault = "AuraColorDefault";
	/** End Beta Particles **/

	/**
	 * GUI Config
	 **/
	private final String KEY_ManaHudPositionX = "ManaHudPositionX";
	private final String KEY_BurnoutHudPositionX = "BurnoutHudPositionX";
	private final String KEY_BuffsPositivePositionX = "BuffsPositivePositionX";
	private final String KEY_BuffsNegativePositionX = "BuffsNegativePositionX";
	private final String KEY_LevelPositionX = "LevelPositionX";
	private final String KEY_AffinityPositionX = "AffinityPositionX";
	private final String KEY_ArmorPositionHeadX = "ArmorPositionHeadX";
	private final String KEY_ArmorPositionChestX = "ArmorPositionChestX";
	private final String KEY_ArmorPositionLegsX = "ArmorPositionLegsX";
	private final String KEY_ArmorPositionBootsX = "ArmorPositionBootsX";

	private final String KEY_ManaHudPositionY = "ManaHudPositionY";
	private final String KEY_BurnoutHudPositionY = "BurnoutHudPositionY";
	private final String KEY_BuffsPositivePositionY = "BuffsPositivePositionY";
	private final String KEY_BuffsNegativePositionY = "BuffsNegativePositionY";
	private final String KEY_LevelPositionY = "LevelPositionY";
	private final String KEY_AffinityPositionY = "AffinityPositionY";
	private final String KEY_ArmorPositionHeadY = "ArmorPositionHeadY";
	private final String KEY_ArmorPositionChestY = "ArmorPositionChestY";
	private final String KEY_ArmorPositionLegsY = "ArmorPositionLegsY";
	private final String KEY_ArmorPositionBootsY = "ArmorPositionBootsY";
	private final String KEY_XPBarPositionX = "XPBarPositionX";
	private final String KEY_XPBarPositionY = "XPBarPositionY";
	private final String KEY_ContingencyPositionX = "ContingencyPositionX";
	private final String KEY_ContingencyPositionY = "ContingencyPositionY";
	private final String KEY_ManaNumericPositionX = "ManaNumericX";
	private final String KEY_ManaNumericPositionY = "ManaNumericY";
	private final String KEY_BurnoutNumericPositionX = "BurnoutNumericX";
	private final String KEY_BurnoutNumericPositionY = "BurnoutNumericY";
	private final String KEY_XPNumericPositionX = "XPNumericX";
	private final String KEY_XPNumericPositionY = "XPNumericY";
	private final String KEY_SpellBookPositionX = "SpellBookX";
	private final String KEY_SpellBookPositionY = "SpellBookY";
	private final String KEY_EnderAffinityAbilityCooldown = "EnderAffinityAbilityCD";

	private final String KEY_StagedCompendium = "Staged Compendium";

	private final String KEY_ShowHudMinimally = "ShowHudMinimally";
	private final String KEY_ShowArmorUI = "ShowArmorUI";
	private final String KEY_moonstoneMeteorsDestroyTerrain = "MoonstoneMeteorDestroyTerrain";
	private final String KEY_suggestSpellNames = "SuggestSpellNames";

	private final String KEY_ShowBuffs = "ShowBuffTimers";
	private final String KEY_ShowNumerics = "ShowNumericValues";
	private final String KEY_ShowXPAlways = "ShowXPAlways";
	private final String KEY_ShowHUDBars = "ShowHUDBars";
	private final String KEY_ColourblindMode = "ColourblindMode";

	private final String KEY_EtheriumSpawnMode = "EtheriumSpawnMode";
	private final String KEY_MobBlacklist = "EntityBlacklist";

	private final String KEY_DebugVortex = "DebugSpatialVortex";
	/**
	 * End GUI Config
	 **/

	private static final String CATEGORY_BETA = "beta";
	private static final String CATEGORY_MOBS = "mobs";
	private static final String CATEGORY_ENCHANTMENTS = "enchantments";
	private static final String CATEGORY_UI = "guis";
	private static final String CATEGORY_POTIONS = "potions";

	private int GFXLevel;
	private int EtherMode;
	private boolean PlayerSpellsDamageTerrain;
	private boolean NPCSpellsDamageTerrain;
	private boolean TornadoBreaksBlocks;
	private boolean TornadoDropsItems;
	private float DamageMultiplier;
	private boolean UseSpecialRenderers;
	private boolean ClassicModels;
	private double FlightFullBarSecondsMin;
	private double FlightFullBarSecondsMax;
	private int FlightReceivedSeconds;
	private double FlightMaxHorizontalSpeed;
	private double FlightMaxVerticalSpeed;
	private double FlightCruiseSpeed;
	private boolean FlightWings;
	private boolean FlightPhysics;
	private boolean FlightPose;
	private double FlightCameraRoll;
	private String[] FlightWingBiomes;
	private boolean SpellsIgnoreCustomNpcs;
	private String PortalOthers;
	private boolean PortalItems, PortalProjectiles, PortalMobs;
	private double FlightCameraFov;
	private double FlightCameraDistance;
	private boolean TelekinesisHand;
	private double TelekinesisMaxSize;
	private String TelekinesisPlayers;
	private boolean TelekinesisCrushPlayers;
	private boolean ColossusGrabsBosses, ColossusTerrain;
	private boolean TelekinesisBlocks;
	private boolean SlashBlocks;
	private boolean SlashImpactFrames, GuardianScreenEffects;
	private double WorldSlashManaCost;
	private boolean TelekinesisProjectiles;
	private boolean TelekinesisSpells;
	private String TelekinesisSpellsNotReturned;
	private double TelekinesisMaxBlockHardness;
	private boolean ArsenalEnabled, PassageEnabled, PassageScreenEffects;
	private double PassageManaCost, PassageManaPerSecond, PassageBurnout;
	private double ArsenalManaCost, ArsenalBurnout;
	private int ArsenalCooldown, ArsenalCooldownInfinity, ArsenalMaxTypes;
	private String ArsenalExtraWeapons, ArsenalBlockedWeapons;
	private int ArsenalQuality, ArsenalMaxTargets;
	private double ArsenalDamageMultiplier, ArsenalMinDamage, ArsenalMaxDamage, ArsenalPiercing;
	private boolean ArsenalSpareTamed, ArsenalPowers, ArsenalSpareBosses, ArsenalChains, ArsenalFocus;
	private double ArsenalInfinityRadius, ArsenalGiantRadius, ArsenalGiantDamage, ArsenalBurst, ArsenalCrater;
	private boolean ArsenalCamera, ArsenalSky;
	private boolean SlashCamera;
	private int ArsenalLiftHeight;
	private boolean ArsenalSounds, ArsenalNetwork;
	private boolean SpawnHugeTrees;
	private boolean useDimWhitelist;
	private boolean DisplayManaInInventory;
	private boolean IsImbueEnabled;
	private boolean enableGlobalTime;
	private boolean RetroWorldGen;
	private boolean moonstoneMeteorsDestroyTerrain;
	private boolean suggestSpellNames;
	private boolean forgeSmeltsVillagers;
	private boolean witchwoodLeafParticles;
	private boolean alternativeStart;
	private boolean debugVortex;
	private int everstoneRepairRate;

	private int witchwoodForestID;
	private int mmfBiomeID;

	private int mmfDimensionID;
	private int orathionDimensionID;

	private float FrictionCoefficient;

	private int secondarySkillTreeTierCap;
	private int mageVillagerProfessionID;
	private String[] digBlacklist;
	private int[] worldgenBlacklist;

	private boolean blacklistAffectOres;
	private boolean blacklistAffectFlora;
	private boolean blacklistAffectTrees;

	private boolean blacklistAffectPools;
	private int[] worldgenWhitelist;
	private int[] mobBlacklist;
	private boolean enableWitchwoodForest;
	private int witchwoodForestRarity;
	
	private boolean allowCreativeTargets;

	private String[] appropriationBlockBlacklist;
	private Class[] appropriationMobBlacklist;

	private int AuraType;
	private int AuraBehaviour;
	private float AuraScale;
	private float AuraAlpha;
	private int AuraColor;
	private int AuraDelay;
	private int AuraQuantity;
	private double AuraSpeed;
	private boolean AuraRandomColor;
	private boolean AuraDefaultColor;
	private double ArmorXPInfusionFactor;
	private double manaCap;
	private int enderAffinityAbilityCooldown;

	private AMVector2 manaHudPosition;
	private AMVector2 burnoutHudPosition;
	private AMVector2 positiveBuffsPosition;
	private AMVector2 negativeBuffsPosition;
	private AMVector2 levelPosition;
	private AMVector2 affinityPosition;
	private AMVector2 armorPositionHead;
	private AMVector2 armorPositionChest;
	private AMVector2 armorPositionLegs;
	private AMVector2 armorPositionBoots;
	private AMVector2 xpBarPosition;
	private AMVector2 contingencyPosition;
	private AMVector2 manaNumericPosition;
	private AMVector2 burnoutNumericPosition;
	private AMVector2 XPNumericPosition;
	private AMVector2 SpellBookPosition;
	private boolean showBuffs;
	private boolean showNumerics;
	private boolean showHudMinimally;
	private boolean showXPAlways;
	private boolean showArmorUI;
	private boolean stagedCompendium;
	private boolean showHudBars;
	private boolean colourblindMode;
	private boolean candlesAreRovingLights;
	private int meteorMinSpawnLevel;
	private boolean hazardousGateways;
	private boolean enableSpatialVortex;
	private boolean disarmAffectsPlayers;
	private boolean digBreaksTileEntities;
	private boolean savePowerOnWorldSave;

	private boolean allowCompendiumUpdates;
	private boolean allowVersionChecks;
	private boolean canDryadsDespawn, dryadsOnlyAtHome, dryadsGrow;
	private int dryadsBlessing;
	
	private int witchwoodFrequency;
	private int poolFrequency;
	private int wakebloomFrequency;
	private int flowerGenAttempts;
	
	private int vinteumMinHeight;
	private int vinteumMaxHeight;
	private int vinteumVeinSize;
	private int vinteumFrequency;
	
	private int chimeriteMinHeight;
	private int chimeriteMaxHeight;
	private int chimeriteVeinSize;
	private int chimeriteFrequency;
	
	private int topazMinHeight;
	private int topazMaxHeight;
	private int topazVeinSize;
	private int topazFrequency;
	
	private int sunstoneMinHeight;
	private int sunstoneMaxHeight;
	private int sunstoneVeinSize;
	private int sunstoneFrequency;
	private int moonstoneFrequency;


	public static final String DEFAULT_LANGUAGE = "en_US";

	public AMConfig(File file){
		super(file);
		load();
		addCustomCategoryComment(CATEGORY_BETA, "This applies to those who have beta auras unlocked only");
		addCustomCategoryComment(CATEGORY_ENCHANTMENTS, "Allows control over various enchantments in the mod.");
		addCustomCategoryComment(CATEGORY_MOBS, "Spawn control for different AM mobs.");
	}

	public void init(){

		am2.progression.ProgressConfig.load(this);

		PlayerSpellsDamageTerrain = get(CATEGORY_GENERAL, KEY_PlayerSpellsDamageTerrain, true, "Set to false to prevent terrain damage from player-casted spells.").getBoolean(true);
		NPCSpellsDamageTerrain = get(CATEGORY_GENERAL, KEY_NPCSpellsDamageTerrain, false, "Set to false to prevent terrain damage from NPC-casted spells.").getBoolean(false);
		TornadoBreaksBlocks = get(CATEGORY_GENERAL, KEY_TornadoBreaksBlocks, true, "Set to false to prevent the Tornado spell from breaking real world blocks (visual debris still orbits).").getBoolean(true);
		TornadoDropsItems = get(CATEGORY_GENERAL, KEY_TornadoDropsItems, true, "Set to true for blocks ripped by Tornado to drop as items instead of vanishing.").getBoolean(true);

		DamageMultiplier = (float)get(CATEGORY_GENERAL, KEY_DamageMultiplier, 1.0, "How much the damage in Ars Magica is scaled.").getDouble(1.0);

		UseSpecialRenderers = get(CATEGORY_GENERAL, KEY_UseSpecialRenderers, true, "Render spell effects on equipped scrolls rather than the scroll itself (only applies to the in-game one, the one on your hotbar remains unchanged)").getBoolean(true);
		ClassicModels = get(CATEGORY_GENERAL, KEY_ClassicModels, false, "Client only: draw the Oculus, the Inscription Table and the Arcane Guardian Spellbook with the original AM2 models instead of the remastered ones.").getBoolean(false);
		FlightFullBarSecondsMin = Math.max(30, get(CATEGORY_GENERAL, KEY_FlightFullBarSecondsMin, 300.0, "Flight spell: seconds a full mana bar lasts in the air at magic level 0 (the spell takes a share of the bar per second; regeneration waits while flying).").getDouble(300.0));
		FlightFullBarSecondsMax = Math.max(FlightFullBarSecondsMin, get(CATEGORY_GENERAL, KEY_FlightFullBarSecondsMax, 600.0, "Flight spell: seconds a full mana bar lasts in the air at magic level 99.").getDouble(600.0));
		FlightReceivedSeconds = Math.max(1, get(CATEGORY_GENERAL, KEY_FlightReceivedSeconds, 120, "Flight spell: longest time Flight given by another caster lasts, whatever buffs apply. It can be renewed once it ends.").getInt(120));
		FlightMaxHorizontalSpeed = Math.max(1.0, get(CATEGORY_GENERAL, KEY_FlightMaxHorizontalSpeed, 28.0, "Highest horizontal speed (blocks per second) while AM2 Flight is active (gliding and diving reach it), whatever gives the acceleration. Vanilla flight is about 10.9, a modern elytra about 30.").getDouble(28.0));
		FlightMaxVerticalSpeed = Math.max(1.0, get(CATEGORY_GENERAL, KEY_FlightMaxVerticalSpeed, 28.0, "Highest vertical speed (blocks per second) while AM2 Flight is active (diving reaches it).").getDouble(28.0));
		FlightCruiseSpeed = Math.max(1.0, Math.min(FlightMaxHorizontalSpeed, get(CATEGORY_GENERAL, KEY_FlightCruiseSpeed, 18.0, "Cruise speed of AM2 Flight (blocks per second) when flying freely.").getDouble(18.0)));
		FlightPhysics = get(CATEGORY_GENERAL, KEY_FlightPhysics, true, "Flight moves where you look with inertia (Free) and glides while sprinting forward (Glide). False: vanilla creative-style flight. The server's value is used.").getBoolean(true);
		FlightPose = get(CATEGORY_GENERAL, KEY_FlightPose, true, "Client only: players flying with AM2 wings lie along the flight like an elytra and bank into turns.").getBoolean(true);
		FlightCameraRoll = Math.max(0.0, Math.min(15.0, get(CATEGORY_GENERAL, KEY_FlightCameraRoll, 10.0, "Client only: degrees the camera tilts at most while banking into turns with AM2 wings. 0 turns it off.").getDouble(10.0)));
		FlightCameraFov = Math.max(0.0, Math.min(0.3, get(CATEGORY_GENERAL, KEY_FlightCameraFov, 0.10, "Client only: how much wider the view gets at top flight speed with AM2 wings (0.10 = 10%). 0 turns it off.").getDouble(0.10)));
		TelekinesisHand = get(CATEGORY_GENERAL, KEY_TelekinesisHand, true, "Channel + Arcane Hand grabs, holds and throws creatures and items. False: the Arcane Hand part does nothing.").getBoolean(true);
		TelekinesisMaxSize = Math.max(0.0, Math.min(200.0, get(CATEGORY_GENERAL, KEY_TelekinesisMaxSize, 8.0, "Biggest creature the Telekinesis hand grabs, as body volume in blocks (width x width x height): a cow is about 1.1, an iron golem 5.7, a ghast 64.").getDouble(8.0)));
		TelekinesisCrushPlayers = get(CATEGORY_GENERAL, KEY_TelekinesisCrushPlayers, false, "The Colossus Hand with Dismembering dismembers players too: they are killed, torn apart limb by limb, with a message in the chat. Needs PvP and the Telekinesis_Players rules.").getBoolean(false);
		ColossusGrabsBosses = get(CATEGORY_GENERAL, KEY_ColossusGrabsBosses, true, "The Colossus Hand (Golden) also grabs bosses, for a few seconds until they break free. Never the Ender Dragon nor Orathion.").getBoolean(true);
		ColossusTerrain = get(CATEGORY_GENERAL, KEY_ColossusTerrain, true, "Slamming something on the ground with the Colossus Hand (Golden) leaves the print of the hand: a limited number of blocks, only where the player may break them.").getBoolean(true);
		TelekinesisPlayers = get(CATEGORY_GENERAL, KEY_TelekinesisPlayers, "pvp", "Players the Telekinesis hand may grab. pvp: with PvP on and outside the caster's team. consent: only who is crouching. off: nobody.").getString();
		TelekinesisProjectiles = get(CATEGORY_GENERAL, KEY_TelekinesisProjectiles, true, "Whether the Telekinesis hand catches projectiles (arrows, fireballs, wither skulls, snowballs, eggs, splash potions, lit TNT) and throws them back.").getBoolean(true);
		TelekinesisSpells = get(CATEGORY_GENERAL, KEY_TelekinesisSpells, true, "Whether the Telekinesis hand also catches spells in flight (Projectile shape and Playground missiles) of other casters. Needs Telekinesis_Projectiles.").getBoolean(true);
		TelekinesisSpellsNotReturned = get(CATEGORY_GENERAL, KEY_TelekinesisSpellsNotReturned, "Recall,Blink,Transplace,Mark,DivineIntervention,EnderIntervention,Appropriation,Banish,RandomTeleport,CrossDimensionalIntervention,NetherIntervention,StealArmor,DropBaubles,CrashToDesktop,Debug", "Spell components (class names, comma separated): a caught spell with one of them can only be put out, not thrown back.").getString();
		SlashBlocks = get(CATEGORY_GENERAL, KEY_SlashBlocks, true, "Whether the Dismantle (Silver) and World Slash (Golden) spells cut blocks too, a limited number along the drawn line and only where the player may break blocks. Creatures are always cut.").getBoolean(true);
		WorldSlashManaCost = Math.max(0.0, Math.min(1000000.0, get(CATEGORY_GENERAL, KEY_WorldSlashManaCost, 32000.0, "World Slash (Golden spell): mana taken for the longest line that can be drawn. The shortest costs half of it. Nothing is taken if the drawing is cancelled.").getDouble(32000.0)));
		SlashImpactFrames = get(CATEGORY_GENERAL, KEY_SlashImpactFrames, true, "Client only: when a Dismantle or World Slash lands, show it over the whole screen like an anime: a very short inverted frame, the picture split along the cut, speed lines and a zoom. Turn it off if you are sensitive to flashing lights; the cut in the world stays.").getBoolean(true);
		TelekinesisBlocks = get(CATEGORY_GENERAL, KEY_TelekinesisBlocks, true, "Whether the Telekinesis hand lifts and throws plain blocks (full cubes without contents).").getBoolean(true);
		TelekinesisMaxBlockHardness = Math.max(0.0, Math.min(1000.0, get(CATEGORY_GENERAL, KEY_TelekinesisMaxBlockHardness, 10.0, "Hardest block the Telekinesis hand lifts: stone is 1.5, iron block 5, obsidian 50. Unbreakable blocks are never lifted.").getDouble(10.0)));
		GuardianScreenEffects = get(CATEGORY_GENERAL, KEY_GuardianScreenEffects, true, "Client: the blows of a Guardian (so far the Earth Guardian) show inverted frames, speed lines, zoom and a dark sky on the screen. False leaves only its name and the effects in the world: use it if flashing pictures bother you.").getBoolean(true);
		PassageEnabled = get(CATEGORY_GENERAL, KEY_PassageEnabled, true, "Arcane Passage (Silver spell): a switch that lets the caster walk and fly through blocks. False turns it off.").getBoolean(true);
		PassageScreenEffects = get(CATEGORY_GENERAL, KEY_PassageScreenEffects, true, "Client: the Arcane Passage flashes a ring of negative colours, stretches the picture and draws speed lines on the caster's screen. False leaves only a soft glow at the edges: use it if flashing pictures bother you.").getBoolean(true);
		PassageManaCost = Math.max(0.0, Math.min(1000000.0, get(CATEGORY_GENERAL, KEY_PassageManaCost, 1500.0, "Arcane Passage: mana of the component when it is turned on (turning it off is free).").getDouble(1500.0)));
		PassageManaPerSecond = Math.max(0.0, Math.min(100000.0, get(CATEGORY_GENERAL, KEY_PassageManaPerSecond, 30.0, "Arcane Passage: mana taken from the caster's own bar every second while it is on. It ends when the mana is gone. 0 is free.").getDouble(30.0)));
		PassageBurnout = Math.max(0.0, Math.min(100000.0, get(CATEGORY_GENERAL, KEY_PassageBurnout, 100.0, "Arcane Passage: burnout of the component when it is turned on.").getDouble(100.0)));
		// a file from before the numbers grew keeps what somebody changed; what was still the old default takes the new one
		if (hasKey(CATEGORY_GENERAL, KEY_ArsenalGiantRadius) && !hasKey(CATEGORY_GENERAL, KEY_ArsenalNumbers)){
			forgetOldDefault(KEY_ArsenalDamageMultiplier, 1.0);
			forgetOldDefault(KEY_ArsenalMinDamage, 500.0);
			forgetOldDefault(KEY_ArsenalInfinityRadius, 30.0);
			forgetOldDefault(KEY_ArsenalGiantRadius, 22.0);
			forgetOldDefault(KEY_ArsenalGiantDamage, 100.0);
		}
		get(CATEGORY_GENERAL, KEY_ArsenalNumbers, 2, "Arsenal of Kings: which defaults this file was written with. Leave it alone.").getInt(2);
		ArsenalEnabled = get(CATEGORY_GENERAL, KEY_ArsenalEnabled, true, "Arsenal of Kings (Golden spell): hold the spell for 8 seconds (3 for a quick, weaker rain) and gates in the sky throw copies of the swords kept in a linked chest. False turns it off.").getBoolean(true);
		ArsenalManaCost = Math.max(0.0, Math.min(1000000.0, get(CATEGORY_GENERAL, KEY_ArsenalManaCost, 20000.0, "Arsenal of Kings: mana of the component, before shape, modifiers, burnout and affinity change it as for any spell.").getDouble(20000.0)));
		ArsenalBurnout = Math.max(0.0, Math.min(100000.0, get(CATEGORY_GENERAL, KEY_ArsenalBurnout, 700.0, "Arsenal of Kings: burnout of the component.").getDouble(700.0)));
		// the keys of the old waits of 5 and 15 minutes, written into every config file that exists
		getCategory(CATEGORY_GENERAL).remove("Arsenal_Cooldown_Seconds");
		getCategory(CATEGORY_GENERAL).remove("Arsenal_Cooldown_With_Infinity_Seconds");
		ArsenalCooldown = Math.max(0, get(CATEGORY_GENERAL, KEY_ArsenalCooldown, 30, "Arsenal of Kings: seconds before the same player can channel it again (creative players never wait).").getInt(30));
		ArsenalCooldownInfinity = Math.max(0, get(CATEGORY_GENERAL, KEY_ArsenalCooldownInfinity, 30, "Arsenal of Kings: the same wait when the Avaritia Infinity Sword was among the swords.").getInt(30));
		ArsenalMaxTypes = Math.max(1, Math.min(64, get(CATEGORY_GENERAL, KEY_ArsenalMaxTypes, 64, "Arsenal of Kings: most kinds of sword thrown in one cast (the strongest are kept).").getInt(64)));
		ArsenalExtraWeapons = get(CATEGORY_GENERAL, KEY_ArsenalExtraWeapons, "", "Arsenal of Kings: items that count as swords although they are not (Tinkers weapons, for instance). Comma separated: mod:item, mod:item@meta or mod:*.").getString();
		ArsenalBlockedWeapons = get(CATEGORY_GENERAL, KEY_ArsenalBlockedWeapons, "", "Arsenal of Kings: swords it never copies. Comma separated: mod:item, mod:item@meta or mod:*.").getString();
		ArsenalQuality = Math.max(0, Math.min(2, get(CATEGORY_GENERAL, KEY_ArsenalQuality, 2, "Client only: how much the Arsenal of Kings draws. 2: 440 gates, 300 decoration gates and 3 volleys per gate (the approved preview); 1: 300, 120 and 2; 0: 160, none and 1. Lower it if the frame rate drops.").getInt(2)));
		ArsenalDamageMultiplier = Math.max(0.0, Math.min(1000.0, get(CATEGORY_GENERAL, KEY_ArsenalDamageMultiplier, 1.5, "Arsenal of Kings: multiplies what each target takes (the attack of every kind of sword together, once each).").getDouble(1.5)));
		ArsenalMinDamage = Math.max(0.0, Math.min(1.0E9, get(CATEGORY_GENERAL, KEY_ArsenalMinDamage, 1000.0, "Arsenal of Kings: the least each target takes in all, whatever the swords, in eight waves.").getDouble(1000.0)));
		ArsenalMaxDamage = Math.max(0.0, Math.min(1.0E9, get(CATEGORY_GENERAL, KEY_ArsenalMaxDamage, 0.0, "Arsenal of Kings: the most each target takes in all. 0: no maximum.").getDouble(0.0)));
		ArsenalPiercing = Math.max(0.0, Math.min(100.0, get(CATEGORY_GENERAL, KEY_ArsenalPiercing, 50.0, "Arsenal of Kings: percent of every wave that goes through armour, Protection and Resistance (the rest is reduced as usual).").getDouble(50.0)));
		ArsenalMaxTargets = Math.max(1, Math.min(1000, get(CATEGORY_GENERAL, KEY_ArsenalMaxTargets, 150, "Arsenal of Kings: most creatures one rain hits, the closest to where the caster aimed.").getInt(150)));
		ArsenalSpareTamed = get(CATEGORY_GENERAL, KEY_ArsenalSpareTamed, true, "Arsenal of Kings: spare tamed animals of anyone.").getBoolean(true);
		ArsenalPowers = get(CATEGORY_GENERAL, KEY_ArsenalPowers, true, "Arsenal of Kings: let each kind of sword do what its own hit does to the target (poison, slowness, lightning...), once per target. Swords that give trouble go in Arsenal_Blocked_Weapons.").getBoolean(true);
		ArsenalChains = get(CATEGORY_GENERAL, KEY_ArsenalChains, true, "Arsenal of Kings: golden chains hold whoever the rain falls on, players too, until the giant sword lands.").getBoolean(true);
		ArsenalFocus = get(CATEGORY_GENERAL, KEY_ArsenalFocus, true, "Arsenal of Kings: beginning the channel while looking at a boss (or, crouching, at any creature) turns the whole rain on it, in 6 blows of the whole arsenal each, spaced for bosses that ignore hits for a second.").getBoolean(true);
		ArsenalInfinityRadius = Math.max(1.0, Math.min(100.0, get(CATEGORY_GENERAL, KEY_ArsenalInfinityRadius, 60.0, "Arsenal of Kings: blocks around the aimed point that the giant Infinity Sword reaches (sideways).").getDouble(60.0)));
		ArsenalSpareBosses = get(CATEGORY_GENERAL, KEY_ArsenalSpareBosses, false, "Arsenal of Kings: the giant Infinity Sword leaves bosses alone (by default it kills them, as the sword does in melee).").getBoolean(false);
		ArsenalGiantRadius = Math.max(1.0, Math.min(100.0, get(CATEGORY_GENERAL, KEY_ArsenalGiantRadius, 44.0, "Arsenal of Kings: blocks around the aimed point that the golden giant sword (the one that falls when there is no Infinity Sword) reaches.").getDouble(44.0)));
		ArsenalGiantDamage = Math.max(0.0, Math.min(10000.0, get(CATEGORY_GENERAL, KEY_ArsenalGiantDamage, 150.0, "Arsenal of Kings: the last blow of the golden giant, as a percent of everything the rain deals to a target (half of it through armour). 0: the golden giant does no damage.").getDouble(150.0)));
		ArsenalBurst = Math.max(0.0, Math.min(10000.0, get(CATEGORY_GENERAL, KEY_ArsenalBurst, 50.0, "Arsenal of Kings: the swords left in the ground go off at the end, over the whole field: what that does, as a percent of everything the rain deals to a target. 0: they only look like it.").getDouble(50.0)));
		ArsenalCrater = Math.max(0.0, Math.min(24.0, get(CATEGORY_GENERAL, KEY_ArsenalCrater, 11.0, "Arsenal of Kings: radius in blocks of the crater the giant sword leaves (the Infinity Sword digs 1.4 times that). Protected land, containers and very hard blocks stay; nothing is dropped. 0: it breaks no block.").getDouble(11.0)));
		ArsenalSky = get(CATEGORY_GENERAL, KEY_ArsenalSky, true, "Client only: the sky and the land darken while an Arsenal of Kings is near, so its gates stand out. False keeps the daylight.").getBoolean(true);
		SlashCamera = get(CATEGORY_GENERAL, KEY_SlashCamera, true, "Client only: while you draw a World Slash the camera goes behind you, far and a little above, so that a line as long as a building fits, and returns after the cut lands. Off: you draw in first person.").getBoolean(true);
		ArsenalCamera = get(CATEGORY_GENERAL, KEY_ArsenalCamera, true, "Client only: while you channel the Arsenal of Kings the camera goes in front of you, looking back at the wall of gates, and returns when it fires.").getBoolean(true);
		ArsenalLiftHeight = Math.max(0, Math.min(60, get(CATEGORY_GENERAL, KEY_ArsenalLiftHeight, 22, "Arsenal of Kings: blocks the caster rises with the Arcane wing while channeling, if the sky above is free (hovers, then comes down slowly without fall damage). 0 turns the jump off.").getInt(22)));
		ArsenalSounds = get(CATEGORY_GENERAL, KEY_ArsenalSounds, true, "Client only: the sounds of the Arsenal of Kings (the charge, the gates, the volleys, the giant sword and the final blow). False keeps it silent; the game's own volume sliders set how loud they are.").getBoolean(true);
		ArsenalNetwork = get(CATEGORY_GENERAL, KEY_ArsenalNetwork, true, "Arsenal of Kings: lets the spell be linked to a block of an Applied Energistics 2 network instead of a chest (crouch and right-click it). The swords are read from what the whole network stores, only read, never taken. Needs the Extract permission of the network's security. False: chests only.").getBoolean(true);
		FlightCameraDistance = Math.max(0.0, Math.min(6.0, get(CATEGORY_GENERAL, KEY_FlightCameraDistance, 2.0, "Client only: blocks the third person camera falls back at top flight speed with AM2 wings; it closes in on a hard brake. 0 turns it off.").getDouble(2.0)));
		FlightWingBiomes = get(CATEGORY_GENERAL, KEY_FlightWingBiomes, "", "Flight wings: comma-separated biome=wing pairs that override the wing chosen by the biome (wings: arcana, fogo, gelo, natureza, ar, terra), e.g. \"Desert=ar,Swampland=gelo\". The server's value is used.").getString().split(",");
		SpellsIgnoreCustomNpcs = get(CATEGORY_GENERAL, KEY_SpellsIgnoreCustomNpcs, true, "Custom NPCs (CustomNPC+) are untouched by every Ars Magica spell, of any tier and from addons: damage, effects, pushes, lightning and explosions. The server's value is used.").getBoolean(true);
		PortalOthers = get(CATEGORY_GENERAL, KEY_PortalOthers, "sneak", "Recall portal (Recall and Rift in one spell): how players other than its owner go through. sneak = only while sneaking, free = just walking, team = only the owner's scoreboard team, none = nobody. The server's value is used.").getString();
		PortalItems = get(CATEGORY_GENERAL, KEY_PortalItems, true, "Recall portal: dropped items and experience orbs go through. The server's value is used.").getBoolean(true);
		PortalProjectiles = get(CATEGORY_GENERAL, KEY_PortalProjectiles, true, "Recall portal: arrows and other projectiles go through. The server's value is used.").getBoolean(true);
		PortalMobs = get(CATEGORY_GENERAL, KEY_PortalMobs, true, "Recall portal: mobs and animals go through (never bosses or Custom NPCs). The server's value is used.").getBoolean(true);
		FlightWings = get(CATEGORY_GENERAL, KEY_FlightWings, true, "Client only: draw wings on players with AM2 Flight. Flight works the same without them.").getBoolean(true);
		enableGlobalTime = get(CATEGORY_GENERAL, KEY_GlobalTime, true, "Enable time manipulation spells working globally. If false, only the local parts retain functionality (similar to time-in-a-bottle).").getBoolean(true);
		SpawnHugeTrees =  get(CATEGORY_GENERAL, KEY_SpawnHugeTrees, false, "Spawn big witchwood trees. If disabled, will only spawn normal witchwood trees. May cause minor lag on chunkloading.").getBoolean(false);

		boolean def = !Loader.isModLoaded("NotEnoughItems");
		DisplayManaInInventory = get(CATEGORY_GENERAL, KEY_DisplayManaInInventory, def, "This will toggle mana display on and off in your inventory.  Default 'O' key in game.").getBoolean(def);

		FrictionCoefficient = (float)get(CATEGORY_GENERAL, KEY_FrictionCoefficient, 0.8, "This is the multiplier used to determine velocity lost when a spell projectile bounces. 0.0 is a complete stop, 1.0 is no loss.").getDouble(0.8);

		Property retroWorldGenProp = get(CATEGORY_GENERAL, KEY_RetroactiveWorldGen, false, "Set this to true to enable retroactive worldgen for Ars Magica structures and ores.  *WARNING* This may break your save!  Do a backup first!  Note: This will automatically turn off after running the game once.");
		RetroWorldGen = retroWorldGenProp.getBoolean(false);

		if (RetroWorldGen){
			retroWorldGenProp.set(false);
		}

		secondarySkillTreeTierCap = get(CATEGORY_GENERAL, KEY_SecondarySkillTreeTierCap, 99, "Sets how far a player may progress into secondary skill trees.").getInt();
		mageVillagerProfessionID = get(CATEGORY_GENERAL, KEY_MageVillagerProfessionID, 29).getInt();

		manaHudPosition = new AMVector2(get(CATEGORY_UI, KEY_ManaHudPositionX, 0.7104166746139526).getDouble(0.7104166746139526), get(CATEGORY_UI, KEY_ManaHudPositionY, 0.9137254953384399).getDouble(0.9137254953384399));
		burnoutHudPosition = new AMVector2(get(CATEGORY_UI, KEY_BurnoutHudPositionX, 0.13333334028720856).getDouble(0.13333334028720856), get(CATEGORY_UI, KEY_BurnoutHudPositionY, 0.9176470637321472).getDouble(0.9176470637321472));
		positiveBuffsPosition = new AMVector2(get(CATEGORY_UI, KEY_BuffsPositivePositionX, 0.5145833492279053).getDouble(0.5145833492279053), get(CATEGORY_UI, KEY_BuffsPositivePositionY, 0.47843137383461).getDouble(0.47843137383461));
		negativeBuffsPosition = new AMVector2(get(CATEGORY_UI, KEY_BuffsNegativePositionX, 0.46666666865348816).getDouble(0.46666666865348816), get(CATEGORY_UI, KEY_BuffsNegativePositionY, 0.47843137383461).getDouble(0.47843137383461));
		levelPosition = new AMVector2(get(CATEGORY_UI, KEY_LevelPositionX, 0.49791666865348816).getDouble(0.49791666865348816), get(CATEGORY_UI, KEY_LevelPositionY, 0.8117647171020508).getDouble(0.8117647171020508));
		affinityPosition = new AMVector2(get(CATEGORY_UI, KEY_AffinityPositionX, 0.9770833253860474).getDouble(0.9770833253860474), get(CATEGORY_UI, KEY_AffinityPositionY, 0.9).getDouble(0.9));
		armorPositionChest = new AMVector2(get(CATEGORY_UI, KEY_ArmorPositionChestX, 0.004166666883975267).getDouble(0.004166666883975267), get(CATEGORY_UI, KEY_ArmorPositionChestY, 0.5568627715110779).getDouble(0.5568627715110779));
		armorPositionHead = new AMVector2(get(CATEGORY_UI, KEY_ArmorPositionHeadX, 0.004166666883975267).getDouble(0.004166666883975267), get(CATEGORY_UI, KEY_ArmorPositionHeadY, 0.5176470875740051).getDouble(0.5176470875740051));
		armorPositionLegs = new AMVector2(get(CATEGORY_UI, KEY_ArmorPositionLegsX, 0.004166666883975267).getDouble(0.004166666883975267), get(CATEGORY_UI, KEY_ArmorPositionLegsY, 0.5960784554481506).getDouble(0.5960784554481506));
		armorPositionBoots = new AMVector2(get(CATEGORY_UI, KEY_ArmorPositionBootsX, 0.004166666883975267).getDouble(0.004166666883975267), get(CATEGORY_UI, KEY_ArmorPositionBootsY, 0.6352941393852234).getDouble(0.6352941393852234));
		xpBarPosition = new AMVector2(get(CATEGORY_UI, KEY_XPBarPositionX, 0.31041666865348816).getDouble(0.31041666865348816), get(CATEGORY_UI, KEY_XPBarPositionY, 0.7843137383460999).getDouble(0.7843137383460999));
		contingencyPosition = new AMVector2(get(CATEGORY_UI, KEY_ContingencyPositionX, 0.0020833334419876337).getDouble(0.0020833334419876337), get(CATEGORY_UI, KEY_ContingencyPositionY, 0.9333333373069763).getDouble(0.9333333373069763));

		manaNumericPosition = new AMVector2(get(CATEGORY_UI, KEY_ManaNumericPositionX, 0.7437499761581421).getDouble(0.7437499761581421), get(CATEGORY_UI, KEY_ManaNumericPositionY, 0.8941176533699036).getDouble(0.8941176533699036));
		burnoutNumericPosition = new AMVector2(get(CATEGORY_UI, KEY_BurnoutNumericPositionX, 0.21041665971279144).getDouble(0.21041665971279144), get(CATEGORY_UI, KEY_BurnoutNumericPositionY, 0.9058823585510254).getDouble(0.9058823585510254));
		XPNumericPosition = new AMVector2(get(CATEGORY_UI, KEY_XPNumericPositionX, 0.47083333134651184).getDouble(0.47083333134651184), get(CATEGORY_UI, KEY_XPNumericPositionY, 0.7450980544090271).getDouble(0.7450980544090271));
		SpellBookPosition = new AMVector2(get(CATEGORY_UI, KEY_SpellBookPositionX, 0.0).getDouble(0.0), get(CATEGORY_UI, KEY_SpellBookPositionY, 0.0).getDouble(0.0));

		showHudMinimally = get(CATEGORY_UI, KEY_ShowHudMinimally, false, "Set this to true to only show the AM HUD when a spell is equipped").getBoolean(false);
		showArmorUI = get(CATEGORY_UI, KEY_ShowArmorUI, true).getBoolean(true);
		showBuffs = get(CATEGORY_UI, KEY_ShowBuffs, true).getBoolean(true);
		showNumerics = get(CATEGORY_UI, KEY_ShowNumerics, false).getBoolean(false);
		showXPAlways = get(CATEGORY_UI, KEY_ShowXPAlways, false).getBoolean(false);
		showHudBars = get(CATEGORY_UI, KEY_ShowHUDBars, true).getBoolean(true);

		EtherMode = get(CATEGORY_GENERAL, KEY_EtheriumSpawnMode, 3, "0 = spawn both large and small pools. 1 = spawn large pools only. 2 = spawn small pools only, 3 = no pools (use the new etherium gathering mechanic)").getInt();
		witchwoodForestID = get(CATEGORY_GENERAL, KEY_WitchwoodForestBiomeID, 100, "The biome ID for Witchwood Forests. Change this if you run into issues with other mods that add biomes.").getInt();
		mmfBiomeID = get(CATEGORY_GENERAL, KEY_MMFBiomeID, 110, "The biome ID for Moo Moo Farm. Change this if you run into issues with other mods that add biomes.").getInt();
		mmfDimensionID = get(CATEGORY_GENERAL, KEY_MMFDimensionID, -31, "The dimension ID for Moo Moo Farm. Change this if you run into issues with other mods that add dimensions.").getInt();
		orathionDimensionID = get(CATEGORY_GENERAL, KEY_OrathionDimensionID, -90, "The dimension ID for the place where Orathion is fought. Change this if another mod already uses it; keep it between -128 and 127, and the same on the server and on every client.").getInt();
		witchwoodLeafParticles = get(CATEGORY_GENERAL, KEY_witchwoodLeavesFall, true, "Disable this if you experience low FPS in witchwood forests").getBoolean(true);
		alternativeStart = get(CATEGORY_GENERAL, KEY_alternativeStart, false, "Arcane Compendium creation requires Witchwood Trees instead of Ethereum Lakes").getBoolean(false);
		debugVortex = get(CATEGORY_GENERAL, KEY_DebugVortex, false, "Enable if you're having issues with spatial vortices and want to report it. This enables a lot of verbose output about their inner workings at all stages to make it easier for me to debug.").getBoolean(false);
		enableWitchwoodForest = get(CATEGORY_GENERAL, KEY_EnableWitchwoodForest, true, "Disable this if you prefer the witchwood forest to not generate").getBoolean(true);
		witchwoodForestRarity = get(CATEGORY_GENERAL, KEY_WitchwoodForestRarity, 6, "Sets how rare witchwood forests are.  Lower is more rare.").getInt();

		allowCreativeTargets = get(CATEGORY_GENERAL, KEY_allowCreativeTargets, true, "Disable this to prevent spell effects on creative players").getBoolean(true);

		moonstoneMeteorsDestroyTerrain = get(CATEGORY_GENERAL, KEY_moonstoneMeteorsDestroyTerrain, true, "Should moonstone meteors destroy terrain when landing?  Keep in mind they will never land on anything other than grass.").getBoolean(true);

		suggestSpellNames = get(CATEGORY_GENERAL, KEY_suggestSpellNames, true, "Set this to true to allow AM2 to get random spell names from Seventh Sanctum, and suggest them when naming spells.  Naturally, an internet connection is required.  Keep in mind, while I try to keep things family friendly, it's possible that not all names generated are so.").getBoolean(true);

		forgeSmeltsVillagers = get(CATEGORY_GENERAL, KEY_ForgeSmeltsVillagers, true, "Set this to true to have the forge component smelt villagers into emeralds.  This counts as an attack and lowers your reputation.").getBoolean(true);

		everstoneRepairRate = get(CATEGORY_GENERAL, KEY_EverstoneRepairRate, 180, "The time taken, in ticks, for an everstone to repair after breaking.").getInt();

		stagedCompendium = get(CATEGORY_GENERAL, KEY_StagedCompendium, true, "Set this to false to have the compendium show everything, and not unlock as you go.").getBoolean(true);

		colourblindMode = get(CATEGORY_GENERAL, KEY_ColourblindMode, false, "Set this to true to have AM2 list out colours for skill points and essence types rather than showing them as a colour.").getBoolean(false);

		candlesAreRovingLights = get(CATEGORY_GENERAL, KEY_CandlesAreRovingLights, true, "Set this to false to disable candles being able to act as roving lights, which improves performance.").getBoolean(true);

		allowCompendiumUpdates = get(CATEGORY_GENERAL, KEY_AllowCompendiumUpdates, true, "If true, AM2 will automatically download compendium updates when available for your mod version.").getBoolean(true);
		allowVersionChecks = get(CATEGORY_GENERAL, KEY_AllowVersionChecks, true, "If true, AM2 will notify you via the compendium when new versions are available.  It will not spam chat on login.  You will not be notified of updates that are not for your current Minecraft version.").getBoolean(true);

		meteorMinSpawnLevel = get(CATEGORY_GENERAL, KEY_MeteorMinSpawnLevel, 10, "You must reach this magic level before Moonstone meteors will fall near you.").getInt();

		hazardousGateways = get(CATEGORY_GENERAL, KEY_HazardousGateways, true, "Set this to false in order to disable gateways sending you partial distances if you don't have enough power.").getBoolean(true);

		enableSpatialVortex = get(CATEGORY_GENERAL, KEY_EnableSpatialVortex, true, "Set this to false in order to Spatial Vortex.").getBoolean(true);
		ArmorXPInfusionFactor = get(CATEGORY_GENERAL, KEY_ArmorXPInfusionFactor, 1.0, "Alter this to change the rate at which armor XP infuses.").getDouble();
		disarmAffectsPlayers = get(CATEGORY_GENERAL, KEY_DisarmAffectsPlayers, true, "If false, disarm won't work on players.").getBoolean(true);
		manaCap = get(CATEGORY_GENERAL, KEY_ManaCap, 0, "Sets the maximum mana a player can have (0 for no cap)").getDouble(0);

		digBreaksTileEntities = get(CATEGORY_GENERAL, KEY_DigBreaksTEs, true, "Can the dig component break blocks that have a tile entity?").getBoolean(true);

		savePowerOnWorldSave = get(CATEGORY_GENERAL, KEY_SavePowerOnWorldSave, true, "Set this to false if you are experiencing tick lage due to AM2 saving power data alongside the world save.  This will instead cache the power data in memory to be saved later.  This comes with more risk in the event of a crash, and a larger memory footprint, but increased performance. Can be used alongside chunk unload save config. Power data is still always saved at world unload (server shutdown).").getBoolean(true);

		canDryadsDespawn = get(CATEGORY_MOBS, KEY_CanDryadsDespawn, true, "Set this to false if you don't want dryads to despawn. They never do in a Witchwood Forest or when they work for somebody.").getBoolean(true);
		dryadsOnlyAtHome = get(CATEGORY_MOBS, KEY_DryadsOnlyAtHome, true, "Dryads only spawn in the Witchwood Forest. Set to false to have them in other forests, plains and hills as before.").getBoolean(true);
		dryadsGrow = get(CATEGORY_MOBS, KEY_DryadsGrow, true, "Dryads make the plants around them grow faster.").getBoolean(true);
		dryadsBlessing = Math.max(1, Math.min(32, get(CATEGORY_MOBS, KEY_DryadsBlessing, 12, "How many blocks around her the blessing of a dryad reaches, from 1 to 32.").getInt(12)));
		
		witchwoodFrequency = get(CATEGORY_GENERAL, KEY_WitchwoodFrequency, 35, "The chance of a witchwood tree generating. Lower numbers give more trees.").getInt(35);
		poolFrequency = get(CATEGORY_GENERAL, KEY_EssenceLakeFrequency, 25, "The chance of an etherium pool generating. Lower numbers give more pools. Any number lower than, or equals to 0 will disable this particular pool type as a compatibility feature with the LE fork.").getInt(25);
		wakebloomFrequency = get(CATEGORY_GENERAL, KEY_WakebloomFrequency, 10, "The chance of a wakebloom generating. Lower numbers give more wakeblooms, and anything less than 7 will attempt to generate in every ocean chunk.").getInt(10);
		flowerGenAttempts = get(CATEGORY_GENERAL, KEY_FlowerGenAttempts, 8, "The number of flower generation attempts made per chunk. Higher numbers give more flowers, but can slow worldgen.").getInt(8);
		
		vinteumMinHeight = get(CATEGORY_GENERAL, KEY_VinteumMin, 10, "The minimum height for vinteum to generate.").getInt(10);
		vinteumMaxHeight = get(CATEGORY_GENERAL, KEY_VinteumMax, 45, "The maximum height for vinteum to generate.").getInt(45);
		vinteumVeinSize = get(CATEGORY_GENERAL, KEY_VinteumVein, 4, "The number of blocks in a vein of vinteum.").getInt(4);
		vinteumFrequency = get(CATEGORY_GENERAL, KEY_VinteumFreq, 6, "The number of vinteum veins generated per chunk.").getInt(6);
		
		chimeriteMinHeight = get(CATEGORY_GENERAL, KEY_ChimeriteMin, 10, "The minimum height for chimerite to generate.").getInt(10);
		chimeriteMaxHeight = get(CATEGORY_GENERAL, KEY_ChimeriteMax, 80, "The maximum height for chimerite to generate.").getInt(80);
		chimeriteVeinSize = get(CATEGORY_GENERAL, KEY_ChimeriteVein, 6, "The number of blocks in a vein of chimerite.").getInt(6);
		chimeriteFrequency = get(CATEGORY_GENERAL, KEY_ChimeriteFreq, 8, "The number of chimerite veins generated per chunk.").getInt(6);
		
		topazMinHeight = get(CATEGORY_GENERAL, KEY_TopazMin, 10, "The minimum height for topaz to generate.").getInt(10);
		topazMaxHeight = get(CATEGORY_GENERAL, KEY_TopazMax, 80, "The maximum height for topaz to generate.").getInt(80);
		topazVeinSize = get(CATEGORY_GENERAL, KEY_TopazVein, 6, "The number of blocks in a vein of topaz.").getInt(6);
		topazFrequency = get(CATEGORY_GENERAL, KEY_TopazFreq, 8, "The number of topaz veins generated per chunk.").getInt(8);
		
		sunstoneMinHeight = get(CATEGORY_GENERAL, KEY_SunstoneMin, 5, "The minimum height for sunstone to generate.").getInt(5);
		sunstoneMaxHeight = get(CATEGORY_GENERAL, KEY_SunstoneMax, 120, "The maximum height for sunstone to generate.").getInt(120);
		sunstoneVeinSize = get(CATEGORY_GENERAL, KEY_SunstoneVein, 3, "The number of blocks in a vein of sunstone.").getInt(3);
		sunstoneFrequency = get(CATEGORY_GENERAL, KEY_SunstoneFreq, 20, "The number of sunstone veins generated per chunk.").getInt(20);
		moonstoneFrequency = get(CATEGORY_GENERAL, KEY_MoonstoneFreq, 48000, "The frequency of moonstone meteors. Lower number = less delay between meteors.").getInt(48000);

		enderAffinityAbilityCooldown = get(CATEGORY_GENERAL, KEY_EnderAffinityAbilityCooldown, 100, "Set this to the number of ticks between ender affinity teleports.").getInt();

		String digBlacklistString = get(CATEGORY_GENERAL, KEY_DigDisabledBlocks, "", "Comma-separated list of block IDs that dig cannot break.  If a block is flagged as unbreackable in code, Dig will already be unable to break it.  There is no need to set it here (eg, bedrock, etc.).  Dig also makes use of Forge block harvest checks.  This is mainly for fine-tuning.").getString();
		digBlacklist = digBlacklistString.split(",");

		useDimWhitelist = get(CATEGORY_GENERAL, KEY_WorldgenWhitelistEnabled, false, "Use the dimension whitelist instead of the dimension blacklist").getBoolean(false);
		String worldgenWhiteList = get(CATEGORY_GENERAL, KEY_WorldgenWhitelist, "0", "Comma-separated list of dimension IDs that AM *should* do worldgen in.").getString();
		String[] asplit = worldgenWhiteList.split(",");
		worldgenWhitelist = new int[asplit.length];
		int count1 = 0;
		for (String s : asplit){
			if (s.equals("")) continue;
			try{
				worldgenWhitelist[count1] = Integer.parseInt(s.trim());
			}catch (Throwable t){
				LogHelper.info("Malformed item in worldgen whitelist (%s).  Skipping.", s);
				t.printStackTrace();
				worldgenWhitelist[count1] = -1;
			}finally{
				count1++;
			}
		}

		String worldgenBlackList = get(CATEGORY_GENERAL, KEY_WorldgenBlacklist, "-27,-28,-29", "Comma-separated list of dimension IDs that AM should *not* do worldgen in.").getString();
		String[] split = worldgenBlackList.split(",");
		worldgenBlacklist = new int[split.length];
		int count = 0;
		for (String s : split){
			if (s.equals("")) continue;
			try{
				worldgenBlacklist[count] = Integer.parseInt(s.trim());
			}catch (Throwable t){
				LogHelper.info("Malformed item in worldgen blacklist (%s).  Skipping.", s);
				t.printStackTrace();
				worldgenBlacklist[count] = -1;
			}finally{
				count++;
			}
		}

		String mobBlackList = get(CATEGORY_GENERAL, KEY_MobBlacklist, "-27,-28,-29", "Comma-separated list of dimension IDs that AM should *not* spawn mobs in.").getString();
		String[] split2 = worldgenBlackList.split(",");
		blacklistAffectOres = get(CATEGORY_GENERAL, KEY_blacklistAffectOres, true, "Should Dimension Worldgen Blacklists apply to ores?").getBoolean(true);
		blacklistAffectFlora = get(CATEGORY_GENERAL, KEY_blacklistAffectFlora, true, "Should Dimension Worldgen Blacklists apply to flora?").getBoolean(true);
		blacklistAffectTrees = get(CATEGORY_GENERAL, KEY_blacklistAffectTrees, true, "Should Dimension Worldgen Blacklists apply to trees?").getBoolean(true);
		blacklistAffectPools = get(CATEGORY_GENERAL, KEY_blacklistAffectPools, true, "Should Dimension Worldgen Blacklists apply to essence pools>").getBoolean(true);

		mobBlacklist = new int[split2.length];
		int count2 = 0;
		for (String s : split2){
			if (s.equals("")) continue;
			try{
				mobBlacklist[count2] = Integer.parseInt(s.trim());
			}catch (Throwable t){
				LogHelper.info("Malformed item in worldgen blacklist (%s).  Skipping.", s);
				t.printStackTrace();
				mobBlacklist[count2] = -1;
			}finally{
				count2++;
			}
		}

		String apBlockBL = get(CATEGORY_GENERAL, KEY_Appropriation_Block_Blacklist, "", "Comma-separated list of block IDs that appropriation cannot pick up.").getString();
		appropriationBlockBlacklist = apBlockBL.split(",");

		String apEntBL = get(CATEGORY_GENERAL, KEY_Appropriation_Mob_Blacklist, "", "Comma-separated list of *fully qualified* Entity class names that appropriation cannot pick up - example, am2.entities.EntityDryad.  They are case sensitive.").getString();
		split = apEntBL.split(",");
		appropriationMobBlacklist = new Class[split.length];
		count = 0;
		for (String s : split){
			if (s.equals("")) continue;
			try{
				appropriationMobBlacklist[count] = Class.forName(s);
			}catch (Throwable t){
				LogHelper.info("Malformed item in appropriation entity blacklist (%s).  Skipping.", s);
				t.printStackTrace();
				appropriationMobBlacklist[count] = null;
			}finally{
				count++;
			}
		}

		initDirectProperties();

		save();
	}

	public void clientInit(){
		AuraType = get(CATEGORY_BETA, KEY_AuraType, 15).getInt(15);
		AuraType %= AMParticle.particleTypes.length;
		AuraBehaviour = get(CATEGORY_BETA, KEY_AuraBehaviour, 0).getInt(0);
		AuraBehaviour %= ParticleController.AuraControllerOptions.length;
		AuraAlpha = (float)(get(CATEGORY_BETA, KEY_AuraAlpha, 1.0D)).getDouble(1.0D);
		AuraScale = (float)(get(CATEGORY_BETA, KEY_AuraScale, 1.0D).getDouble(1.0));
		AuraColor = get(CATEGORY_BETA, KEY_AuraColor, 0xFFFFFF).getInt(0xFFFFFF);
		AuraQuantity = get(CATEGORY_BETA, KEY_AuraQuanity, 1).getInt(1);
		AuraDelay = get(CATEGORY_BETA, KEY_AuraDelay, 5).getInt(5);
		AuraSpeed = get(CATEGORY_BETA, KEY_AuraSpeed, 0.02D).getDouble(0.02D);
		AuraRandomColor = get(CATEGORY_BETA, KEY_AuraColorRandomize, true).getBoolean(true);
		AuraDefaultColor = get(CATEGORY_BETA, KEY_AuraColorDefault, true).getBoolean(true);

		GFXLevel = 2 - Minecraft.getMinecraft().gameSettings.particleSetting;

		save();
	}

	//====================================================================================
	// Getters - Cached
	//====================================================================================

	public boolean FullGFX(){
		return GFXLevel == 2;
	}


	public int getMMFBiomeID(){ return mmfBiomeID; }

	public int getMMFDimensionID(){ return mmfDimensionID; }

	public int getOrathionDimensionID(){ return orathionDimensionID; }

	public boolean LowGFX(){
		return GFXLevel == 1;
	}

	public boolean NoGFX(){
		return GFXLevel == 0;
	}

	public int spawnEtherMode() { return EtherMode; };

	public boolean NPCSpellsDamageTerrain(){
		return NPCSpellsDamageTerrain;
	}

	public boolean PlayerSpellsDamageTerrain(){
		return PlayerSpellsDamageTerrain;
	}

	public boolean TornadoBreaksBlocks(){
		return TornadoBreaksBlocks;
	}

	public boolean TornadoDropsItems(){
		return TornadoDropsItems;
	}

	public int getGFXLevel(){
		return GFXLevel;
	}

	public float getDamageMultiplier(){
		return DamageMultiplier;
	}

	public boolean getIsImbueEnchantEnabled(){
		return IsImbueEnabled;
	}

	public int getImbueProcCost(int enchantID){
		return 0;
	}

	public boolean classicModels(){
		return ClassicModels;
	}

	public double getFlightFullBarSecondsMin(){
		return FlightFullBarSecondsMin;
	}

	public double getFlightFullBarSecondsMax(){
		return FlightFullBarSecondsMax;
	}

	public int getFlightReceivedSeconds(){
		return FlightReceivedSeconds;
	}

	public double getFlightMaxHorizontalSpeed(){
		return FlightMaxHorizontalSpeed;
	}

	public double getFlightMaxVerticalSpeed(){
		return FlightMaxVerticalSpeed;
	}

	public double getFlightCruiseSpeed(){
		return FlightCruiseSpeed;
	}

	public boolean flightWings(){
		return FlightWings;
	}

	public boolean flightPhysics(){
		return FlightPhysics;
	}

	public boolean flightPose(){
		return FlightPose;
	}

	public boolean spellsIgnoreCustomNpcs(){
		return SpellsIgnoreCustomNpcs;
	}

	public String getPortalOthers(){
		return PortalOthers;
	}

	public boolean portalCarriesItems(){
		return PortalItems;
	}

	public boolean portalCarriesProjectiles(){
		return PortalProjectiles;
	}

	public boolean portalCarriesMobs(){
		return PortalMobs;
	}

	public String[] flightWingBiomes(){
		return FlightWingBiomes;
	}

	public double flightCameraRoll(){
		return FlightCameraRoll;
	}

	private void forgetOldDefault(String key, double old){
		if (hasKey(CATEGORY_GENERAL, key) && Math.abs(get(CATEGORY_GENERAL, key, old).getDouble(old) - old) < 1.0E-6) getCategory(CATEGORY_GENERAL).remove(key);
	}

	public double arsenalBurstDamagePercent(){
		return ArsenalBurst;
	}

	public double arsenalCraterRadius(){
		return ArsenalCrater;
	}

	public boolean arsenalSky(){
		return ArsenalSky;
	}

	public double arsenalGiantRadius(){
		return ArsenalGiantRadius;
	}

	public double arsenalGiantDamagePercent(){
		return ArsenalGiantDamage;
	}

	public double arsenalInfinityRadius(){
		return ArsenalInfinityRadius;
	}

	public boolean arsenalSpareBosses(){
		return ArsenalSpareBosses;
	}

	public double arsenalDamageMultiplier(){
		return ArsenalDamageMultiplier;
	}

	public double arsenalMinDamage(){
		return ArsenalMinDamage;
	}

	/** 0: no maximum. */
	public double arsenalMaxDamage(){
		return ArsenalMaxDamage;
	}

	public double arsenalPiercingPercent(){
		return ArsenalPiercing;
	}

	public int arsenalMaxTargets(){
		return ArsenalMaxTargets;
	}

	public boolean arsenalSpareTamed(){
		return ArsenalSpareTamed;
	}

	public boolean arsenalPowers(){
		return ArsenalPowers;
	}

	public boolean arsenalFocus(){
		return ArsenalFocus;
	}

	public boolean arsenalChains(){
		return ArsenalChains;
	}

	public int arsenalQuality(){
		return ArsenalQuality;
	}

	public boolean slashCamera(){
		return SlashCamera;
	}

	public boolean arsenalCamera(){
		return ArsenalCamera;
	}

	public int arsenalLiftHeight(){
		return ArsenalLiftHeight;
	}

	public boolean arsenalSounds(){
		return ArsenalSounds;
	}

	public boolean arsenalNetwork(){
		return ArsenalNetwork;
	}

	public boolean arsenalEnabled(){
		return ArsenalEnabled;
	}

	public boolean passageEnabled(){
		return PassageEnabled;
	}

	/** Whoever turned off the flashes of the cut does not want these either. */
	public boolean passageScreenEffects(){
		return PassageScreenEffects && SlashImpactFrames;
	}

	public double passageManaCost(){
		return PassageManaCost;
	}

	public double passageManaPerSecond(){
		return PassageManaPerSecond;
	}

	public double passageBurnout(){
		return PassageBurnout;
	}

	public double arsenalManaCost(){
		return ArsenalManaCost;
	}

	public double arsenalBurnout(){
		return ArsenalBurnout;
	}

	public int arsenalCooldownSeconds(){
		return ArsenalCooldown;
	}

	public int arsenalCooldownInfinitySeconds(){
		return ArsenalCooldownInfinity;
	}

	public int arsenalMaxTypes(){
		return ArsenalMaxTypes;
	}

	public String arsenalExtraWeapons(){
		return ArsenalExtraWeapons;
	}

	public String arsenalBlockedWeapons(){
		return ArsenalBlockedWeapons;
	}

	public boolean telekinesisHand(){
		return TelekinesisHand;
	}

	public boolean telekinesisSpells(){
		return TelekinesisSpells;
	}

	public String telekinesisSpellsNotReturned(){
		return TelekinesisSpellsNotReturned;
	}

	public boolean telekinesisProjectiles(){
		return TelekinesisProjectiles;
	}

	/** Mana for the longest World Slash. */
	public double worldSlashManaCost(){
		return WorldSlashManaCost;
	}

	/** Client only: the full screen effects of a cut that lands. */
	public boolean slashImpactFrames(){
		return SlashImpactFrames;
	}

	/** Turning off the flashes of the cut turns these off too. */
	public boolean guardianScreenEffects(){
		return GuardianScreenEffects && SlashImpactFrames;
	}

	public boolean slashBlocks(){
		return SlashBlocks;
	}

	public boolean telekinesisBlocks(){
		return TelekinesisBlocks;
	}

	public double telekinesisMaxBlockHardness(){
		return TelekinesisMaxBlockHardness;
	}

	public boolean telekinesisCrushPlayers(){
		return TelekinesisCrushPlayers;
	}

	public boolean colossusGrabsBosses(){
		return ColossusGrabsBosses;
	}

	public boolean colossusTerrain(){
		return ColossusTerrain;
	}

	public String telekinesisPlayers(){
		return TelekinesisPlayers;
	}

	public double telekinesisMaxSize(){
		return TelekinesisMaxSize;
	}

	public double flightCameraDistance(){
		return FlightCameraDistance;
	}

	public double flightCameraFov(){
		return FlightCameraFov;
	}

	public boolean useSpecialRenderers(){
		return UseSpecialRenderers;
	}

	public boolean spawnHugeTrees(){
		return SpawnHugeTrees;
	}

	public boolean isGlobalTimeManipulationEnabled(){
		return enableGlobalTime;
	}

	public boolean displayManaInInventory(){
		return DisplayManaInInventory;
	}

	public double getFrictionCoefficient(){
		return FrictionCoefficient;
	}

	public boolean retroactiveWorldgen(){
		return RetroWorldGen;
	}

	public int getSkillTreeSecondaryTierCap(){
		return secondarySkillTreeTierCap;
	}

	public int getVillagerProfessionID(){
		return mageVillagerProfessionID;
	}

	public AMVector2 getManaHudPosition(){
		return manaHudPosition;
	}

	public AMVector2 getBurnoutHudPosition(){
		return burnoutHudPosition;
	}

	public AMVector2 getPositiveBuffsPosition(){
		return positiveBuffsPosition;
	}

	public AMVector2 getNegativeBuffsPosition(){
		return negativeBuffsPosition;
	}

	public AMVector2 getLevelPosition(){
		return levelPosition;
	}

	public AMVector2 getAffinityPosition(){
		return affinityPosition;
	}

	public AMVector2 getArmorPositionHead(){
		return armorPositionHead;
	}

	public AMVector2 getArmorPositionChest(){
		return armorPositionChest;
	}

	public AMVector2 getArmorPositionLegs(){
		return armorPositionLegs;
	}

	public AMVector2 getArmorPositionBoots(){
		return armorPositionBoots;
	}

	public AMVector2 getXPBarPosition(){
		return xpBarPosition;
	}

	public AMVector2 getContingencyPosition(){
		return contingencyPosition;
	}

	public AMVector2 getManaNumericPosition(){
		return manaNumericPosition;
	}

	public AMVector2 getBurnoutNumericPosition(){
		return burnoutNumericPosition;
	}

	public AMVector2 getXPNumericPosition(){
		return XPNumericPosition;
	}

	public AMVector2 getSpellBookPosition(){
		return SpellBookPosition;
	}

	public boolean getShowBuffs(){
		return showBuffs;
	}

	public boolean getShowNumerics(){
		return showNumerics;
	}

	public String[] getDigBlacklist(){
		return digBlacklist;
	}

	public int[] getWorldgenBlacklist(){
		return worldgenBlacklist;
	}

	public int[] getWorldgenWhitelist(){
		return worldgenWhitelist;
	}

	public int[] getMobBlacklist(){
		return mobBlacklist;
	}

	public boolean getWorldgenWhitelistEnabled(){
		return useDimWhitelist;
	}

	public boolean moonstoneMeteorsDestroyTerrain(){
		return moonstoneMeteorsDestroyTerrain;
	}

	public boolean suggestSpellNames(){
		return suggestSpellNames;
	}

	public int getWitchwoodForestID(){
		return witchwoodForestID;
	}

	public int getEverstoneRepairRate(){
		return everstoneRepairRate;
	}

	public boolean showHudMinimally(){
		return showHudMinimally;
	}

	public boolean stagedCompendium(){
		return stagedCompendium;
	}

	public boolean showXPAlways(){
		return showXPAlways;
	}

	public boolean showHudBars(){
		return showHudBars;
	}

	public boolean witchwoodLeafPFX(){
		return witchwoodLeafParticles;
	}
	public boolean isAlternativeStart(){
		return alternativeStart;
	}


	public boolean colourblindMode(){
		return colourblindMode;
	}

	public String[] getAppropriationBlockBlacklist(){
		return appropriationBlockBlacklist;
	}

	public Class[] getAppropriationMobBlacklist(){
		return appropriationMobBlacklist;
	}

	public boolean allowVersionChecks(){
		return allowVersionChecks;
	}

	public boolean allowCompendiumUpdates(){
		return allowCompendiumUpdates;
	}

	public boolean getHazardousGateways(){
		return hazardousGateways;
	}

	public boolean enableSpatialVortex(){
		return enableSpatialVortex;
	}

	public double getArmorXPInfusionFactor(){
		return ArmorXPInfusionFactor;
	}

	public boolean getDisarmAffectsPlayers(){
		return disarmAffectsPlayers;
	}

	public double getManaCap(){
		return manaCap;
	}

	public boolean getDigBreaksTileEntities(){
		return digBreaksTileEntities;
	}

	public boolean savePowerDataOnWorldSave(){
		return savePowerOnWorldSave;
	}


	public boolean dryadsOnlyAtHome(){
		return dryadsOnlyAtHome;
	}

	public boolean dryadsGrow(){
		return dryadsGrow;
	}

	public int dryadsBlessing(){
		return dryadsBlessing;
	}

	public boolean canDraydsDespawn(){
		return canDryadsDespawn;
	}

	public int getMeteorMinSpawnLevel(){
		return meteorMinSpawnLevel;
	}

	public boolean forgeSmeltsVillagers(){
		return forgeSmeltsVillagers;
	}

	public boolean showArmorUI(){
		return this.showArmorUI;
	}

	public boolean candlesAreRovingLights(){
		return candlesAreRovingLights;
	}

	public int getEnderAffinityAbilityCooldown(){
		return this.enderAffinityAbilityCooldown;
	}

	public boolean getEnableWitchwoodForest(){
		return this.enableWitchwoodForest;
	}

	public boolean getDebugVortex(){
		return this.debugVortex;
	}

	public int getWitchwoodForestRarity(){
		return this.witchwoodForestRarity;
	}

	public boolean getAllowCreativeTargets(){
		return this.allowCreativeTargets;
	}
	
	public int getWitchwoodFrequency(){
		return this.witchwoodFrequency;
	}
	
	public int getPoolFrequency(){
		return this.poolFrequency;
	}
	
	public int getWakebloomFrequency(){
		return this.wakebloomFrequency;
	}
	
	public int getFlowerGenAttempts(){
		return this.flowerGenAttempts;
	}
	
	public int getVinteumMinHeight(){
		return this.vinteumMinHeight;
	}
	
	public int getVinteumMaxHeight(){
		return this.vinteumMaxHeight;
	}
	
	public int getVinteumVeinSize(){
		return this.vinteumVeinSize;
	}
	
	public int getVinteumFrequency(){
		return this.vinteumFrequency;
	}
	
	public int getChimeriteMinHeight(){
		return this.chimeriteMinHeight;
	}
	
	public int getChimeriteMaxHeight(){
		return this.chimeriteMaxHeight;
	}
	
	public int getChimeriteVeinSize(){
		return this.chimeriteVeinSize;
	}
	
	public int getChimeriteFrequency(){
		return this.chimeriteFrequency;
	}
	
	public int getTopazMinHeight(){
		return this.vinteumMinHeight;
	}
	
	public int getTopazMaxHeight(){
		return this.vinteumMaxHeight;
	}
	
	public int getTopazVeinSize(){
		return this.vinteumVeinSize;
	}
	
	public int getTopazFrequency(){
		return this.vinteumFrequency;
	}
	
	public int getSunstoneMinHeight(){
		return this.sunstoneMinHeight;
	}
	
	public int getSunstoneMaxHeight(){
		return this.sunstoneMaxHeight;
	}
	
	public int getSunstoneVeinSize(){
		return this.sunstoneVeinSize;
	}
	
	public int getSunstoneFrequency(){
		return this.sunstoneFrequency;
	}

	public int getMoonstoneFrequency(){
		return this.moonstoneFrequency;
	}
	public boolean BlacklistAffectOres(){
		return this.blacklistAffectOres;
	}

	public boolean BlacklistAffectFlora(){
		return this.blacklistAffectFlora;
	}
	public boolean BlacklistAffectTrees(){
		return this.blacklistAffectTrees;
	}
	public boolean BlacklistAffectPools(){
		return this.blacklistAffectPools;
	}

	//====================================================================================
	// Getters - Aura
	//====================================================================================

	public int getAuraIndex(){
		return AuraType;
	}

	public int getAuraBehaviour(){
		return AuraBehaviour;
	}

	public boolean getAuraColorRandom(){
		return AuraRandomColor;
	}

	public boolean getAuraColorDefault(){
		return AuraDefaultColor;
	}

	public float getAuraScale(){
		return AuraScale;
	}

	public int getAuraColor(){
		return AuraColor;
	}

	public int getAuraDelay(){
		return AuraDelay;
	}

	public int getAuraQuantity(){
		return AuraQuantity;
	}

	public float getAuraSpeed(){
		return (float)AuraSpeed;
	}

	public float getAuraAlpha(){
		return AuraAlpha;
	}

	//====================================================================================
	// Getters - Direct
	//====================================================================================
	//ping the direct properties once so that they show up in config
	public void initDirectProperties(){
		get(CATEGORY_MOBS, KEY_hecateSpawnRate, 2);
		get(CATEGORY_MOBS, KEY_mageSpawnRate, 1);
		get(CATEGORY_MOBS, KEY_waterElementalSpawnRate, 3);
		get(CATEGORY_MOBS, KEY_manaElementalSpawnRate, 2);
		get(CATEGORY_MOBS, KEY_dryadSpawnRate, 5);
		get(CATEGORY_MOBS, KEY_manaCreeperSpawnRate, 3);
		get(CATEGORY_MOBS, KEY_darklingSpawnRate, 5);
		get(CATEGORY_MOBS, KEY_earthElementalSpawnRate, 2);
		get(CATEGORY_MOBS, KEY_fireElementalSpawnRate, 2);
		get(CATEGORY_MOBS, KEY_flickerSpawnRate, 2);
	}

	public int getConfigurableEnchantmentID(String enchantmentName, int default_value){
		int val = get(CATEGORY_ENCHANTMENTS, enchantmentName, default_value).getInt(default_value);
		save();
		return val;
	}

	public void updateConfigurableEnchantmentID(String enchantmentName, int new_value){
		get(CATEGORY_ENCHANTMENTS, enchantmentName, new_value).set(new_value);
		save();
	}

	public int GetHecateSpawnRate(){
		Property prop = get(CATEGORY_MOBS, KEY_hecateSpawnRate, 2);
		return Math.max(prop.getInt(2), 0);
	}

	public int GetMageSpawnRate(){
		Property prop = get(CATEGORY_MOBS, KEY_mageSpawnRate, 1);
		return Math.max(prop.getInt(1), 0);
	}

	public int GetWaterElementalSpawnRate(){
		Property prop = get(CATEGORY_MOBS, KEY_waterElementalSpawnRate, 3);
		return Math.max(prop.getInt(3), 0);
	}

	public int GetManaElementalSpawnRate(){
		Property prop = get(CATEGORY_MOBS, KEY_manaElementalSpawnRate, 2);
		return Math.max(prop.getInt(2), 0);
	}

	public int GetDryadSpawnRate(){
		Property prop = get(CATEGORY_MOBS, KEY_dryadSpawnRate, 5);
		return Math.max(prop.getInt(5), 0);
	}

	public int GetManaCreeperSpawnRate(){
		Property prop = get(CATEGORY_MOBS, KEY_manaCreeperSpawnRate, 3);
		return Math.max(prop.getInt(3), 0);
	}

	public int GetDarklingSpawnRate(){
		Property prop = get(CATEGORY_MOBS, KEY_darklingSpawnRate, 5);
		return Math.max(prop.getInt(5), 0);
	}

	public int GetEarthElementalSpawnRate(){
		Property prop = get(CATEGORY_MOBS, KEY_earthElementalSpawnRate, 2);
		return Math.max(prop.getInt(2), 0);
	}

	public int GetFireElementalSpawnRate(){
		Property prop = get(CATEGORY_MOBS, KEY_fireElementalSpawnRate, 2);
		return Math.max(prop.getInt(2), 0);
	}

	public int GetFlickerSpawnRate(){
		Property prop = get(CATEGORY_MOBS, KEY_flickerSpawnRate, 4);
		return Math.max(prop.getInt(4), 0);
	}

	// Gets the first available potion ID
	// returns -1 if there are no available IDs
	private static int getNextFreePotionID(){
		int freeID = -1;
		for(int i = 1; i < Potion.potionTypes.length; i++){
			if(Potion.potionTypes[i] == null){
			  freeID = i;
			  break;
			}
		}
		return freeID;
	}

	public int getConfigurablePotionID(String id, int default_value){
		// because we auto-configure, default_value is ignored
		int val = getNextFreePotionID();
		
		if(val == -1 && !hasKey(CATEGORY_POTIONS, id)){
			LogHelper.error("Cannot find a free potion ID for the %s effect. This will cause severe problems!", id);
			LogHelper.error("Effect %s has been assigned to a default of potion ID 1 (movement speed). Erroneous behaviour *will* result.", id);
			val = 1;
		}
		Property prop = get(CATEGORY_POTIONS, id, val);
		val = prop.getInt(val);
		save();
		return val;
	}

	//====================================================================================
	// Setters
	//====================================================================================

	public void setAuraIndex(int index){
		if (index < 0) index = 0;
		if (index >= AMParticle.particleTypes.length) index = AMParticle.particleTypes.length - 1;

		Property prop = get(CATEGORY_BETA, KEY_AuraType, 15);
		prop.set(index);

		this.AuraType = index;
	}

	public void setAuraBehaviour(int index){
		if (index < 0) index = 0;
		if (index >= ParticleController.AuraControllerOptions.length)
			index = ParticleController.AuraControllerOptions.length - 1;

		Property prop = get(CATEGORY_BETA, KEY_AuraBehaviour, 0);
		prop.set(index);

		this.AuraBehaviour = index;
	}

	public void setAuraColorRandom(boolean value){
		Property prop = get(CATEGORY_BETA, KEY_AuraColorRandomize, false);
		prop.set(value);

		this.AuraRandomColor = value;
	}

	public void setAuraColorDefault(boolean value){
		Property prop = get(CATEGORY_BETA, KEY_AuraColorDefault, true);
		prop.set(value);

		this.AuraDefaultColor = value;
	}

	public void setAuraScale(float scale){
		if (scale < 1) scale = 1;
		if (scale > 200) scale = 200;
		Property prop = get(CATEGORY_BETA, KEY_AuraScale, 50D);
		prop.set(scale);

		this.AuraScale = scale;
	}

	public void setAuraColor(int color){
		Property prop = get(CATEGORY_BETA, KEY_AuraColor, 0xFFFFFF);
		prop.set(color);

		this.AuraColor = color;
	}

	public void setAuraAlpha(float alpha){
		if (alpha < 0) alpha = 0;
		if (alpha > 100) alpha = 100;
		Property prop = get(CATEGORY_BETA, KEY_AuraAlpha, 255D);
		prop.set(alpha);

		this.AuraAlpha = alpha;
	}

	public void setAuraQuantity(int quantity){
		if (quantity < 1) quantity = 1;
		else if (quantity > 5) quantity = 5;
		Property prop = get(CATEGORY_BETA, KEY_AuraAlpha, 2);
		prop.set(quantity);

		this.AuraQuantity = quantity;
	}

	public void setAuraDelay(int delay){
		if (delay < 1) delay = 1;
		else if (delay > 200) delay = 200;

		Property prop = get(CATEGORY_BETA, KEY_AuraDelay, 5);
		prop.set(delay);

		this.AuraDelay = delay;
	}

	public void setAuraSpeed(float speed){
		if (speed < 0.01f) speed = 0.01f;
		else if (speed > 10f) speed = 10f;

		Property prop = get(CATEGORY_BETA, KEY_AuraSpeed, 0.02f);
		prop.set(speed);

		this.AuraSpeed = speed;
	}

	public void setDisplayManaInInventory(boolean value){
		boolean def = !Loader.isModLoaded("NotEnoughItems");
		Property prop = get(CATEGORY_GENERAL, KEY_DisplayManaInInventory, def, "This will toggle mana display on and off in your inventory.  Default 'O' key in game.");
		prop.set(value);

		this.DisplayManaInInventory = value;
	}

	public void disableRetroactiveWorldgen(){
		Property prop = get(CATEGORY_GENERAL, KEY_RetroactiveWorldGen, false, "Set this to true to enable retroactive worldgen for Ars Magica structures and ores.  *WARNING* This may break your save!  Do a backup first!");
		prop.set(false);

		this.RetroWorldGen = false;
	}

	public void setGuiPositions(AMVector2 manaHud, AMVector2 burnoutHud, AMVector2 levelHud, AMVector2 affinityHud, AMVector2 posBuffsHud, AMVector2 negBuffsHud, AMVector2 armorHead, AMVector2 armorChest, AMVector2 armorLegs, AMVector2 armorBoots, AMVector2 xpBar, AMVector2 contingency, AMVector2 manaNumeric, AMVector2 burnoutNumeric, AMVector2 XPNumeric, AMVector2 spellBookPos, boolean showBuffs, boolean showNumerics, boolean minimalHud, boolean showArmorUI, boolean showXPAlways, boolean showHudBars){
		manaHudPosition = manaHud;
		burnoutHudPosition = burnoutHud;
		levelPosition = levelHud;
		affinityPosition = affinityHud;
		positiveBuffsPosition = posBuffsHud;
		negativeBuffsPosition = negBuffsHud;
		armorPositionHead = armorHead;
		armorPositionChest = armorChest;
		armorPositionLegs = armorLegs;
		armorPositionBoots = armorBoots;
		xpBarPosition = xpBar;
		contingencyPosition = contingency;
		manaNumericPosition = manaNumeric;
		burnoutNumericPosition = burnoutNumeric;
		XPNumericPosition = XPNumeric;
		SpellBookPosition = spellBookPos;
		this.showBuffs = showBuffs;
		this.showNumerics = showNumerics;
		this.showHudMinimally = minimalHud;
		this.showArmorUI = showArmorUI;
		this.showXPAlways = showXPAlways;
		this.showHudBars = showHudBars;
	}

	public void saveGuiPositions(){
		updateAMVector2(KEY_ManaHudPositionX, KEY_ManaHudPositionY, manaHudPosition);
		updateAMVector2(KEY_BurnoutHudPositionX, KEY_BurnoutHudPositionY, burnoutHudPosition);
		updateAMVector2(KEY_LevelPositionX, KEY_LevelPositionY, levelPosition);
		updateAMVector2(KEY_AffinityPositionX, KEY_AffinityPositionY, affinityPosition);
		updateAMVector2(KEY_BuffsPositivePositionX, KEY_BuffsPositivePositionY, positiveBuffsPosition);
		updateAMVector2(KEY_BuffsNegativePositionX, KEY_BuffsNegativePositionY, negativeBuffsPosition);
		updateAMVector2(KEY_ArmorPositionHeadX, KEY_ArmorPositionHeadY, armorPositionHead);
		updateAMVector2(KEY_ArmorPositionChestX, KEY_ArmorPositionChestY, armorPositionChest);
		updateAMVector2(KEY_ArmorPositionLegsX, KEY_ArmorPositionLegsY, armorPositionLegs);
		updateAMVector2(KEY_ArmorPositionBootsX, KEY_ArmorPositionBootsY, armorPositionBoots);
		updateAMVector2(KEY_XPBarPositionX, KEY_XPBarPositionY, xpBarPosition);
		updateAMVector2(KEY_ContingencyPositionX, KEY_ContingencyPositionY, contingencyPosition);
		updateAMVector2(KEY_ManaNumericPositionX, KEY_ManaNumericPositionY, manaNumericPosition);
		updateAMVector2(KEY_BurnoutNumericPositionX, KEY_BurnoutNumericPositionY, burnoutNumericPosition);
		updateAMVector2(KEY_XPNumericPositionX, KEY_XPNumericPositionY, XPNumericPosition);
		updateAMVector2(KEY_SpellBookPositionX, KEY_SpellBookPositionY, SpellBookPosition);

		Property buffProp;
		buffProp = get(CATEGORY_UI, KEY_ShowBuffs, true);
		buffProp.set(showBuffs);

		Property numProp;
		numProp = get(CATEGORY_UI, KEY_ShowNumerics, false);
		numProp.set(showNumerics);

		Property armorProp;
		armorProp = get(CATEGORY_UI, KEY_ShowArmorUI, true);
		armorProp.set(showArmorUI);

		Property minimalProp;
		minimalProp = get(CATEGORY_UI, KEY_ShowHudMinimally, false);
		minimalProp.set(showHudMinimally);

		Property xpShow;
		xpShow = get(CATEGORY_UI, KEY_ShowXPAlways, false);
		xpShow.set(showXPAlways);

		Property barShow;
		barShow = get(CATEGORY_UI, KEY_ShowHUDBars, true);
		barShow.set(showHudBars);

		save();
	}

	public void setSkillTreeSecondaryTierCap(int skillTreeLock){
		this.secondarySkillTreeTierCap = skillTreeLock;
	}

	private void updateAMVector2(String keyX, String keyY, AMVector2 value){
		Property prop;
		prop = get(CATEGORY_UI, keyX, 0);
		prop.set(value.x);

		prop = get(CATEGORY_UI, keyY, 0);
		prop.set(value.y);
	}

	public void setManaCap(double cap){
		this.manaCap = cap;
	}

}
