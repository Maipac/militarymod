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
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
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
import org.jspecify.annotations.Nullable;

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
	/** Taking a room down must not set off the neighbours: beds, carpets and lanterns would drop as items into the void. */
	private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

	private final ServerLevel level;
	private final BlockPos origin;
	private final Size size;

	private ShipInteriorBuilder(ServerLevel level, BlockPos origin, Size size) {
		this.level = level;
		this.origin = origin;
		this.size = size;
	}

	/**
	 * Which layout of the room a type gets when it is built now. Layouts are counted per type: the carrier's room was a
	 * big 27 x 59 block hall (layout 1) and is now a compact 20 x 20 base with a boat dock (layout 2); destroyer and
	 * cruiser are still on layout 1.
	 */
	public static int layout(ShipEntity.Type type) {
		return type == ShipEntity.Type.CARRIER ? 2 : 1;
	}

	/** Whether the room of this layout has the boat dock. */
	public static boolean hasDock(ShipEntity.Type type, int layout) {
		return type == ShipEntity.Type.CARRIER && layout >= 2;
	}

	public static Size size(ShipEntity.Type type, int layout) {
		return switch (type) {
			case DESTROYER -> new Size(11, 4, 23);
			case CRUISER -> new Size(13, 4, 29);
			case CARRIER -> layout >= 2 ? new Size(20, 4, 20) : new Size(27, 5, 59);
		};
	}

	/** Where a player arrives, in the room's own coordinates. */
	public static Vec3 entrance(ShipEntity.Type type, int layout) {
		Size s = size(type, layout);
		return new Vec3(s.width() / 2.0 + 0.5, 0.0, 1.5);
	}

	// ------------------------------------------------------------------ the dock of the carrier base

	/** The pool of the dock: x 14 ... 18, z 12 ... 16 (one block deep), ringed by a pier. */
	private static final int POOL_X1 = 14;
	private static final int POOL_X2 = 18;
	private static final int POOL_Z1 = 12;
	private static final int POOL_Z2 = 16;

	/** Where the boat lies in the pool, relative to the room's inside corner. */
	public static Vec3 dockBoatPos() {
		return new Vec3((POOL_X1 + POOL_X2) / 2.0 + 0.5, -0.2, (POOL_Z1 + POOL_Z2) / 2.0 + 0.5);
	}

	/** Where people who dock their boat arrive: on the pier, three places in a row, looking at the pool. */
	public static Vec3 dockStand(int index) {
		return new Vec3(12.5, 0.0, 13.5 + Math.floorMod(index, 3));
	}

	/** Looking from the pier into the pool (east). */
	public static final float DOCK_YAW = -90.0F;

	/** A box around the pool (and its pier), for finding the boat that lies in it. */
	public static AABB dockBox(int plotId) {
		BlockPos o = ShipInteriors.origin(plotId);
		return new AABB(o.getX() + POOL_X1 - 1.0, o.getY() - 2.0, o.getZ() + POOL_Z1 - 1.0, o.getX() + POOL_X2 + 2.0, o.getY() + 3.0, o.getZ() + POOL_Z2 + 2.0);
	}

	/** The boats that lie in the dock of this plot right now (as far as their chunk has its entities loaded). */
	public static List<AbstractBoat> dockedBoats(ServerLevel level, int plotId) {
		List<AbstractBoat> boats = new ArrayList<>();
		for (AbstractBoat boat : level.getEntitiesOfClass(AbstractBoat.class, dockBox(plotId))) {
			if (boat.isAlive()) {
				boats.add(boat);
			}
		}
		return boats;
	}

	/** Whether the entities of the chunk of the pool are loaded, so that {@link #dockedBoats} can be trusted. */
	public static boolean dockLoaded(ServerLevel level, int plotId) {
		BlockPos o = ShipInteriors.origin(plotId);
		return level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.pack(o.getX() + POOL_X1 >> 4, o.getZ() + POOL_Z1 >> 4))
			&& level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.pack(o.getX() + POOL_X2 >> 4, o.getZ() + POOL_Z2 >> 4));
	}

	/** Builds the whole room (shell, furniture, lights) for the plot. */
	public static void build(ServerLevel level, int plotId, ShipEntity.Type type) {
		int layout = layout(type);
		Size size = size(type, layout);
		ShipInteriorBuilder b = new ShipInteriorBuilder(level, ShipInteriors.origin(plotId), size);
		b.load();
		b.shell();
		switch (type) {
			case DESTROYER -> b.crewDeck(3, 5, 2);
			case CRUISER -> b.crewDeck(4, 6, 3);
			case CARRIER -> b.carrierBase();
		}
		b.ceilingLights();
	}

	/**
	 * An old room (an older layout) is taken down and the current one is built in its place; what was stored in the
	 * old room is put into the chests of the new one, whatever does not fit lies on the floor at the entrance.
	 */
	public static void rebuild(ServerLevel level, int plotId, ShipEntity.Type type, int oldLayout) {
		List<ItemStack> loot = clear(level, plotId, type, oldLayout);
		build(level, plotId, type);
		ShipInteriorBuilder b = new ShipInteriorBuilder(level, ShipInteriors.origin(plotId), size(type, layout(type)));
		List<ItemStack> rest = b.stock(loot);
		Vec3 in = entrance(type, layout(type));
		BlockPos at = b.at(0, 0, 0);
		for (ItemStack stack : rest) {
			ItemEntity item = new ItemEntity(level, at.getX() + in.x, at.getY() + 0.5, at.getZ() + in.z + 1.0, stack);
			level.addFreshEntity(item);
		}
	}

	/** Takes the room down: returns everything that was stored in it, then removes all blocks, items and boats. */
	public static List<ItemStack> clear(ServerLevel level, int plotId, ShipEntity.Type type, int layout) {
		Size size = size(type, layout);
		ShipInteriorBuilder b = new ShipInteriorBuilder(level, ShipInteriors.origin(plotId), size);
		b.load();
		List<ItemStack> loot = new ArrayList<>();
		AABB box = b.shellBox();
		for (BlockPos pos : BlockPos.betweenClosed(b.at(-2, -2, -2), b.at(size.width() + 1, size.height() + 1, size.length() + 1))) {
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
		for (Entity e : level.getEntities((Entity) null, box, x -> x instanceof ItemEntity || x instanceof AbstractBoat)) {
			if (e instanceof ItemEntity item) {
				loot.add(item.getItem().copy());
			} else {
				// the boat of the dock is only the picture of the boat that is stored with the plot
				e.ejectPassengers();
			}
			e.discard();
		}
		for (BlockPos p : BlockPos.betweenClosed(b.at(-2, -2, -2), b.at(size.width() + 1, size.height() + 1, size.length() + 1))) {
			level.setBlock(p, AIR, QUIET);
		}
		return loot;
	}

	/** Loads every chunk of the room of this plot (for entities and blocks that are about to be put there). */
	public static void load(ServerLevel level, int plotId, ShipEntity.Type type, int layout) {
		new ShipInteriorBuilder(level, ShipInteriors.origin(plotId), size(type, layout)).load();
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
	 * The mini base of the carrier, 20 x 20: bunks along both side walls with a locker between every two beds, a mess
	 * with a galley on the west side, the workshop and the supply chests at the south wall, and the boat dock on the
	 * east side. A red runner leads from the entrance through the middle.
	 */
	private void carrierBase() {
		int east = size.width() - 1;
		DyeColor[] colors = {DyeColor.BLUE, DyeColor.RED, DyeColor.GREEN, DyeColor.GRAY};
		// the runner from the entrance
		for (int z = 1; z <= 17; z++) {
			set(9, 0, z, Blocks.CARPET.pick(DyeColor.RED).defaultBlockState());
			set(10, 0, z, Blocks.CARPET.pick(DyeColor.RED).defaultBlockState());
		}
		// 1. the bunks (z 2 ... 9): three beds on each side, a locker between them, a rug at the foot of every bed
		for (int i = 0; i < 3; i++) {
			int z = 2 + i * 3;
			bed(0, z, Direction.SOUTH, colors[i % colors.length]);
			bed(east, z, Direction.SOUTH, colors[(i + 2) % colors.length]);
			set(1, 0, z, Blocks.CARPET.pick(colors[i % colors.length]).defaultBlockState());
			set(1, 0, z + 1, Blocks.CARPET.pick(colors[i % colors.length]).defaultBlockState());
			set(east - 1, 0, z, Blocks.CARPET.pick(colors[(i + 2) % colors.length]).defaultBlockState());
			set(east - 1, 0, z + 1, Blocks.CARPET.pick(colors[(i + 2) % colors.length]).defaultBlockState());
			if (i < 2) {
				chest(0, z + 2, Direction.EAST);
				chest(east, z + 2, Direction.WEST);
			}
		}
		// 2. the mess (z 12 ... 15) with the galley along the west wall
		table(4, 12, 15);
		for (int z = 12; z <= 15; z++) {
			chair(3, z, Direction.EAST);
			chair(5, z, Direction.WEST);
		}
		hangingLamp(4, size.height() - 1, 12);
		hangingLamp(4, size.height() - 1, 15);
		set(0, 0, 12, Blocks.CRAFTING_TABLE.defaultBlockState());
		faced(0, 0, 13, Blocks.FURNACE.defaultBlockState(), Direction.EAST);
		faced(0, 0, 14, Blocks.FURNACE.defaultBlockState(), Direction.EAST);
		faced(0, 0, 15, Blocks.SMOKER.defaultBlockState(), Direction.EAST);
		barrel(0, 16, Direction.EAST);
		barrel(0, 17, Direction.EAST);
		// 3. the workshop and the supply chests along the south wall
		int sz = size.length() - 1;
		faced(2, 0, sz, Blocks.ANVIL.defaultBlockState(), Direction.EAST);
		set(3, 0, sz, Blocks.GRINDSTONE.defaultBlockState());
		set(4, 0, sz, Blocks.SMITHING_TABLE.defaultBlockState());
		set(5, 0, sz, Blocks.ENCHANTING_TABLE.defaultBlockState());
		faced(6, 0, sz, Blocks.ENDER_CHEST.defaultBlockState(), Direction.NORTH);
		for (int x = 8; x <= 11; x++) {
			chest(x, sz, Direction.NORTH);
		}
		// 4. the dock: a pool one block deep in the floor, ringed by a pier of dark oak planks with a lamp post at every corner
		for (int x = POOL_X1 - 1; x <= POOL_X2 + 1; x++) {
			for (int z = POOL_Z1 - 1; z <= POOL_Z2 + 1; z++) {
				boolean pool = x >= POOL_X1 && x <= POOL_X2 && z >= POOL_Z1 && z <= POOL_Z2;
				set(x, -1, z, pool ? Blocks.WATER.defaultBlockState() : Blocks.DARK_OAK_PLANKS.defaultBlockState());
			}
		}
		for (int x : new int[] {POOL_X1 - 1, POOL_X2 + 1}) {
			for (int z : new int[] {POOL_Z1 - 1, POOL_Z2 + 1}) {
				set(x, 0, z, Blocks.SPRUCE_FENCE.defaultBlockState());
				set(x, 1, z, Blocks.LANTERN.defaultBlockState());
			}
		}
	}

	/** Puts the items into the chests of the room, as far as they fit; returns what is left. */
	private List<ItemStack> stock(List<ItemStack> items) {
		List<Container> chests = new ArrayList<>();
		for (BlockPos pos : BlockPos.betweenClosed(at(0, 0, 0), at(size.width() - 1, 0, size.length() - 1))) {
			if (level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest) {
				chests.add(chest);
			}
		}
		List<ItemStack> rest = new ArrayList<>();
		for (ItemStack stack : items) {
			ItemStack left = stack.copy();
			for (Container chest : chests) {
				for (int i = 0; i < chest.getContainerSize() && !left.isEmpty(); i++) {
					ItemStack in = chest.getItem(i);
					if (in.isEmpty()) {
						chest.setItem(i, left.split(Math.min(left.getCount(), left.getMaxStackSize())));
					} else if (ItemStack.isSameItemSameComponents(in, left) && in.getCount() < in.getMaxStackSize()) {
						int moved = Math.min(left.getCount(), in.getMaxStackSize() - in.getCount());
						in.grow(moved);
						left.shrink(moved);
					}
				}
				if (left.isEmpty()) {
					break;
				}
			}
			if (!left.isEmpty()) {
				rest.add(left);
			}
		}
		return rest;
	}
}
