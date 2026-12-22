package de.militarymod.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.militarymod.structure.BaseBuilder;
import de.militarymod.structure.BasePiece;
import de.militarymod.structure.ModStructures;
import de.militarymod.team.Team;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.RandomSupport;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.jspecify.annotations.Nullable;

/**
 * The generator of the "Militärwelt": flat land and a huge sea, with cities, highways, fields and military bases built from
 * the map of {@link WorldLayout}. Vanilla ores, trees and small structures come on top, where the map leaves room.
 */
public class MilitaryChunkGenerator extends ChunkGenerator {
	public static final MapCodec<MilitaryChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(
		i -> i.group(BiomeSource.CODEC.fieldOf("biome_source").forGetter(ChunkGenerator::getBiomeSource))
			.apply(i, i.stable(MilitaryChunkGenerator::new)));

	private volatile WorldLayout layout;

	public MilitaryChunkGenerator(BiomeSource biomeSource) {
		super(biomeSource);
	}

	public @Nullable WorldLayout layout() {
		return layout;
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	@Override
	public ChunkGeneratorStructureState createState(HolderLookup<StructureSet> structureSets, RandomState randomState, long seed) {
		// what was explored before there were harbours and airports stays as it was
		ExploredArea.apply();
		layout = WorldLayout.of(seed);
		if (biomeSource instanceof MilitaryBiomeSource source) {
			source.useSeed(seed);
		}
		return super.createState(structureSets, randomState, seed);
	}

	/** New players arrive on the square in the middle of the first city. */
	@Override
	public ChunkPos getOrigin(RandomState randomState) {
		return new ChunkPos(1, 1);
	}

	// ------------------------------------------------------------------ terrain

	@Override
	public CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess chunk, Blender blender, RandomState randomState,
		StructureManager structureManager, BiomeManager biomeManager, @Nullable WorldGenRegion carverBiomeRegion, Set<Holder<Biome>> possibleBiomes) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		Heightmap oceanFloor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
		Heightmap worldSurface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
		ChunkPos chunkPos = chunk.getPos();
		int minY = chunk.getMinY();
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				Column column = column(chunkPos.getMinBlockX() + x, chunkPos.getMinBlockZ() + z);
				int top = Math.max(column.floor, column.water ? WorldLayout.SEA_LEVEL - 1 : column.floor);
				for (int y = minY; y <= top; y++) {
					BlockState state = column.at(y, minY);
					chunk.setBlockState(pos.set(x, y, z), state);
					oceanFloor.update(x, y, z, state);
					worldSurface.update(x, y, z, state);
				}
			}
		}
		return CompletableFuture.completedFuture(chunk);
	}

	/** What a column of terrain looks like: the height of its solid top, and what covers it. */
	private record Column(int floor, boolean water, boolean sand, boolean gravel) {
		BlockState at(int y, int minY) {
			if (y == minY) {
				return Blocks.BEDROCK.defaultBlockState();
			}
			if (y > floor) {
				return water && y < WorldLayout.SEA_LEVEL ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState();
			}
			if (y < 0) {
				return Blocks.DEEPSLATE.defaultBlockState();
			}
			if (y < floor - 3) {
				return Blocks.STONE.defaultBlockState();
			}
			if (sand) {
				return Blocks.SAND.defaultBlockState();
			}
			if (gravel) {
				return Blocks.GRAVEL.defaultBlockState();
			}
			return y == floor ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.DIRT.defaultBlockState();
		}
	}

	private Column column(int x, int z) {
		WorldLayout map = layout;
		if (map != null && map.water(x, z)) {
			int depth = map.depth(x, z);
			return new Column(WorldLayout.SEA_LEVEL - 1 - depth, true, depth <= 12, depth > 12);
		}
		boolean beach = map != null && map.beach(x, z);
		return new Column(map != null ? map.height(x, z) : WorldLayout.SURFACE_Y, false, beach, false);
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor heightAccessor, RandomState randomState) {
		Column column = column(x, z);
		if (column.water && type.isOpaque().test(Blocks.WATER.defaultBlockState())) {
			return WorldLayout.SEA_LEVEL;
		}
		return column.floor + 1;
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor heightAccessor, RandomState randomState) {
		Column column = column(x, z);
		int minY = heightAccessor.getMinY();
		BlockState[] states = new BlockState[Math.max(WorldLayout.SURFACE_Y, column.floor) + 2 - minY];
		for (int i = 0; i < states.length; i++) {
			states[i] = column.at(minY + i, minY);
		}
		return new NoiseColumn(minY, states);
	}

	// ------------------------------------------------------------------ everything that is built

	@Override
	public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structureManager) {
		WorldLayout map = layout;
		if (map != null) {
			// fields come first, so that a village or outpost is set down on top of them instead of being ploughed over
			CountryBuilder.build(new Canvas(level, chunk.getPos().getMinBlockX(), chunk.getPos().getMinBlockZ()), map);
		}
		super.applyBiomeDecoration(level, chunk, structureManager);
		if (map != null) {
			build(level, chunk.getPos(), map);
		}
	}

	private void build(WorldGenLevel level, ChunkPos chunkPos, WorldLayout map) {
		Canvas canvas = new Canvas(level, chunkPos.getMinBlockX(), chunkPos.getMinBlockZ());
		// cells are a whole number of chunks wide, so a chunk belongs to exactly one
		WorldLayout.Cell cell = map.cellAt(canvas.minX, canvas.minZ);
		if (cell.base() != null) {
			base(canvas, cell.base());
		}
		if (cell.site() != null) {
			SiteBuilders.build(canvas, map, cell.site());
		}
		RoadBuilder.build(canvas, map);
		if (cell.city() != null) {
			CityBuilder.build(canvas, cell.city(), CityState.isLiberated(cell.city().id()));
		}
	}

	private static void base(Canvas canvas, WorldLayout.Base base) {
		BlockPos origin = new BlockPos(base.x(), WorldLayout.SURFACE_Y + 1, base.z());
		Direction facing = base.facingEast() ? Direction.EAST : Direction.WEST;
		BoundingBox chunkBox = canvas.box();
		if (!BaseBuilder.bounds(origin, facing).intersects(chunkBox)) {
			return;
		}
		BaseBuilder.build(canvas.level, chunkBox, origin, facing, Team.values()[base.team()]);
		for (BaseBuilder.ChestSpot spot : BaseBuilder.chests(origin, facing)) {
			BlockPos at = spot.pos();
			canvas.loot(at.getX(), at.getY(), at.getZ(), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, spot.facing()),
				BasePiece.LOOT, seedOf(at));
		}
	}

	private static long seedOf(BlockPos pos) {
		return pos.asLong() * 0x9E3779B97F4A7C15L;
	}

	/** Vanilla's villages, temples and our outposts stay off the cities, bases and highways. */
	@Override
	public void createStructures(RegistryAccess registryAccess, ChunkGeneratorStructureState state, StructureManager structureManager,
		ChunkAccess centerChunk, StructureTemplateManager structureTemplateManager, ResourceKey<Level> dimension) {
		super.createStructures(registryAccess, state, structureManager, centerChunk, structureTemplateManager, dimension);
		WorldLayout map = layout;
		if (map == null || centerChunk.getAllStarts().isEmpty()) {
			return;
		}
		Map<Structure, StructureStart> kept = new HashMap<>(centerChunk.getAllStarts());
		boolean changed = kept.entrySet().removeIf(entry -> {
			Structure structure = entry.getKey();
			StructureStart start = entry.getValue();
			if (!start.isValid() || structure.step() != GenerationStep.Decoration.SURFACE_STRUCTURES) {
				return false;
			}
			// bases are placed by the map itself
			if (structure.type() == ModStructures.MILITARY_BASE) {
				return true;
			}
			BoundingBox box = start.getBoundingBox();
			return !map.free(box.minX(), box.minZ(), box.maxX(), box.maxZ(), 8);
		});
		if (changed) {
			centerChunk.setAllStarts(kept);
		}
	}

	@Override
	public void spawnOriginalMobs(WorldGenRegion worldGenRegion) {
		ChunkPos center = worldGenRegion.getCenter();
		BlockPos source = center.getWorldPosition().atY(worldGenRegion.getMaxY());
		WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(RandomSupport.generateUniqueSeed()));
		random.setDecorationSeed(worldGenRegion.getSeed(), center.getMinBlockX(), center.getMinBlockZ());
		NaturalSpawner.spawnMobsForChunkGeneration(worldGenRegion, source, center, random);
	}

	@Override
	public void addDebugScreenInfo(List<String> result, RandomState randomState, BlockPos feetPos, SamplerContext samplerContext) {
		WorldLayout map = layout;
		if (map == null) {
			return;
		}
		WorldLayout.City city = map.cityAt(feetPos.getX(), feetPos.getZ(), 0);
		if (city != null) {
			result.add("Militärwelt: " + city.name);
		}
		Site site = map.siteAt(feetPos.getX(), feetPos.getZ(), 0);
		if (site != null) {
			result.add("Militärwelt: " + site.name());
		}
	}

	@Override
	public int getSpawnHeight(LevelHeightAccessor heightAccessor) {
		return WorldLayout.SURFACE_Y + 1;
	}

	@Override
	public int getMinY() {
		return -64;
	}

	@Override
	public int getGenDepth() {
		return 384;
	}

	@Override
	public int getSeaLevel() {
		return WorldLayout.SEA_LEVEL;
	}
}
