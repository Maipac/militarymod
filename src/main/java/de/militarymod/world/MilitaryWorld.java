package de.militarymod.world;

import de.militarymod.MilitaryMod;
import de.militarymod.team.Team;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;

/** The world type "Militärwelt" (world preset {@code militarymod:military_world}) and what belongs to it. */
public final class MilitaryWorld {
	private MilitaryWorld() {}

	/**
	 * The team a player joins who has none yet and calls up troops. In the military world the occupiers are red, so
	 * newcomers fight for blue there; everywhere else they start in red.
	 */
	public static Team defaultTeam(MinecraftServer server) {
		return server.overworld().getChunkSource().getGenerator() instanceof MilitaryChunkGenerator ? Team.BLUE : Team.RED;
	}

	public static void init() {
		Registry.register(BuiltInRegistries.BIOME_SOURCE, MilitaryMod.id("military"), MilitaryBiomeSource.CODEC);
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, MilitaryMod.id("military"), MilitaryChunkGenerator.CODEC);
		CityWatcher.register();
		ServerTickEvents.END_SERVER_TICK.register(CityWatcher::tick);
		ServerTickEvents.END_SERVER_TICK.register(CivilianSpawner::tick);
		ServerLifecycleEvents.SERVER_STARTED.register(CityState::load);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			CityWatcher.clear();
			CityState.forget();
			CityPlan.clear();
			de.militarymod.entity.Alarm.clear();
		});
	}
}
