package de.militarymod.item;

import de.militarymod.MilitaryMod;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;

public final class ModItems {
	public static final List<Item> ALL = new ArrayList<>();

	// --- materials / parts
	public static final Item STEEL_INGOT = register("steel_ingot", Item::new, new Item.Properties());
	public static final Item GUN_BARREL = register("gun_barrel", Item::new, new Item.Properties());
	public static final Item GUN_MECHANISM = register("gun_mechanism", Item::new, new Item.Properties());
	public static final Item ELECTRONICS = register("electronics", Item::new, new Item.Properties());

	// --- ammunition
	public static final Item BULLET_9MM = register("bullet_9mm", Item::new, new Item.Properties());
	public static final Item BULLET_556 = register("bullet_556", Item::new, new Item.Properties());
	public static final Item BULLET_50BMG = register("bullet_50bmg", Item::new, new Item.Properties());
	public static final Item SHOTGUN_SHELL = register("shotgun_shell", Item::new, new Item.Properties());
	public static final Item ROCKET = register("rocket", Item::new, new Item.Properties().stacksTo(16));
	public static final Item GUIDED_MISSILE = register("guided_missile", Item::new, new Item.Properties().stacksTo(8).rarity(Rarity.UNCOMMON));
	public static final Item ARTILLERY_ROCKET = register("artillery_rocket", Item::new, new Item.Properties().stacksTo(16));
	public static final Item TANK_SHELL = register("tank_shell", Item::new, new Item.Properties().stacksTo(16));
	/** Armour-piercing shell of the tank destroyer. */
	public static final Item AP_SHELL = register("ap_shell", Item::new, new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
	public static final Item GRENADE = register("grenade", GrenadeItem::new, new Item.Properties());

	// --- magazines
	public static final Item PISTOL_MAGAZINE = register("pistol_magazine", p -> new MagazineItem(12, () -> ModItems.BULLET_9MM, p), new Item.Properties());
	public static final Item SMG_MAGAZINE = register("smg_magazine", p -> new MagazineItem(30, () -> ModItems.BULLET_9MM, p), new Item.Properties());
	public static final Item RIFLE_MAGAZINE = register("rifle_magazine", p -> new MagazineItem(30, () -> ModItems.BULLET_556, p), new Item.Properties());
	public static final Item SNIPER_MAGAZINE = register("sniper_magazine", p -> new MagazineItem(5, () -> ModItems.BULLET_50BMG, p), new Item.Properties());

	// --- firearms                                                          dmg pel int auto  cap spread range eff reload recoil
	public static final Item PISTOL = gun("pistol", new GunItem.Stats(5.0F, 1, 5, false, 12, 1.5F, 64, 24, 30, 3.0F,
		GunItem.Sound.PISTOL, () -> ModItems.PISTOL_MAGAZINE, () -> ModItems.BULLET_9MM), Rarity.COMMON);
	public static final Item SMG = gun("smg", new GunItem.Stats(3.5F, 1, 2, true, 30, 3.5F, 64, 20, 40, 1.2F,
		GunItem.Sound.PISTOL, () -> ModItems.SMG_MAGAZINE, () -> ModItems.BULLET_9MM), Rarity.COMMON);
	public static final Item ASSAULT_RIFLE = gun("assault_rifle", new GunItem.Stats(6.0F, 1, 3, true, 30, 1.8F, 128, 48, 45, 1.6F,
		GunItem.Sound.RIFLE, () -> ModItems.RIFLE_MAGAZINE, () -> ModItems.BULLET_556), Rarity.UNCOMMON);
	public static final Item SHOTGUN = gun("shotgun", new GunItem.Stats(3.0F, 8, 18, false, 6, 9.0F, 32, 10, 10, 5.0F,
		GunItem.Sound.SHOTGUN, null, () -> ModItems.SHOTGUN_SHELL), Rarity.COMMON);
	public static final Item SNIPER_RIFLE = gun("sniper_rifle", new GunItem.Stats(24.0F, 1, 35, false, 5, 0.15F, 256, 160, 60, 6.0F,
		GunItem.Sound.SNIPER, () -> ModItems.SNIPER_MAGAZINE, () -> ModItems.BULLET_50BMG), Rarity.RARE);

	// --- heavy weapons
	public static final Item ROCKET_LAUNCHER = register("rocket_launcher", p -> new LauncherItem(false, p), new Item.Properties().rarity(Rarity.UNCOMMON));
	public static final Item GUIDED_MISSILE_LAUNCHER = register("guided_missile_launcher", p -> new LauncherItem(true, p), new Item.Properties().rarity(Rarity.RARE));
	public static final Item ARTILLERY_RADIO = register("artillery_radio", ArtilleryRadioItem::new, new Item.Properties().rarity(Rarity.EPIC));
	public static final Item TANK = register("tank", TankItem::new, new Item.Properties().rarity(Rarity.EPIC));

	// --- long-range missile system
	public static final Item CRUISE_MISSILE = register("cruise_missile", p -> new MissileItem(de.militarymod.missile.MissileType.CRUISE, p), new Item.Properties().stacksTo(4).rarity(Rarity.RARE));
	public static final Item BALLISTIC_MISSILE = register("ballistic_missile", p -> new MissileItem(de.militarymod.missile.MissileType.BALLISTIC, p), new Item.Properties().stacksTo(2).rarity(Rarity.EPIC));
	public static final Item TARGET_DESIGNATOR = register("target_designator", TargetDesignatorItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
	public static final Item TARGET_MEMORY = register("target_memory", TargetMemoryItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));

	// --- air defense, mobile launcher, strategic weapons
	public static final Item INTERCEPTOR = register("interceptor", Item::new, new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
	public static final Item MISSILE_TRUCK = register("missile_truck", MissileTruckItem::new, new Item.Properties().rarity(Rarity.EPIC));
	public static final Item NUCLEAR_WARHEAD = register("nuclear_warhead", Item::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
	public static final Item ICBM = register("icbm", p -> new MissileItem(de.militarymod.missile.MissileType.ICBM, p), new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());

	// --- reconnaissance, air force, navy
	public static final Item SPY_SATELLITE = register("spy_satellite", p -> new MissileItem(de.militarymod.missile.MissileType.SATELLITE, p), new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
	public static final Item WEAPON_SATELLITE = register("weapon_satellite", p -> new MissileItem(de.militarymod.missile.MissileType.WEAPON_SATELLITE, p), new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
	public static final Item SPACE_STATION = register("space_station", p -> new MissileItem(de.militarymod.missile.MissileType.STATION, p), new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
	public static final Item ASAT_MISSILE = register("asat_missile", p -> new MissileItem(de.militarymod.missile.MissileType.ASAT, p), new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
	public static final Item FIGHTER_JET = register("fighter_jet", JetItem::new, new Item.Properties().rarity(Rarity.EPIC));
	public static final Item AIRCRAFT_BOMB = register("aircraft_bomb", Item::new, new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
	public static final Item AIRCRAFT_CARRIER = register("aircraft_carrier", CarrierItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
	public static final Item DESTROYER = register("destroyer", p -> new ShipItem(de.militarymod.entity.ShipEntity.Type.DESTROYER, p), new Item.Properties().rarity(Rarity.EPIC));
	public static final Item MISSILE_CRUISER = register("missile_cruiser", p -> new ShipItem(de.militarymod.entity.ShipEntity.Type.CRUISER, p), new Item.Properties().rarity(Rarity.EPIC));
	public static final Item CARRIER_SHIP = register("carrier_ship", p -> new ShipItem(de.militarymod.entity.ShipEntity.Type.CARRIER, p), new Item.Properties().rarity(Rarity.EPIC));
	public static final Item GUNSHIP = register("gunship", GunshipItem::new, new Item.Properties().rarity(Rarity.EPIC));
	public static final Item ATTACK_HELICOPTER = register("attack_helicopter", HelicopterItem::new, new Item.Properties().rarity(Rarity.EPIC));
	public static final Item BOFORS_SHELL = register("bofors_shell", Item::new, new Item.Properties().stacksTo(64).rarity(Rarity.UNCOMMON));
	public static final Item HOWITZER_SHELL = register("howitzer_shell", Item::new, new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
	public static final Item SAM_MISSILE = register("sam_missile", Item::new, new Item.Properties().stacksTo(8).rarity(Rarity.RARE));
	public static final Item STRIKE_JET = register("strike_jet", p -> new JetItem(() -> de.militarymod.entity.ModEntities.STRIKE_JET, "strike_jet", 5, p),
		new Item.Properties().rarity(Rarity.EPIC));

	// --- v1.5: teams, soldiers, mines
	public static final Item TEAM_BADGE = register("team_badge", TeamBadgeItem::new, new Item.Properties().rarity(Rarity.UNCOMMON));
	public static final Item COMMAND_TABLET = register("command_tablet", CommandTabletItem::new, new Item.Properties().rarity(Rarity.RARE));
	public static final Item SOLDIER_RIFLEMAN = register("soldier_rifleman", p -> new SoldierItem(de.militarymod.entity.SoldierEntity.Role.RIFLEMAN, p), new Item.Properties().rarity(Rarity.UNCOMMON));
	public static final Item SOLDIER_GUNNER = register("soldier_gunner", p -> new SoldierItem(de.militarymod.entity.SoldierEntity.Role.GUNNER, p), new Item.Properties().rarity(Rarity.UNCOMMON));
	public static final Item SOLDIER_SNIPER = register("soldier_sniper", p -> new SoldierItem(de.militarymod.entity.SoldierEntity.Role.SNIPER, p), new Item.Properties().rarity(Rarity.RARE));
	public static final Item SOLDIER_MEDIC = register("soldier_medic", p -> new SoldierItem(de.militarymod.entity.SoldierEntity.Role.MEDIC, p), new Item.Properties().rarity(Rarity.UNCOMMON));

	// --- special forces: units, the radio call and their weapons
	public static final Item SOLDIER_COMMANDO = register("soldier_commando", p -> new SoldierItem(de.militarymod.entity.SoldierEntity.Role.COMMANDO, p), new Item.Properties().rarity(Rarity.RARE));
	public static final Item SOLDIER_BREACHER = register("soldier_breacher", p -> new SoldierItem(de.militarymod.entity.SoldierEntity.Role.BREACHER, p), new Item.Properties().rarity(Rarity.RARE));
	public static final Item SOLDIER_HEAVY = register("soldier_heavy", p -> new SoldierItem(de.militarymod.entity.SoldierEntity.Role.HEAVY, p), new Item.Properties().rarity(Rarity.EPIC));
	public static final Item SOLDIER_RAILGUNNER = register("soldier_railgunner", p -> new SoldierItem(de.militarymod.entity.SoldierEntity.Role.RAILGUNNER, p), new Item.Properties().rarity(Rarity.EPIC));
	public static final Item STRIKE_TEAM_CALL = register("strike_team_call", StrikeTeamItem::new, new Item.Properties().rarity(Rarity.EPIC));

	public static final Item MINIGUN_BELT = register("minigun_belt", p -> new MagazineItem(150, () -> ModItems.BULLET_556, p), new Item.Properties());
	public static final Item RAILGUN_SLUG = register("railgun_slug", Item::new, new Item.Properties().stacksTo(32).rarity(Rarity.UNCOMMON));
	public static final Item SPECIAL_CARBINE = gun("special_carbine", new GunItem.Stats(8.0F, 1, 3, true, 30, 0.9F, 128, 64, 35, 0.9F,
		GunItem.Sound.SUPPRESSED, () -> ModItems.RIFLE_MAGAZINE, () -> ModItems.BULLET_556), Rarity.RARE);
	public static final Item MINIGUN = register("minigun", p -> new MinigunItem(new GunItem.Stats(4.0F, 1, 1, true, 150, 4.0F, 80, 40, 80, 0.35F,
		GunItem.Sound.MINIGUN, () -> ModItems.MINIGUN_BELT, () -> ModItems.BULLET_556), p), new Item.Properties().rarity(Rarity.EPIC));
	public static final Item RAILGUN = register("railgun", p -> new RailgunItem(new GunItem.Stats(40.0F, 1, 30, false, 4, 0.0F, 160, 160, 50, 6.0F,
		GunItem.Sound.RAILGUN, null, () -> ModItems.RAILGUN_SLUG), p), new Item.Properties().rarity(Rarity.EPIC));
	public static final Item GRENADE_LAUNCHER = register("grenade_launcher", p -> new GrenadeLauncherItem(new GunItem.Stats(0.0F, 1, 12, false, 6, 0.6F, 64, 64, 30, 4.0F,
		GunItem.Sound.THUMP, null, () -> ModItems.GRENADE), p), new Item.Properties().rarity(Rarity.RARE));
	public static final Item FLASHBANG = register("flashbang",
		p -> new GrenadeItem(p, de.militarymod.entity.FlashbangEntity::new), new Item.Properties().rarity(Rarity.UNCOMMON));
	/** Ballistic shield: the breachers carry it, players can block with it too. */
	public static final Item RIOT_SHIELD = register("riot_shield", p -> new TooltipItem(p, "riot_shield", 1),
		new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)
			.component(DataComponents.BLOCKS_ATTACKS, new BlocksAttacks(0.15F, 0.5F,
				java.util.List.of(new BlocksAttacks.DamageReduction(100.0F, java.util.Optional.empty(), 0.0F, 1.0F)),
				new BlocksAttacks.ItemDamageFunction(0.0F, 0.0F, 0.0F), java.util.Optional.empty(),
				java.util.Optional.of(SoundEvents.SHIELD_BLOCK), java.util.Optional.empty()))
			.equippableUnswappable(EquipmentSlot.OFFHAND));

	public static final Item SPY_PLANE = register("spy_plane", p -> new JetItem(() -> de.militarymod.entity.ModEntities.SPY_PLANE, "spy_plane", 5, p),
		new Item.Properties().rarity(Rarity.EPIC));

	public static final Item HEAVY_BOMBER = register("heavy_bomber", p -> new JetItem(() -> de.militarymod.entity.ModEntities.HEAVY_BOMBER, "heavy_bomber", 5, p),
		new Item.Properties().rarity(Rarity.EPIC));
	public static final Item STEALTH_BOMBER = register("stealth_bomber", p -> new JetItem(() -> de.militarymod.entity.ModEntities.STEALTH_BOMBER, "stealth_bomber", 6, p),
		new Item.Properties().rarity(Rarity.EPIC));
	public static final Item GUIDED_NUKE = register("guided_nuke", p -> new TooltipItem(p, "guided_nuke", 3), new Item.Properties().stacksTo(2).rarity(Rarity.EPIC));
	public static final Item WARTHOG = register("warthog", p -> new JetItem(() -> de.militarymod.entity.ModEntities.WARTHOG, "warthog", 5, p),
		new Item.Properties().rarity(Rarity.EPIC));
	public static final Item RAPTOR = register("raptor", p -> new JetItem(() -> de.militarymod.entity.ModEntities.RAPTOR, "raptor", 5, p),
		new Item.Properties().rarity(Rarity.EPIC));
	/** The transport plane (C-130 style): troops, parachute jumps and air-dropped cargo. */
	public static final Item TRANSPORT_PLANE = register("transport_plane", p -> new JetItem(() -> de.militarymod.entity.ModEntities.TRANSPORT_PLANE, "transport_plane", 6, p),
		new Item.Properties().rarity(Rarity.EPIC));
	/** Parachute pack: right click while falling opens the parachute. */
	public static final Item PARACHUTE_PACK = register("parachute_pack", ParachutePackItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
	/** Long-range radar-guided air-to-air missile of the Raptor (AIM-120 style). */
	public static final Item AIM_120 = register("aim_120", p -> new TooltipItem(p, "aim120", 2), new Item.Properties().stacksTo(6).rarity(Rarity.RARE));
	/** Short-range heat-seeking air-to-air missile of the Raptor (AIM-9 style). */
	public static final Item AIM_9 = register("aim_9", p -> new TooltipItem(p, "aim9", 2), new Item.Properties().stacksTo(4).rarity(Rarity.RARE));
	// --- protective gear (see ProtectiveGear): helmet and vest stop part of every bullet, the goggles give night vision
	public static final Item COMBAT_HELMET = register("combat_helmet", p -> new TooltipItem(p, "combat_helmet", 2),
		new Item.Properties().humanoidArmor(ProtectiveGear.HELMET_MATERIAL, ArmorType.HELMET).rarity(Rarity.UNCOMMON));
	public static final Item KEVLAR_VEST = register("kevlar_vest", p -> new TooltipItem(p, "kevlar_vest", 2),
		new Item.Properties().humanoidArmor(ProtectiveGear.VEST_MATERIAL, ArmorType.CHESTPLATE).rarity(Rarity.UNCOMMON));
	public static final Item NIGHT_VISION_GOGGLES = register("night_vision_goggles", p -> new NightVisionItem(p, "night_vision_goggles", 2),
		new Item.Properties().equippable(EquipmentSlot.HEAD).stacksTo(1).rarity(Rarity.UNCOMMON));
	/** The goggles mounted on the helmet (crafted from the two, keeping the helmet's wear and enchantments). */
	public static final Item COMBAT_HELMET_NVG = register("combat_helmet_nvg", p -> new NightVisionItem(p, "combat_helmet_nvg", 2),
		new Item.Properties().humanoidArmor(ProtectiveGear.HELMET_MATERIAL, ArmorType.HELMET).rarity(Rarity.RARE));

	public static final Item GIANT_BOMB = register("giant_bomb", p -> new TooltipItem(p, "giant_bomb", 1), new Item.Properties().stacksTo(8).rarity(Rarity.RARE));
	public static final Item INCENDIARY_BOMB = register("incendiary_bomb", p -> new TooltipItem(p, "incendiary_bomb", 1), new Item.Properties().stacksTo(8).rarity(Rarity.RARE));
	public static final Item BUNKER_BUSTER = register("bunker_buster", p -> new TooltipItem(p, "bunker_buster", 1), new Item.Properties().stacksTo(8).rarity(Rarity.RARE));

	public static final Item SMOKE_GRENADE = register("smoke_grenade",
		p -> new GrenadeItem(p, de.militarymod.entity.SmokeGrenadeEntity::new), new Item.Properties().rarity(Rarity.UNCOMMON));
	public static final Item RECON_DRONE = register("recon_drone", p -> new DroneItem(false, p), new Item.Properties().rarity(Rarity.UNCOMMON));
	public static final Item KAMIKAZE_DRONE = register("kamikaze_drone", p -> new DroneItem(true, p), new Item.Properties().rarity(Rarity.RARE));
	/** Fixed-wing loitering munition for the missile truck. */
	public static final Item FALCON_DRONE = register("falcon_drone", p -> new TooltipItem(p, "falcon_drone", 4), new Item.Properties().stacksTo(2).rarity(Rarity.EPIC));
	public static final Item DETONATOR = register("detonator", DetonatorItem::new, new Item.Properties().rarity(Rarity.RARE));

	public static final Item MORTAR = register("mortar", p -> new ArtilleryPieceItem(de.militarymod.entity.ArtilleryPieceEntity.Type.MORTAR, p), new Item.Properties().rarity(Rarity.RARE));
	public static final Item HOWITZER = register("howitzer", p -> new ArtilleryPieceItem(de.militarymod.entity.ArtilleryPieceEntity.Type.HOWITZER, p), new Item.Properties().rarity(Rarity.EPIC));
	public static final Item MORTAR_SHELL = register("mortar_shell", p -> new TooltipItem(p, "mortar_shell", 1), new Item.Properties().stacksTo(16));
	public static final Item SMOKE_MORTAR_SHELL = register("smoke_mortar_shell", p -> new TooltipItem(p, "smoke_mortar_shell", 1), new Item.Properties().stacksTo(16));

	// --- convoy vehicles
	public static final Item MISSILE_DEFENSE_VEHICLE = register("missile_defense_vehicle",
		p -> new ConvoyItem(p, () -> de.militarymod.entity.ModEntities.MISSILE_DEFENSE_VEHICLE, "missile_defense"), new Item.Properties().rarity(Rarity.EPIC));
	public static final Item ANTI_AIR_VEHICLE = register("anti_air_vehicle",
		p -> new ConvoyItem(p, () -> de.militarymod.entity.ModEntities.ANTI_AIR_VEHICLE, "anti_air"), new Item.Properties().rarity(Rarity.EPIC));
	public static final Item SELF_PROPELLED_HOWITZER = register("self_propelled_howitzer",
		p -> new ConvoyItem(p, () -> de.militarymod.entity.ModEntities.SELF_PROPELLED_HOWITZER, "howitzer"), new Item.Properties().rarity(Rarity.EPIC));
	public static final Item TROOP_CARRIER = register("troop_carrier",
		p -> new ConvoyItem(p, () -> de.militarymod.entity.ModEntities.TROOP_CARRIER, "troop_carrier"), new Item.Properties().rarity(Rarity.RARE));
	public static final Item COMMAND_VEHICLE = register("command_vehicle",
		p -> new ConvoyItem(p, () -> de.militarymod.entity.ModEntities.COMMAND_VEHICLE, "command_vehicle"), new Item.Properties().rarity(Rarity.EPIC));
	public static final Item RECON_JEEP = register("recon_jeep",
		p -> new ConvoyItem(p, () -> de.militarymod.entity.ModEntities.RECON_JEEP, "recon_jeep"), new Item.Properties().rarity(Rarity.RARE));
	public static final Item TANK_DESTROYER = register("tank_destroyer",
		p -> new ConvoyItem(p, () -> de.militarymod.entity.ModEntities.TANK_DESTROYER, "tank_destroyer"), new Item.Properties().rarity(Rarity.EPIC));

	/** The ballistic missile submarine: dives, hides from radar and fires cruise and ballistic missiles from its tubes. */
	public static final Item SUBMARINE = register("submarine", SubmarineItem::new, new Item.Properties().rarity(Rarity.EPIC));

	/** The anti-submarine escort boat: sonar, torpedoes, sea mines, shadows the carrier by itself. */
	public static final Item ASW_BOAT = register("asw_boat", AswBoatItem::new, new Item.Properties().rarity(Rarity.EPIC));
	/** Ammunition of the escort boat: a homing torpedo. */
	public static final Item TORPEDO = register("torpedo", p -> new TooltipItem(p, "torpedo", 3), new Item.Properties().rarity(Rarity.RARE).stacksTo(16));
	/** A moored sea mine: right-click on the water to lay it, or load it into the escort boat. */
	public static final Item SEA_MINE = register("sea_mine", SeaMineItem::new, new Item.Properties().rarity(Rarity.RARE).stacksTo(16));

	/** A small, fast motor boat for two (and the boat of the dock of the aircraft carrier). */
	public static final Item SPEEDBOAT = register("speedboat", SpeedboatItem::new, new Item.Properties().rarity(Rarity.RARE));

	/** The medal of a defeated enemy general, a trophy. */
	public static final Item GENERAL_MEDAL = register("general_medal", Item::new, new Item.Properties().stacksTo(16).rarity(Rarity.EPIC));

	public static final ResourceKey<CreativeModeTab> TAB_KEY = ResourceKey.create(Registries.CREATIVE_MODE_TAB, MilitaryMod.id("arsenal"));

	private ModItems() {}

	private static Item gun(String name, GunItem.Stats stats, Rarity rarity) {
		return register(name, p -> new GunItem(stats, p), new Item.Properties().rarity(rarity));
	}

	public static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MilitaryMod.id(name));
		Item item = Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
		ALL.add(item);
		return item;
	}

	public static void init() {
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, TAB_KEY, FabricCreativeModeTab.builder()
			.title(Component.translatable("itemGroup.militarymod.arsenal"))
			.icon(() -> new ItemStack(ASSAULT_RIFLE))
			.displayItems((params, output) -> {
				for (Item item : ALL) {
					output.accept(item);
				}
			})
			.build());
	}
}
