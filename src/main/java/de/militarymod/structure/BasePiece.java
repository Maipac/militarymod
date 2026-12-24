package de.militarymod.structure;

import de.militarymod.MilitaryMod;
import de.militarymod.team.Team;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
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

/** The whole military base as one structure piece; each chunk only places its own blocks, aircraft, tanks and soldiers. */
public class BasePiece extends StructurePiece {
	public static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, MilitaryMod.id("chests/military_base"));
	private final BlockPos origin;
	private final Direction facing;
	private final Team team;

	public BasePiece(BlockPos origin, Direction facing, Team team) {
		super(ModStructures.BASE_PIECE, 0, BaseBuilder.bounds(origin, facing));
		this.origin = origin;
		this.facing = facing;
		this.team = team;
	}

	public BasePiece(CompoundTag tag) {
		super(ModStructures.BASE_PIECE, tag);
		this.origin = BlockPos.of(tag.getLongOr("Origin", 0L));
		this.facing = Direction.from2DDataValue(tag.getIntOr("Facing", 0));
		Team saved = Team.byIndex(tag.getIntOr("Team", 0));
		this.team = saved == null ? Team.RED : saved;
	}

	/** The middle of the place, as it was planned. */
	public BlockPos origin() {
		return origin;
	}

	public Direction facing() {
		return facing;
	}

	/** The side the world gave it. */
	public Team team() {
		return team;
	}

	@Override
	protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
		tag.putLong("Origin", origin.asLong());
		tag.putInt("Facing", facing.get2DDataValue());
		tag.putInt("Team", team.ordinal());
	}

	@Override
	public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator, RandomSource random,
		BoundingBox chunkBB, ChunkPos chunkPos, BlockPos referencePos) {
		BaseBuilder.build(level, chunkBB, origin, facing, team);
		for (BaseBuilder.ChestSpot spot : BaseBuilder.chests(origin, facing)) {
			this.createChest(level, chunkBB, random, spot.pos(), LOOT,
				Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, spot.facing()));
		}
	}
}
