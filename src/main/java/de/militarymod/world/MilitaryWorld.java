package de.militarymod.world;

import de.militarymod.MilitaryMod;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

/** The world type "Militärwelt" (world preset {@code militarymod:military_world}) and what belongs to it. */
public final class MilitaryWorld {
	private MilitaryWorld() {}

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
