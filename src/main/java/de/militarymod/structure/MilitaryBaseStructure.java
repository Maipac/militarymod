package de.militarymod.structure;

import com.mojang.serialization.MapCodec;
import de.militarymod.team.Team;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/** Huge enemy base: runway, four hangars full of aircraft, control tower, barracks, air defence, watchtowers, tanks. Rare. */
public class MilitaryBaseStructure extends Structure {
	public static final MapCodec<MilitaryBaseStructure> CODEC = simpleCodec(MilitaryBaseStructure::new);
	/** Largest difference in ground height over the base; the builder levels the ground, so a little slope is fine. */
	private static final int MAX_SLOPE = 14;
	/**
	 * The base shares its structure set (and so its spots in the world) with the small outposts, so the two never overlap.
	 * Only one in this many tries yields a base; otherwise the spot goes to an outpost.
	 */
	private static final int RARITY = 2;

	public MilitaryBaseStructure(Structure.StructureSettings settings) {
		super(settings);
	}

	@Override
	public Optional<Structure.GenerationStub> findGenerationPoint(Structure.GenerationContext context) {
		if (context.random().nextInt(RARITY) != 0) {
			return Optional.empty();
		}
		int cx = context.chunkPos().getBlockX(8);
		int cz = context.chunkPos().getBlockZ(8);
		Direction facing = Direction.Plane.HORIZONTAL.getRandomDirection(context.random());
		ChunkGenerator generator = context.chunkGenerator();
		int sea = generator.getSeaLevel();
		int[] heights = new int[9 * 6];
		int count = 0;
		int min = Integer.MAX_VALUE;
		int max = Integer.MIN_VALUE;
		BlockPos origin = new BlockPos(cx, 0, cz);
		// sample the whole footprint: forward -116..116 in steps of 29, right -92 (behind the runway) to 58 (the gate) in steps of 30
		for (int f = -BaseLayout.WALL_F; f <= BaseLayout.WALL_F; f += 29) {
			for (int r = -BaseLayout.WALL_RS; r <= BaseLayout.WALL_R; r += 30) {
				BlockPos p = CarrierBuilder.local(origin, facing, f, 0, r);
				int h = generator.getFirstFreeHeight(p.getX(), p.getZ(), Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
				NoiseColumn column = generator.getBaseColumn(p.getX(), p.getZ(), context.heightAccessor(), context.randomState());
				// no beaches, shallows, rivers or lava lakes
				if (h <= sea || !column.getBlock(h - 1).getFluidState().isEmpty() || !column.getBlock(h).getFluidState().isEmpty()) {
					return Optional.empty();
				}
				heights[count++] = h;
				min = Math.min(min, h);
				max = Math.max(max, h);
			}
		}
		if (max - min > MAX_SLOPE) {
			return Optional.empty();
		}
		java.util.Arrays.sort(heights, 0, count);
		BlockPos base = new BlockPos(cx, heights[count / 2], cz);
		Team team = Team.values()[context.random().nextInt(Team.values().length)];
		return Optional.of(new Structure.GenerationStub(base, builder -> builder.addPiece(new BasePiece(base, facing, team))));
	}

	@Override
	public StructureType<?> type() {
		return ModStructures.MILITARY_BASE;
	}
}
