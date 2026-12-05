package de.militarymod.structure;

import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/** Aircraft carrier at anchor in deep oceans. */
public class AircraftCarrierStructure extends Structure {
	public static final MapCodec<AircraftCarrierStructure> CODEC = simpleCodec(AircraftCarrierStructure::new);

	public AircraftCarrierStructure(Structure.StructureSettings settings) {
		super(settings);
	}

	@Override
	public Optional<Structure.GenerationStub> findGenerationPoint(Structure.GenerationContext context) {
		int x = context.chunkPos().getBlockX(8);
		int z = context.chunkPos().getBlockZ(8);
		int sea = context.chunkGenerator().getSeaLevel();
		Direction facing = Direction.Plane.HORIZONTAL.getRandomDirection(context.random());
		BlockPos origin = new BlockPos(x, sea, z);
		// the whole hull must float in water at least 9 blocks deep
		for (int f = CarrierBuilder.STERN; f <= CarrierBuilder.BOW; f += 16) {
			for (int r = -CarrierBuilder.HALF_WIDTH; r <= CarrierBuilder.HALF_WIDTH; r += CarrierBuilder.HALF_WIDTH) {
				BlockPos p = CarrierBuilder.local(origin, facing, f, 0, r);
				int floor = context.chunkGenerator().getFirstOccupiedHeight(p.getX(), p.getZ(), Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
				if (floor > sea + CarrierBuilder.KEEL - 3) {
					return Optional.empty();
				}
			}
		}
		return Optional.of(new Structure.GenerationStub(origin, builder -> builder.addPiece(new CarrierPiece(origin, facing))));
	}

	@Override
	public StructureType<?> type() {
		return ModStructures.AIRCRAFT_CARRIER;
	}
}
