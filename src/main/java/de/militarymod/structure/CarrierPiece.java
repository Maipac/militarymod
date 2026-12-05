package de.militarymod.structure;

import de.militarymod.MilitaryMod;
import de.militarymod.entity.FighterJetEntity;
import de.militarymod.entity.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.LootTable;

/** The whole carrier as one structure piece; each chunk only places its own blocks. */
public class CarrierPiece extends StructurePiece {
	public static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, MilitaryMod.id("chests/aircraft_carrier"));
	private final BlockPos origin;
	private final Direction facing;

	public CarrierPiece(BlockPos origin, Direction facing) {
		super(ModStructures.CARRIER_PIECE, 0, CarrierBuilder.bounds(origin, facing));
		this.origin = origin;
		this.facing = facing;
	}

	public CarrierPiece(CompoundTag tag) {
		super(ModStructures.CARRIER_PIECE, tag);
		this.origin = BlockPos.of(tag.getLongOr("Origin", 0L));
		this.facing = Direction.from2DDataValue(tag.getIntOr("Facing", 0));
	}

	@Override
	protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
		tag.putLong("Origin", origin.asLong());
		tag.putInt("Facing", facing.get2DDataValue());
	}

	@Override
	public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator, RandomSource random,
		BoundingBox chunkBB, ChunkPos chunkPos, BlockPos referencePos) {
		CarrierBuilder.build(origin, facing, (pos, state) -> {
			if (chunkBB.isInside(pos)) {
				level.setBlock(pos, state, 2);
			}
		});
		BlockPos chest = CarrierBuilder.local(origin, facing, CarrierBuilder.STERN + 4, 2, 5);
		this.createChest(level, chunkBB, random, chest, LOOT,
			Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing.getCounterClockWise()));
		BlockPos jetPos = CarrierBuilder.local(origin, facing, -24, CarrierBuilder.DECK + 1, -3);
		if (chunkBB.isInside(jetPos)) {
			FighterJetEntity jet = ModEntities.FIGHTER_JET.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
			if (jet != null) {
				float yaw = facing.toYRot();
				jet.snapTo(jetPos.getX() + 0.5, jetPos.getY(), jetPos.getZ() + 0.5, yaw, 0.0F);
				jet.setYBodyRot(yaw);
				jet.setYHeadRot(yaw);
				level.addFreshEntity(jet);
			}
		}
	}
}
