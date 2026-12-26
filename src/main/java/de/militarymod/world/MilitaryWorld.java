package de.militarymod.world;

import de.militarymod.MilitaryMod;
import de.militarymod.team.Team;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import org.jspecify.annotations.Nullable;

/** The world type "Militärwelt" (world preset {@code militarymod:military_world}) and what belongs to it. */
public final class MilitaryWorld {
	private MilitaryWorld() {}

	/**
	 * The team a player joins who has none yet and calls up troops. In the military world the occupiers are red, so
	 * newcomers fight for blue there; everywhere else they start in red.
	 */
	public static Team defaultTeam(MinecraftServer server) {
		return active(server) ? Team.BLUE : Team.RED;
	}

	/** True if this is a world of the type "Militärwelt". */
	public static boolean active(MinecraftServer server) {
		return server.overworld().getChunkSource().getGenerator() instanceof MilitaryChunkGenerator;
	}

	/** The city of the Militärwelt around this spot, or null (open country, or another kind of world). */
	public static WorldLayout.@Nullable City cityAt(ServerLevel level, int x, int z) {
		if (!(level.getChunkSource().getGenerator() instanceof MilitaryChunkGenerator generator)) {
			return null;
		}
		WorldLayout layout = generator.layout();
		return layout == null ? null : layout.cityAt(x, z, 16);
	}

	/** A city as the menu of the units lists it: {@code enemy} while it is still occupied. */
	public record Place(String id, String name, int x, int z, boolean enemy) {}

	/** The cities nearest to this spot (none outside the military world). */
	public static List<Place> citiesNear(ServerLevel level, int x, int z, int most) {
		if (!(level.getChunkSource().getGenerator() instanceof MilitaryChunkGenerator generator) || generator.layout() == null) {
			return List.of();
		}
		return generator.layout().citiesAround(x, z, 3).stream()
			.sorted(Comparator.comparingDouble(c -> Math.hypot(c.x - x, c.z - z)))
			.limit(most)
			.map(c -> new Place(c.id(), c.name, c.x, c.z, c.occupied && !CityState.isLiberated(c.id())))
			.toList();
	}

	/**
	 * The command post of the city around this spot: who holds it, holds the city. A city that was never occupied has none;
	 * its middle stands for it. Null outside cities.
	 */
	public static @Nullable BlockPos commandPost(ServerLevel level, int x, int z) {
		WorldLayout.City city = cityAt(level, x, z);
		if (city == null) {
			return null;
		}
		return city.occupied ? CityPlan.of(city).garrison.post() : new BlockPos(city.x, WorldLayout.SURFACE_Y + 1, city.z);
	}

	public static void init() {
		Registry.register(BuiltInRegistries.BIOME_SOURCE, MilitaryMod.id("military"), MilitaryBiomeSource.CODEC);
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, MilitaryMod.id("military"), MilitaryChunkGenerator.CODEC);
		CityWatcher.register();
		SiteCommand.register();
		TerritoryMap.init();
		ServerTickEvents.END_SERVER_TICK.register(CityWatcher::tick);
		ServerTickEvents.END_SERVER_TICK.register(CivilianSpawner::tick);
		ServerLifecycleEvents.SERVER_STARTING.register(ExploredArea::starting);
		ServerLifecycleEvents.SERVER_STARTED.register(CityState::load);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			CityWatcher.clear();
			CityState.forget();
			CityPlan.clear();
			StructurePlaces.clear();
			de.militarymod.entity.Alarm.clear();
			de.militarymod.entity.Defence.clear();
			ExploredArea.stopped();
		});
	}
}
