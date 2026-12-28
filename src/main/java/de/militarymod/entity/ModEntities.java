package de.militarymod.entity;

import de.militarymod.MilitaryMod;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class ModEntities {
	public static final EntityType<ExplosiveProjectile> ROCKET = projectile("rocket", ExplosiveProjectile.Kind.ROCKET);
	public static final EntityType<ExplosiveProjectile> GUIDED_MISSILE = projectile("guided_missile", ExplosiveProjectile.Kind.GUIDED_MISSILE);
	public static final EntityType<ExplosiveProjectile> ARTILLERY_ROCKET = projectile("artillery_rocket", ExplosiveProjectile.Kind.ARTILLERY_ROCKET);
	public static final EntityType<ExplosiveProjectile> TANK_SHELL = projectile("tank_shell", ExplosiveProjectile.Kind.TANK_SHELL);
	public static final EntityType<ExplosiveProjectile> AP_SHELL = projectile("ap_shell", ExplosiveProjectile.Kind.AP_SHELL);
	public static final EntityType<ExplosiveProjectile> AIRCRAFT_BOMB = projectile("aircraft_bomb", ExplosiveProjectile.Kind.BOMB);
	public static final EntityType<ExplosiveProjectile> GIANT_BOMB = projectile("giant_bomb", ExplosiveProjectile.Kind.GIANT_BOMB);
	public static final EntityType<ExplosiveProjectile> INCENDIARY_BOMB = projectile("incendiary_bomb", ExplosiveProjectile.Kind.INCENDIARY_BOMB);
	public static final EntityType<ExplosiveProjectile> BUNKER_BUSTER = projectile("bunker_buster", ExplosiveProjectile.Kind.BUNKER_BUSTER);
	public static final EntityType<ExplosiveProjectile> BOFORS_SHELL = projectile("bofors_shell", ExplosiveProjectile.Kind.BOFORS);
	public static final EntityType<ExplosiveProjectile> HOWITZER_SHELL = projectile("howitzer_shell", ExplosiveProjectile.Kind.HOWITZER);
	public static final EntityType<ExplosiveProjectile> MORTAR_SHELL = projectile("mortar_shell", ExplosiveProjectile.Kind.MORTAR);
	public static final EntityType<ExplosiveProjectile> SMOKE_MORTAR_SHELL = projectile("smoke_mortar_shell", ExplosiveProjectile.Kind.SMOKE_MORTAR);

	public static final EntityType<GrenadeEntity> GRENADE = register("grenade",
		EntityType.Builder.<GrenadeEntity>of(GrenadeEntity::new, MobCategory.MISC).noLootTable().sized(0.3F, 0.3F).clientTrackingRange(6).updateInterval(5));

	public static final EntityType<SmokeGrenadeEntity> SMOKE_GRENADE = register("smoke_grenade",
		EntityType.Builder.<SmokeGrenadeEntity>of(SmokeGrenadeEntity::new, MobCategory.MISC).noLootTable().sized(0.3F, 0.3F).clientTrackingRange(6).updateInterval(5));
	public static final EntityType<FlashbangEntity> FLASHBANG = register("flashbang",
		EntityType.Builder.<FlashbangEntity>of(FlashbangEntity::new, MobCategory.MISC).noLootTable().sized(0.3F, 0.3F).clientTrackingRange(6).updateInterval(5));
	public static final EntityType<LaunchedGrenadeEntity> LAUNCHED_GRENADE = register("launched_grenade",
		EntityType.Builder.<LaunchedGrenadeEntity>of(LaunchedGrenadeEntity::new, MobCategory.MISC).noLootTable().sized(0.3F, 0.3F).clientTrackingRange(8).updateInterval(2));

	public static final EntityType<TankEntity> TANK = register("tank",
		EntityType.Builder.of(TankEntity::new, MobCategory.MISC).sized(3.0F, 1.9F).eyeHeight(1.6F).clientTrackingRange(10).updateInterval(1));

	public static final EntityType<LongRangeMissile> LONG_RANGE_MISSILE = register("long_range_missile",
		EntityType.Builder.<LongRangeMissile>of(LongRangeMissile::new, MobCategory.MISC).noLootTable().noSave().sized(0.8F, 0.8F).clientTrackingRange(16).updateInterval(1).fireImmune());

	public static final EntityType<OrbitalBeamEntity> ORBITAL_BEAM = register("orbital_beam",
		EntityType.Builder.<OrbitalBeamEntity>of(OrbitalBeamEntity::new, MobCategory.MISC).noLootTable().noSave().sized(0.5F, 0.5F).clientTrackingRange(40).updateInterval(20).fireImmune());

	public static final EntityType<InterceptorMissile> INTERCEPTOR = register("interceptor",
		EntityType.Builder.<InterceptorMissile>of(InterceptorMissile::new, MobCategory.MISC).noLootTable().noSave().sized(0.4F, 0.4F).clientTrackingRange(16).updateInterval(1).fireImmune());

	public static final EntityType<MissileTruckEntity> MISSILE_TRUCK = register("missile_truck",
		EntityType.Builder.of(MissileTruckEntity::new, MobCategory.MISC).sized(3.0F, 2.2F).eyeHeight(1.8F).clientTrackingRange(10).updateInterval(1));

	public static final EntityType<GunshipEntity> GUNSHIP = register("gunship",
		EntityType.Builder.of(GunshipEntity::new, MobCategory.MISC).sized(5.0F, 4.0F).eyeHeight(2.5F).clientTrackingRange(16).updateInterval(1).fireImmune());
	public static final EntityType<AttackHelicopterEntity> ATTACK_HELICOPTER = register("attack_helicopter",
		EntityType.Builder.of(AttackHelicopterEntity::new, MobCategory.MISC).sized(3.0F, 2.6F).eyeHeight(1.9F).clientTrackingRange(16).updateInterval(1).fireImmune());
	public static final EntityType<FighterJetEntity> FIGHTER_JET = register("fighter_jet",
		EntityType.Builder.of(FighterJetEntity::new, MobCategory.MISC).sized(4.0F, 2.0F).eyeHeight(1.6F).clientTrackingRange(16).updateInterval(1).fireImmune());

	public static final EntityType<StrikeJetEntity> STRIKE_JET = register("strike_jet",
		EntityType.Builder.of(StrikeJetEntity::new, MobCategory.MISC).sized(4.0F, 2.0F).eyeHeight(1.6F).clientTrackingRange(16).updateInterval(1).fireImmune());
	public static final EntityType<SpyPlaneEntity> SPY_PLANE = register("spy_plane",
		EntityType.Builder.of(SpyPlaneEntity::new, MobCategory.MISC).sized(4.0F, 2.0F).eyeHeight(1.6F).clientTrackingRange(16).updateInterval(1).fireImmune());
	public static final EntityType<HeavyBomberEntity> HEAVY_BOMBER = register("heavy_bomber",
		EntityType.Builder.of(HeavyBomberEntity::new, MobCategory.MISC).sized(6.0F, 3.0F).eyeHeight(2.4F).clientTrackingRange(24).updateInterval(1).fireImmune());
	public static final EntityType<StealthBomberEntity> STEALTH_BOMBER = register("stealth_bomber",
		EntityType.Builder.of(StealthBomberEntity::new, MobCategory.MISC).sized(7.0F, 2.0F).eyeHeight(1.6F).clientTrackingRange(32).updateInterval(1).fireImmune());
	public static final EntityType<GuidedNukeEntity> GUIDED_NUKE = register("guided_nuke",
		EntityType.Builder.<GuidedNukeEntity>of(GuidedNukeEntity::new, MobCategory.MISC).noLootTable().sized(0.8F, 0.8F).clientTrackingRange(24).updateInterval(1).fireImmune());
	public static final EntityType<WarthogEntity> WARTHOG = register("warthog",
		EntityType.Builder.of(WarthogEntity::new, MobCategory.MISC).sized(4.0F, 2.2F).eyeHeight(1.6F).clientTrackingRange(20).updateInterval(1).fireImmune());
	public static final EntityType<RaptorEntity> RAPTOR = register("raptor",
		EntityType.Builder.of(RaptorEntity::new, MobCategory.MISC).sized(4.0F, 2.2F).eyeHeight(1.6F).clientTrackingRange(24).updateInterval(1).fireImmune());
	/** The transport plane: seats, a rear ramp and a cargo hold (hitbox as wide as the cabin; the wings are not part of it). */
	public static final EntityType<TransportPlaneEntity> TRANSPORT_PLANE = register("transport_plane",
		EntityType.Builder.of(TransportPlaneEntity::new, MobCategory.MISC).sized(5.0F, 5.2F).eyeHeight(4.6F).clientTrackingRange(24).updateInterval(1).fireImmune());
	/** A person or a crate under a round parachute. */
	public static final EntityType<ParachuteEntity> PARACHUTE = register("parachute",
		EntityType.Builder.of(ParachuteEntity::new, MobCategory.MISC).sized(0.8F, 0.5F).eyeHeight(0.3F).clientTrackingRange(16).updateInterval(1).fireImmune());
	public static final EntityType<SamMissile> SAM_MISSILE = register("sam_missile",
		EntityType.Builder.<SamMissile>of(SamMissile::new, MobCategory.MISC).noLootTable().noSave().sized(0.4F, 0.4F).clientTrackingRange(16).updateInterval(1).fireImmune());

	public static final EntityType<DroneEntity> RECON_DRONE = register("recon_drone",
		EntityType.Builder.of(DroneEntity::new, MobCategory.MISC).sized(0.6F, 0.3F).eyeHeight(0.15F).clientTrackingRange(10).updateInterval(1));
	public static final EntityType<DroneEntity> KAMIKAZE_DRONE = register("kamikaze_drone",
		EntityType.Builder.of(DroneEntity::new, MobCategory.MISC).sized(0.5F, 0.25F).eyeHeight(0.12F).clientTrackingRange(10).updateInterval(1));
	/** Fixed-wing loitering munition, fired from the missile truck. */
	public static final EntityType<DroneEntity> FALCON_DRONE = register("falcon_drone",
		EntityType.Builder.of(DroneEntity::new, MobCategory.MISC).sized(0.8F, 0.5F).eyeHeight(0.25F).clientTrackingRange(14).updateInterval(1).fireImmune());

	/** Warships: the hitbox is a small square amidships, the hull is covered by the {@link ShipPart} boxes and kept off the shore by probes. */
	public static final EntityType<ShipEntity> DESTROYER = ship("destroyer", ShipEntity.Type.DESTROYER);
	public static final EntityType<ShipEntity> MISSILE_CRUISER = ship("missile_cruiser", ShipEntity.Type.CRUISER);
	public static final EntityType<ShipEntity> CARRIER_SHIP = ship("carrier_ship", ShipEntity.Type.CARRIER);
	/** The boxes that make up a ship's hull, see {@link ShipPart}. */
	public static final EntityType<ShipPart> SHIP_PART = register("ship_part",
		EntityType.Builder.<ShipPart>of(ShipPart::new, MobCategory.MISC).noSave().noSummon().noLootTable().sized(1.0F, 1.0F).clientTrackingRange(24).updateInterval(20).fireImmune());
	/** The small fast boat for two: see {@link SpeedboatEntity}. */
	public static final EntityType<SpeedboatEntity> SPEEDBOAT = register("speedboat",
		EntityType.Builder.<SpeedboatEntity>of(SpeedboatEntity::new, MobCategory.MISC).sized(1.5F, 0.6F).eyeHeight(0.5F).clientTrackingRange(10).updateInterval(1));
	/** The ballistic missile submarine: the hitbox is a small block amidships, the hull is covered by {@link ShipPart} boxes. */
	public static final EntityType<SubmarineEntity> SUBMARINE = register("submarine",
		EntityType.Builder.<SubmarineEntity>of(SubmarineEntity::new, MobCategory.MISC).sized(2.5F, 5.0F).eyeHeight(4.0F).clientTrackingRange(24).updateInterval(1).fireImmune());
	/** The anti-submarine escort boat of the carrier group: sonar, torpedoes and sea mines, see {@link AswBoatEntity}. */
	public static final EntityType<AswBoatEntity> ASW_BOAT = register("asw_boat",
		EntityType.Builder.<AswBoatEntity>of(AswBoatEntity::new, MobCategory.MISC).sized(2.5F, 3.0F).eyeHeight(4.0F).clientTrackingRange(24).updateInterval(1).fireImmune());
	/** A homing torpedo: runs under water only. */
	public static final EntityType<TorpedoEntity> TORPEDO = register("torpedo",
		EntityType.Builder.<TorpedoEntity>of(TorpedoEntity::new, MobCategory.MISC).noLootTable().noSave().sized(0.6F, 0.6F).clientTrackingRange(16).updateInterval(1).fireImmune());
	/** A moored sea mine, hangs just below the surface. */
	public static final EntityType<SeaMineEntity> SEA_MINE = register("sea_mine",
		EntityType.Builder.<SeaMineEntity>of(SeaMineEntity::new, MobCategory.MISC).noLootTable().sized(1.0F, 1.0F).clientTrackingRange(10).updateInterval(20).fireImmune());
	public static final EntityType<ArtilleryPieceEntity> MORTAR = register("mortar",
		EntityType.Builder.of(ArtilleryPieceEntity::new, MobCategory.MISC).sized(1.1F, 1.3F).eyeHeight(1.0F).clientTrackingRange(10).updateInterval(2));
	public static final EntityType<ArtilleryPieceEntity> HOWITZER = register("howitzer",
		EntityType.Builder.of(ArtilleryPieceEntity::new, MobCategory.MISC).sized(2.6F, 1.8F).eyeHeight(1.4F).clientTrackingRange(12).updateInterval(2));

	// --- convoy vehicles
	public static final EntityType<MissileDefenseEntity> MISSILE_DEFENSE_VEHICLE = register("missile_defense_vehicle",
		EntityType.Builder.of(MissileDefenseEntity::new, MobCategory.MISC).sized(3.0F, 2.4F).eyeHeight(1.9F).clientTrackingRange(10).updateInterval(1));
	public static final EntityType<AntiAirEntity> ANTI_AIR_VEHICLE = register("anti_air_vehicle",
		EntityType.Builder.of(AntiAirEntity::new, MobCategory.MISC).sized(2.8F, 2.2F).eyeHeight(1.7F).clientTrackingRange(10).updateInterval(1));
	public static final EntityType<SelfPropelledHowitzerEntity> SELF_PROPELLED_HOWITZER = register("self_propelled_howitzer",
		EntityType.Builder.of(SelfPropelledHowitzerEntity::new, MobCategory.MISC).sized(3.0F, 2.3F).eyeHeight(1.8F).clientTrackingRange(12).updateInterval(1));
	public static final EntityType<TroopCarrierEntity> TROOP_CARRIER = register("troop_carrier",
		EntityType.Builder.of(TroopCarrierEntity::new, MobCategory.MISC).sized(2.5F, 2.2F).eyeHeight(1.8F).clientTrackingRange(10).updateInterval(1));
	public static final EntityType<CommandVehicleEntity> COMMAND_VEHICLE = register("command_vehicle",
		EntityType.Builder.of(CommandVehicleEntity::new, MobCategory.MISC).sized(3.0F, 2.4F).eyeHeight(1.9F).clientTrackingRange(10).updateInterval(1));
	public static final EntityType<ReconJeepEntity> RECON_JEEP = register("recon_jeep",
		EntityType.Builder.of(ReconJeepEntity::new, MobCategory.MISC).sized(1.7F, 1.5F).eyeHeight(1.2F).clientTrackingRange(10).updateInterval(1));
	public static final EntityType<TankDestroyerEntity> TANK_DESTROYER = register("tank_destroyer",
		EntityType.Builder.of(TankDestroyerEntity::new, MobCategory.MISC).sized(2.9F, 1.75F).eyeHeight(1.45F).clientTrackingRange(10).updateInterval(1));

	public static final EntityType<SoldierEntity> SOLDIER = register("soldier",
		EntityType.Builder.of(SoldierEntity::new, MobCategory.MISC).sized(0.6F, 1.95F).eyeHeight(1.74F).clientTrackingRange(8).updateInterval(2));

	/** The boss of an enemy stronghold, a soldier a size bigger. */
	public static final EntityType<GeneralEntity> GENERAL = register("general",
		EntityType.Builder.of(GeneralEntity::new, MobCategory.MISC).sized(0.72F, 2.34F).eyeHeight(2.09F).clientTrackingRange(10).updateInterval(2));

	/** Not saved: the spawner of the Militärwelt puts new civilians around the players. */
	public static final EntityType<CivilianEntity> CIVILIAN = register("civilian",
		EntityType.Builder.of(CivilianEntity::new, MobCategory.MISC).noSave().noLootTable().sized(0.6F, 1.95F).eyeHeight(1.74F)
			.clientTrackingRange(8).updateInterval(2));

	private ModEntities() {}

	private static EntityType<ExplosiveProjectile> projectile(String name, ExplosiveProjectile.Kind kind) {
		return register(name, EntityType.Builder.<ExplosiveProjectile>of((type, level) -> new ExplosiveProjectile(type, level, kind), MobCategory.MISC)
			.noLootTable().sized(0.4F, 0.4F).clientTrackingRange(10).updateInterval(1));
	}

	private static EntityType<ShipEntity> ship(String name, ShipEntity.Type type) {
		// the hull itself is covered by the boxes of ShipPart: this one only keeps the ship in the water
		return register(name, EntityType.Builder.of(ShipEntity::new, MobCategory.MISC).sized(type.width, (float) (ShipEntity.DRAFT + type.deck + 0.5))
			.eyeHeight((float) (ShipEntity.DRAFT + type.deck)).clientTrackingRange(24).updateInterval(1).fireImmune());
	}

	private static <T extends net.minecraft.world.entity.Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, MilitaryMod.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	public static void init() {
		FabricDefaultAttributeRegistry.register(TANK, TankEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(MORTAR, ArtilleryPieceEntity.createAttributes(ArtilleryPieceEntity.Type.MORTAR));
		FabricDefaultAttributeRegistry.register(HOWITZER, ArtilleryPieceEntity.createAttributes(ArtilleryPieceEntity.Type.HOWITZER));
		FabricDefaultAttributeRegistry.register(MISSILE_TRUCK, MissileTruckEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(MISSILE_DEFENSE_VEHICLE, MissileDefenseEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(ANTI_AIR_VEHICLE, AntiAirEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(SELF_PROPELLED_HOWITZER, SelfPropelledHowitzerEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(TROOP_CARRIER, TroopCarrierEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(COMMAND_VEHICLE, CommandVehicleEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(RECON_JEEP, ReconJeepEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(TANK_DESTROYER, TankDestroyerEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(FIGHTER_JET, FighterJetEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(GUNSHIP, GunshipEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(ATTACK_HELICOPTER, AttackHelicopterEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(STRIKE_JET, StrikeJetEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(SOLDIER, SoldierEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(GENERAL, GeneralEntity.createGeneralAttributes());
		FabricDefaultAttributeRegistry.register(CIVILIAN, CivilianEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(SPY_PLANE, SpyPlaneEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(HEAVY_BOMBER, HeavyBomberEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(WARTHOG, WarthogEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(RAPTOR, RaptorEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(TRANSPORT_PLANE, TransportPlaneEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(PARACHUTE, ParachuteEntity.createAttributes());
		ParachuteEntity.init();
		FabricDefaultAttributeRegistry.register(STEALTH_BOMBER, StealthBomberEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(DESTROYER, ShipEntity.createAttributes(ShipEntity.Type.DESTROYER));
		FabricDefaultAttributeRegistry.register(MISSILE_CRUISER, ShipEntity.createAttributes(ShipEntity.Type.CRUISER));
		FabricDefaultAttributeRegistry.register(CARRIER_SHIP, ShipEntity.createAttributes(ShipEntity.Type.CARRIER));
		FabricDefaultAttributeRegistry.register(SUBMARINE, SubmarineEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(ASW_BOAT, AswBoatEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(RECON_DRONE, DroneEntity.createAttributes(8.0));
		FabricDefaultAttributeRegistry.register(KAMIKAZE_DRONE, DroneEntity.createAttributes(4.0));
		FabricDefaultAttributeRegistry.register(FALCON_DRONE, DroneEntity.createAttributes(6.0));
	}
}
