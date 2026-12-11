package de.militarymod.ship;

import de.militarymod.entity.ShipEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Builds the room below the deck of a ship out of ordinary blocks, and takes it down again. The room is a closed
 * box: bedrock on the outside, wall panels inside, so nobody can dig into the void. Coordinates in here are relative
 * to the inside corner ({@link ShipInteriors#origin}); {@code x} runs across the room, {@code z} along it, the entrance
 * is at {@code z = 0}.
 */
public final class ShipInteriorBuilder {
	/** The room of a ship type: width (x), height (y) and length (z) of the free space inside. */
	public record Size(int width, int height, int length) {}

	private static final BlockState AIR = Blocks.AIR.defaultBlockState();
	private static final BlockState FLOOR = Blocks.OAK_PLANKS.defaultBlockState();
	private static final BlockState WALL = Blocks.CONCRETE.pick(DyeColor.LIGHT_GRAY).defaultBlockState();
	private static final BlockState TRIM = Blocks.CONCRETE.pick(DyeColor.GRAY).defaultBlockState();
	private static final BlockState LIGHT = Blocks.SEA_LANTERN.defaultBlockState();
	private static final int FLAGS = Block.UPDATE_CLIENTS;

	private final ServerLevel level;
	private final BlockPos origin;
	private final Size size;

	private ShipInteriorBuilder(ServerLevel level, BlockPos origin, Size size) {
		this.level = level;
		this.origin = origin;
		this.size = size;
	}

	public static Size size(ShipEntity.Type type) {
		return switch (type) {
			case DESTROYER -> new Size(11, 4, 23);
			case CRUISER -> new Size(13, 4, 29);
			case CARRIER -> new Size(27, 5, 59);
		};
	}

	/** Where a player arrives, in the room's own coordinates. */
	public static Vec3 entrance(ShipEntity.Type type) {
		Size s = size(type);
		return new Vec3(s.width() / 2.0 + 0.5, 0.0, 1.5);
	}

	/** Builds the whole room (shell, furniture, lights) for the plot. */
	public static void build(ServerLevel level, int plotId, ShipEntity.Type type) {
		Size size = size(type);
		ShipInteriorBuilder b = new ShipInteriorBuilder(level, ShipInteriors.origin(plotId), size);
		b.load();
		b.shell();
		switch (type) {
			case DESTROYER -> b.crewDeck(3, 5, 2);
			case CRUISER -> b.crewDeck(4, 6, 3);
			case CARRIER -> b.carrierDecks();
		}
		b.ceilingLights();
	}

	/** Takes the room down: returns everything that was stored in it, then removes all blocks and items. */
	public static List<ItemStack> clear(ServerLevel level, int plotId, ShipEntity.Type type) {
		ShipInteriorBuilder b = new ShipInteriorBuilder(level, ShipInteriors.origin(plotId), size(type));
		b.load();
		List<ItemStack> loot = new ArrayList<>();
		AABB box = b.shellBox();
		for (BlockPos pos : BlockPos.betweenClosed(b.at(-2, -2, -2), b.at(size(type).width() + 1, size(type).height() + 1, size(type).length() + 1))) {
			BlockEntity entity = level.getBlockEntity(pos);
			if (entity instanceof Container container) {
				for (int i = 0; i < container.getContainerSize(); i++) {
					ItemStack stack = container.removeItemNoUpdate(i);
					if (!stack.isEmpty()) {
						loot.add(stack);
					}
				}
			}
		}
		for (Entity e : level.getEntities((Entity) null, box, x -> x instanceof ItemEntity)) {
			loot.add(((ItemEntity) e).getItem().copy());
			e.discard();
		}
		b.box(-2, -2, -2, size(type).width() + 1, size(type).height() + 1, size(type).length() + 1, AIR);
		return loot;
	}

	/** Loads (and generates) every chunk of the room, so that blocks can be set and read. */
	private void load() {
		int minX = origin.getX() - 3 >> 4;
		int maxX = origin.getX() + size.width() + 3 >> 4;
		int minZ = origin.getZ() - 3 >> 4;
		int maxZ = origin.getZ() + size.length() + 3 >> 4;
		for (int cx = minX; cx <= maxX; cx++) {
			for (int cz = minZ; cz <= maxZ; cz++) {
				level.getChunk(cx, cz);
			}
		}
	}

	private AABB shellBox() {
		return new AABB(at(-2, -2, -2).getX(), at(-2, -2, -2).getY(), at(-2, -2, -2).getZ(),
			at(size.width() + 2, size.height() + 2, size.length() + 2).getX(), at(size.width() + 2, size.height() + 2, size.length() + 2).getY(),
			at(size.width() + 2, size.height() + 2, size.length() + 2).getZ());
	}

	private BlockPos at(int x, int y, int z) {
		return origin.offset(x, y, z);
	}

	// ------------------------------------------------------------------ helpers

	private void set(int x, int y, int z, BlockState state) {
		level.setBlock(at(x, y, z), state, FLAGS);
	}

	private void box(int x1, int y1, int z1, int x2, int y2, int z2, BlockState state) {
		for (BlockPos p : BlockPos.betweenClosed(at(x1, y1, z1), at(x2, y2, z2))) {
			level.setBlock(p, state, FLAGS);
		}
	}

	private void shell() {
		int w = size.width();
		int h = size.height();
		int l = size.length();
		box(-2, -2, -2, w + 1, h + 1, l + 1, Blocks.BEDROCK.defaultBlockState());
		// panels
		box(-1, -1, -1, w, h, l, WALL);
		box(-1, -1, -1, w, -1, l, FLOOR);
		box(-1, h, -1, w, h, l, TRIM);
		box(0, 0, 0, w - 1, h - 1, l - 1, AIR);
		// a dark band along the foot of the walls
		for (int x = -1; x <= w; x++) {
			set(x, 0, -1, TRIM);
			set(x, 0, l, TRIM);
		}
		for (int z = -1; z <= l; z++) {
			set(-1, 0, z, TRIM);
			set(w, 0, z, TRIM);
		}
	}

	/** A grid of sea lanterns in the ceiling (every four blocks), so that the room is bright and no dark corner lets monsters spawn. */
	private void ceilingLights() {
		int w = size.width();
		int l = size.length();
		int h = size.height();
		for (int x = w / 2 % 4; x < w; x += 4) {
			for (int z = 2; z < l - 1; z += 4) {
				if (x >= 1 && x <= w - 2) {
					set(x, h, z, LIGHT);
				}
			}
		}
	}

	/** A bed whose foot is at (x, y, z) and whose head lies one block further towards {@code facing}. */
	private void bed(int x, int z, Direction facing, DyeColor color) {
		BlockState foot = bedBlock(color).setValue(BedBlock.FACING, facing).setValue(BedBlock.PART, BedPart.FOOT);
		BlockState head = bedBlock(color).setValue(BedBlock.FACING, facing).setValue(BedBlock.PART, BedPart.HEAD);
		BlockPos footPos = at(x, 0, z);
		level.setBlock(footPos, foot, FLAGS);
		level.setBlock(footPos.relative(facing), head, FLAGS);
	}

	private static BlockState bedBlock(DyeColor color) {
		return Blocks.BED.pick(color).defaultBlockState();
	}

	private void chest(int x, int z, Direction facing) {
		set(x, 0, z, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing));
	}

	private void faced(int x, int y, int z, BlockState state, Direction facing) {
		set(x, y, z, state.setValue(BlockStateProperties.HORIZONTAL_FACING, facing));
	}

	private void barrel(int x, int z, Direction facing) {
		set(x, 0, z, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, facing));
	}

	/** A chair: a stair block whose back is turned away from {@code towards}. */
	private void chair(int x, int z, Direction towards) {
		set(x, 0, z, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, towards).setValue(StairBlock.HALF, Half.BOTTOM));
	}

	/** A table: slab on fence posts along z. */
	private void table(int x, int z1, int z2) {
		for (int z = z1; z <= z2; z++) {
			set(x, 0, z, Blocks.SPRUCE_FENCE.defaultBlockState());
			set(x, 1, z, Blocks.SPRUCE_SLAB.defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE, SlabType.BOTTOM));
		}
	}

	private void hangingLamp(int x, int y, int z) {
		set(x, y, z, Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true));
	}

	// ------------------------------------------------------------------ the rooms

	/**
	 * The crew deck of a destroyer or cruiser: bunks along both walls with a locker between every two beds, a mess
	 * with a table and a galley, and the workshop with the supply chests.
	 */
	private void crewDeck(int bedsPerSide, int tableLength, int workshopChests) {
		int w = size.width();
		int east = w - 1;
		DyeColor[] colors = {DyeColor.BLUE, DyeColor.RED, DyeColor.GREEN, DyeColor.GRAY};
		int z = 2;
		for (int i = 0; i < bedsPerSide; i++) {
			bed(0, z, Direction.SOUTH, colors[i % colors.length]);
			bed(east, z, Direction.SOUTH, colors[(i + 1) % colors.length]);
			if (i < bedsPerSide - 1) {
				chest(0, z + 2, Direction.EAST);
				chest(east, z + 2, Direction.WEST);
			}
			z += 3;
		}
		// the mess
		int messStart = z + 1;
		int table = w / 2;
		table(table, messStart, messStart + tableLength - 1);
		for (int tz = messStart; tz < messStart + tableLength; tz++) {
			chair(table - 1, tz, Direction.EAST);
			chair(table + 1, tz, Direction.WEST);
		}
		hangingLamp(table, size.height() - 1, messStart + 1);
		hangingLamp(table, size.height() - 1, messStart + tableLength - 2);
		// the galley along the west wall
		int g = messStart;
		set(0, 0, g, Blocks.CRAFTING_TABLE.defaultBlockState());
		faced(0, 0, g + 1, Blocks.FURNACE.defaultBlockState(), Direction.EAST);
		faced(0, 0, g + 2, Blocks.FURNACE.defaultBlockState(), Direction.EAST);
		faced(0, 0, g + 3, Blocks.SMOKER.defaultBlockState(), Direction.EAST);
		barrel(0, g + 4, Direction.EAST);
		barrel(0, g + 5, Direction.EAST);
		set(east, 0, g, Blocks.BLAST_FURNACE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST));
		set(east, 0, g + 1, Blocks.CAULDRON.defaultBlockState());
		set(east, 0, g + 2, Blocks.BREWING_STAND.defaultBlockState());
		// the workshop and the supply chests at the stern end
		int wz = messStart + tableLength + 1;
		for (int i = 0; i < workshopChests; i++) {
			chest(0, wz + i * 2, Direction.EAST);
			chest(east, wz + i * 2, Direction.WEST);
		}
		int cz = size.length() - 2;
		faced(table - 2, 0, cz, Blocks.ANVIL.defaultBlockState(), Direction.EAST);
		set(table - 1, 0, cz, Blocks.GRINDSTONE.defaultBlockState());
		set(table, 0, cz, Blocks.SMITHING_TABLE.defaultBlockState());
		set(table + 1, 0, cz, Blocks.ENCHANTING_TABLE.defaultBlockState());
		faced(table + 2, 0, cz, Blocks.ENDER_CHEST.defaultBlockState(), Direction.WEST);
	}

	/**
	 * The big carrier: crew quarters, a mess, the workshop with the supply chests, and the aircraft hall at the stern
	 * end, divided by walls with wide doorways.
	 */
	private void carrierDecks() {
		int w = size.width();
		int h = size.height();
		int l = size.length();
		int east = w - 1;
		int mid = w / 2;
		DyeColor[] colors = {DyeColor.BLUE, DyeColor.RED, DyeColor.GREEN, DyeColor.GRAY};
		// 1. quarters (z 2 ... 15): two rows of beds along each wall
		int z = 2;
		for (int i = 0; i < 5; i++) {
			bed(0, z, Direction.SOUTH, colors[i % colors.length]);
			bed(1, z, Direction.SOUTH, colors[(i + 1) % colors.length]);
			bed(east, z, Direction.SOUTH, colors[(i + 2) % colors.length]);
			bed(east - 1, z, Direction.SOUTH, colors[(i + 3) % colors.length]);
			if (i < 4) {
				chest(0, z + 2, Direction.EAST);
				chest(east, z + 2, Direction.WEST);
			}
			z += 3;
		}
		partition(17);
		// 2. mess and galley (z 18 ... 29)
		table(mid - 4, 20, 27);
		table(mid + 4, 20, 27);
		for (int tz = 20; tz <= 27; tz++) {
			chair(mid - 5, tz, Direction.EAST);
			chair(mid - 3, tz, Direction.WEST);
			chair(mid + 3, tz, Direction.EAST);
			chair(mid + 5, tz, Direction.WEST);
		}
		set(0, 0, 19, Blocks.CRAFTING_TABLE.defaultBlockState());
		for (int i = 0; i < 4; i++) {
			faced(0, 0, 20 + i, Blocks.FURNACE.defaultBlockState(), Direction.EAST);
			faced(east, 0, 20 + i, Blocks.SMOKER.defaultBlockState(), Direction.WEST);
		}
		for (int i = 0; i < 3; i++) {
			barrel(0, 25 + i, Direction.EAST);
			barrel(east, 25 + i, Direction.WEST);
		}
		hangingLamp(mid - 4, h - 1, 22);
		hangingLamp(mid + 4, h - 1, 22);
		hangingLamp(mid - 4, h - 1, 26);
		hangingLamp(mid + 4, h - 1, 26);
		partition(30);
		// 3. workshop and supply chests (z 31 ... 45)
		for (int i = 0; i < 6; i++) {
			chest(0, 32 + i * 2, Direction.EAST);
			chest(east, 32 + i * 2, Direction.WEST);
		}
		for (int i = 0; i < 3; i++) {
			faced(mid - 4 + i * 4, 0, 38, Blocks.ANVIL.defaultBlockState(), Direction.EAST);
		}
		set(mid - 4, 0, 34, Blocks.GRINDSTONE.defaultBlockState());
		set(mid - 2, 0, 34, Blocks.SMITHING_TABLE.defaultBlockState());
		set(mid, 0, 34, Blocks.ENCHANTING_TABLE.defaultBlockState());
		set(mid + 2, 0, 34, Blocks.FURNACE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
		set(mid + 4, 0, 34, Blocks.BLAST_FURNACE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
		faced(mid, 0, 44, Blocks.ENDER_CHEST.defaultBlockState(), Direction.SOUTH);
		partition(46);
		// 4. the aircraft hall (z 47 ... 58): yellow lane lines on the floor, ammunition barrels along the walls
		for (int x = 3; x < w - 3; x += 5) {
			for (int zz = 48; zz < l - 1; zz++) {
				set(x, -1, zz, Blocks.CONCRETE.pick(DyeColor.YELLOW).defaultBlockState());
			}
		}
		for (int zz = 48; zz < l - 1; zz += 2) {
			barrel(0, zz, Direction.EAST);
			barrel(east, zz, Direction.WEST);
		}
		for (int x = 2; x < w - 2; x += 4) {
			chest(x, l - 1, Direction.NORTH);
		}
	}

	/** A cross wall at z with a doorway three blocks wide in the middle. */
	private void partition(int z) {
		int w = size.width();
		int h = size.height();
		for (int x = 0; x < w; x++) {
			for (int y = 0; y < h; y++) {
				boolean door = Math.abs(x - w / 2) <= 1 && y < 3;
				set(x, y, z, door ? AIR : WALL);
			}
		}
	}
}
