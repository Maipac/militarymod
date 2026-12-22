package de.militarymod.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * The one chunk that is being decorated. Builders draw whole buildings and streets in world coordinates; only what falls into
 * this chunk is placed, so every chunk can be built on its own.
 */
final class Canvas {
	final WorldGenLevel level;
	final int minX;
	final int minZ;
	final int maxX;
	final int maxZ;
	private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
	private static final BlockState AIR = Blocks.AIR.defaultBlockState();

	Canvas(WorldGenLevel level, int minX, int minZ) {
		this.level = level;
		this.minX = minX;
		this.minZ = minZ;
		this.maxX = minX + 15;
		this.maxZ = minZ + 15;
	}

	BoundingBox box() {
		return new BoundingBox(minX, level.getMinY() + 1, minZ, maxX, level.getMaxY(), maxZ);
	}

	boolean inside(int x, int z) {
		return x >= minX && x <= maxX && z >= minZ && z <= maxZ;
	}

	boolean touches(int x0, int z0, int x1, int z1) {
		return x1 >= minX && x0 <= maxX && z1 >= minZ && z0 <= maxZ;
	}

	void set(int x, int y, int z, BlockState state) {
		if (inside(x, z)) {
			level.setBlock(pos.set(x, y, z), state, 2);
		}
	}

	BlockState get(int x, int y, int z) {
		return inside(x, z) ? level.getBlockState(pos.set(x, y, z)) : AIR;
	}

	/** Both corners included, clipped to the chunk. */
	void fill(int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
		for (int x = Math.max(x0, minX); x <= Math.min(x1, maxX); x++) {
			for (int z = Math.max(z0, minZ); z <= Math.min(z1, maxZ); z++) {
				for (int y = y0; y <= y1; y++) {
					level.setBlock(pos.set(x, y, z), state, 2);
				}
			}
		}
	}

	/** A container with a loot table (chest, barrel); {@code seed} keeps the contents the same whichever chunk asks. */
	void loot(int x, int y, int z, BlockState state, ResourceKey<LootTable> table, long seed) {
		if (!inside(x, z)) {
			return;
		}
		BlockPos at = new BlockPos(x, y, z);
		level.setBlock(at, state, 2);
		RandomizableContainer.setBlockEntityLootTable(level, RandomSource.create(seed ^ at.asLong()), at, table);
	}

	/** A creature standing at (x, y, z), ready to be set up and added; null if the spot is not in this chunk. */
	<T extends Mob> T create(EntityType<T> type, int x, int y, int z, float yaw) {
		if (!inside(x, z)) {
			return null;
		}
		T mob = type.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
		if (mob == null) {
			return null;
		}
		mob.snapTo(x + 0.5, y, z + 0.5, yaw, 0.0F);
		mob.setYHeadRot(yaw);
		mob.setYBodyRot(yaw);
		return mob;
	}

	void add(Mob mob) {
		level.addFreshEntity(mob);
	}

	static float yaw(Direction direction) {
		return direction.toYRot();
	}
}
