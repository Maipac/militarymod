package de.militarymod;

import de.militarymod.entity.ModEntities;
import de.militarymod.entity.TankEntity;
import de.militarymod.item.ArtilleryStrikes;
import de.militarymod.item.ModItems;
import de.militarymod.network.ModNetworking;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MilitaryMod implements ModInitializer {
	public static final String MOD_ID = "militarymod";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		ModSounds.init();
		ModComponents.init();
		ModGameRules.init();
		ModEntities.init();
		ModItems.init();
		de.militarymod.block.ModBlocks.init();
		ModNetworking.init();
		de.militarymod.structure.ModStructures.init();
		de.militarymod.missile.SatelliteScanner.init();
		de.militarymod.missile.Emitters.init();
		de.militarymod.team.TeamCommand.init();
		de.militarymod.entity.PatrolCommand.init();
		de.militarymod.structure.BaseCommand.init();
		de.militarymod.missile.SpaceCommand.init();
		de.militarymod.ship.ShipInterior.init();
		de.militarymod.station.SpaceStation.init();
		de.militarymod.world.MilitaryWorld.init();
		de.militarymod.unit.Units.init();
		de.militarymod.economy.Economy.init();
		de.militarymod.repair.Repairs.init();
		de.militarymod.item.NightVision.init();

		ServerTickEvents.END_SERVER_TICK.register(ArtilleryStrikes::tick);
		ServerTickEvents.END_SERVER_TICK.register(de.militarymod.missile.MissileStrikes::tick);
		ServerTickEvents.END_SERVER_TICK.register(de.militarymod.missile.NuclearBlast::tick);
		ServerTickEvents.END_SERVER_TICK.register(de.militarymod.missile.OrbitalStrikes::tick);
		ServerTickEvents.END_SERVER_TICK.register(de.militarymod.missile.SatelliteScanner::tick);
		ServerTickEvents.END_SERVER_TICK.register(de.militarymod.entity.SmokeScreens::tick);
		ServerTickEvents.END_SERVER_TICK.register(de.militarymod.entity.ArtilleryFire::tick);
		ServerTickEvents.END_SERVER_TICK.register(de.militarymod.entity.PatrolSpawner::tick);
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			de.militarymod.entity.SmokeScreens.clear();
			de.militarymod.entity.SpecialOps.clear();
			de.militarymod.entity.ArtilleryFire.clear();
			de.militarymod.entity.PatrolSpawner.clear();
			de.militarymod.missile.OrbitalStrikes.clear();
		});

		de.militarymod.entity.RemoteView.init();
		// A pilot whose body follows a falcon cannot be hurt (it hangs in the air wherever the drone is).
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
			!de.militarymod.entity.RemoteView.active(entity) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY));

		// Crew inside a tank is protected: damage is passed on to the (armoured) tank instead.
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			if ((entity.getVehicle() instanceof TankEntity || entity.getVehicle() instanceof de.militarymod.entity.MissileTruckEntity
				|| entity.getVehicle() instanceof de.militarymod.entity.ConvoyVehicleEntity
				|| entity.getVehicle() instanceof de.militarymod.entity.FighterJetEntity
				|| entity.getVehicle() instanceof de.militarymod.entity.GunshipEntity
				|| entity.getVehicle() instanceof de.militarymod.entity.AttackHelicopterEntity)
				&& entity.getVehicle() instanceof net.minecraft.world.entity.Mob vehicle
				&& !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
				&& source.getEntity() != vehicle
				&& entity.level() instanceof ServerLevel level) {
				vehicle.hurtServer(level, source, amount * 0.5F);
				return false;
			}
			return true;
		});

		LOGGER.info("Military Arsenal geladen");
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
