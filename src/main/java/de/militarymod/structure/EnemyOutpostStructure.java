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

/** Fortified camp of a foreign team on dry, fairly flat ground: walls, watchtower, sentry gun, mines, soldiers and a supply chest. */
public class EnemyOutpostStructure extends Structure {
	public static final MapCodec<EnemyOutpostStructure> CODEC = simpleCodec(EnemyOutpostStructure::new);
	/** Largest difference in ground height over the camp that is still accepted. */
	private static final int MAX_SLOPE = 4;
	/** Distance of the sample points from the centre (the platform of the camp reaches 12 blocks out). */
	private static final int SAMPLE = 12;

	public EnemyOutpostStructure(Structure.StructureSettings settings) {
		super(settings);
	}

	@Override
	public Optional<Structure.GenerationStub> findGenerationPoint(Structure.GenerationContext context) {
		int cx = context.chunkPos().getBlockX(8);
		int cz = context.chunkPos().getBlockZ(8);
		ChunkGenerator generator = context.chunkGenerator();
		int sea = generator.getSeaLevel();
		int min = Integer.MAX_VALUE;
		int max = Integer.MIN_VALUE;
		int sum = 0;
		for (int dx = -SAMPLE; dx <= SAMPLE; dx += SAMPLE) {
			for (int dz = -SAMPLE; dz <= SAMPLE; dz += SAMPLE) {
				int x = cx + dx;
				int z = cz + dz;
				// height of the first free block above the ground
				int h = generator.getFirstFreeHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
				NoiseColumn column = generator.getBaseColumn(x, z, context.heightAccessor(), context.randomState());
				// no beaches, shallows, rivers or lava lakes: the ground must be dry and above the water line
				if (h <= sea || !column.getBlock(h - 1).getFluidState().isEmpty() || !column.getBlock(h).getFluidState().isEmpty()) {
					return Optional.empty();
				}
				min = Math.min(min, h);
				max = Math.max(max, h);
				sum += h;
			}
		}
		if (max - min > MAX_SLOPE) {
			return Optional.empty();
		}
		BlockPos origin = new BlockPos(cx, Math.round(sum / 9.0F), cz);
		Direction facing = Direction.Plane.HORIZONTAL.getRandomDirection(context.random());
		Team team = Team.values()[context.random().nextInt(Team.values().length)];
		return Optional.of(new Structure.GenerationStub(origin, builder -> builder.addPiece(new OutpostPiece(origin, facing, team))));
	}

	@Override
	public StructureType<?> type() {
		return ModStructures.ENEMY_OUTPOST;
	}
}
