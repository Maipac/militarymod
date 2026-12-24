package de.militarymod.world;

import de.militarymod.MilitaryMod;
import de.militarymod.structure.ModStructures;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Util;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/**
 * Where the enemy outposts (and, outside the Militärwelt, the military bases) will stand, also in land nobody has seen yet:
 * the same dice the world generator rolls for them, without building anything. Runs on a worker thread; results are kept.
 */
public final class StructurePlaces {
	/** By candidate chunk. */
	private static final Map<ChunkPos, Optional<Territory.Place>> FOUND = new ConcurrentHashMap<>();

	private StructurePlaces() {}

	static void clear() {
		FOUND.clear();
	}

	/** The structure places whose candidate chunk lies within {@code radius} blocks of the point. */
	public static CompletableFuture<List<Territory.Place>> around(ServerLevel level, int x, int z, int radius) {
		return CompletableFuture.supplyAsync(() -> {
			try {
				return search(level, x, z, radius);
			} catch (RuntimeException e) {
				MilitaryMod.LOGGER.error("Could not search for outposts", e);
				return List.<Territory.Place>of();
			}
		}, Util.backgroundExecutor());
	}

	private static List<Territory.Place> search(ServerLevel level, int x, int z, int radius) {
		ChunkGeneratorStructureState state = level.getChunkSource().getGeneratorState();
		List<Territory.Place> places = new ArrayList<>();
		for (var holder : state.possibleStructureSets()) {
			StructureSet set = holder.value();
			if (set.structures().stream().noneMatch(e -> ours(e.structure().value()))
				|| !(set.placement() instanceof RandomSpreadStructurePlacement spread)) {
				continue;
			}
			Climate.Sampler sampler = state.randomState().createClimateSampler(SamplerContext.builder().enableCaches().build());
			int size = spread.spacing();
			for (int cx = Math.floorDiv((x - radius) >> 4, size); cx <= Math.floorDiv((x + radius) >> 4, size); cx++) {
				for (int cz = Math.floorDiv((z - radius) >> 4, size); cz <= Math.floorDiv((z + radius) >> 4, size); cz++) {
					ChunkPos chunk = spread.getPotentialStructureChunk(state.getLevelSeed(), cx * size, cz * size);
					if (Math.abs(chunk.getMiddleBlockX() - x) > radius || Math.abs(chunk.getMiddleBlockZ() - z) > radius) {
						continue;
					}
					Optional<Territory.Place> found = FOUND.get(chunk);
					if (found == null) {
						found = predict(level, state, sampler, set, spread, chunk);
						FOUND.put(chunk, found);
					}
					found.ifPresent(places::add);
				}
			}
		}
		return places;
	}

	private static boolean ours(Structure structure) {
		return structure.type() == ModStructures.ENEMY_OUTPOST || structure.type() == ModStructures.MILITARY_BASE;
	}

	/** Picks from the set in the order of the game's own generator and keeps the first that would stand. */
	private static Optional<Territory.Place> predict(ServerLevel level, ChunkGeneratorStructureState state, Climate.Sampler sampler,
		StructureSet set, RandomSpreadStructurePlacement spread, ChunkPos chunk) {
		if (!spread.isStructureChunk(state, chunk.x(), chunk.z())) {
			return Optional.empty();
		}
		ChunkGenerator generator = level.getChunkSource().getGenerator();
		List<StructureSet.StructureSelectionEntry> options = new ArrayList<>(set.structures());
		WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));
		random.setLargeFeatureSeed(state.getLevelSeed(), chunk.x(), chunk.z());
		int total = options.stream().mapToInt(StructureSet.StructureSelectionEntry::weight).sum();
		while (!options.isEmpty()) {
			int choice = random.nextInt(total);
			int index = 0;
			for (StructureSet.StructureSelectionEntry entry : options) {
				choice -= entry.weight();
				if (choice < 0) {
					break;
				}
				index++;
			}
			StructureSet.StructureSelectionEntry entry = options.get(index);
			Structure structure = entry.structure().value();
			StructureStart start = structure.generate(entry.structure(), level.dimension(), level.registryAccess(), generator,
				generator.getBiomeSource(), sampler, state.randomState(), level.getServer().getStructureTemplateManager(),
				state.getLevelSeed(), chunk, 0, level, structure.biomes()::contains);
			if (start.isValid()) {
				return keep(generator, structure, start) ? Optional.ofNullable(Territory.of(start.getPieces().getFirst(), chunk))
					: Optional.empty();
			}
			options.remove(index);
			total -= entry.weight();
		}
		return Optional.empty();
	}

	/** The Militärwelt takes some of them away again (see its generator). */
	private static boolean keep(ChunkGenerator generator, Structure structure, StructureStart start) {
		if (!(generator instanceof MilitaryChunkGenerator military) || military.layout() == null) {
			return true;
		}
		BoundingBox box = start.getBoundingBox();
		return structure.type() != ModStructures.MILITARY_BASE
			&& military.layout().free(box.minX(), box.minZ(), box.maxX(), box.maxZ(), 8);
	}
}
