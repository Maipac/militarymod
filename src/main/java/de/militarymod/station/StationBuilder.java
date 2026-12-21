package de.militarymod.station;

import de.militarymod.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Builds the inside of a space station out of ordinary blocks, and takes it down again. The station is one closed hall
 * (bedrock outside, concrete panels inside, a long window along the far wall that looks into the sky of the station
 * dimension), laid out like this ({@code x} across, {@code z} from the airlock to the windows):
 * <ul>
 * <li>airlock with two iron doors in the wall at {@code z = 0}: right-click one to go back down;</li>
 * <li>station core (a beacon on an iron pad) in the middle: right-click shows the hull, steel ingots repair it;</li>
 * <li>command deck at the windows with the satellite terminal;</li>
 * <li>crew quarters (five bunks and lockers) along the west wall, workshop and supply chests along the east wall,
 * a mess with a table in between.</li>
 * </ul>
 * Coordinates in here are relative to the inside corner of the hall ({@link SpaceStation#origin}).
 */
public final class StationBuilder {
	public static final int WIDTH = 29;
	public static final int HEIGHT = 6;
	public static final int LENGTH = 21;

	/** Where the iron doors of the airlock are (in the wall panel at z = -1). */
	public static final int DOOR_X1 = 13;
	public static final int DOOR_X2 = 15;
	/** The station core. */
	public static final int CORE_X = 14;
	public static final int CORE_Z = 10;
	/** The satellite terminal at the window wall. */
	public static final int TERMINAL_X = 14;
	public static final int TERMINAL_Z = LENGTH - 1;
	/** Where a person arrives: in front of the airlock, looking into the hall. */
	public static final Vec3 ENTRANCE = new Vec3(14.5, 0.0, 4.5);
	public static final float ENTRANCE_YAW = 0.0F;

	private static final BlockState AIR = Blocks.AIR.defaultBlockState();
	private static final BlockState FLOOR = Blocks.CONCRETE.pick(DyeColor.LIGHT_GRAY).defaultBlockState();
	private static final BlockState FLOOR_LINE = Blocks.CONCRETE.pick(DyeColor.GRAY).defaultBlockState();
	private static final BlockState RUNNER = Blocks.CONCRETE.pick(DyeColor.CYAN).defaultBlockState();
	private static final BlockState WALL = Blocks.CONCRETE.pick(DyeColor.WHITE).defaultBlockState();
	private static final BlockState TRIM = Blocks.CONCRETE.pick(DyeColor.GRAY).defaultBlockState();
	private static final BlockState CEILING = Blocks.CONCRETE.pick(DyeColor.WHITE).defaultBlockState();
	private static final BlockState LIGHT = Blocks.SEA_LANTERN.defaultBlockState();
	private static final BlockState BEDROCK = Blocks.BEDROCK.defaultBlockState();
	private static final int FLAGS = Block.UPDATE_CLIENTS;
	/** Taking the hall down must not set off the neighbours (beds, carpets and lanterns would drop as items). */
	private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS;

	private final ServerLevel level;
	private final BlockPos origin;

	private StationBuilder(ServerLevel level, BlockPos origin) {
		this.level = level;
		this.origin = origin;
	}

	/** Whether the hall of this station has been built (the core stands there). */
	public static boolean built(ServerLevel level, int id) {
		new StationBuilder(level, SpaceStation.origin(id)).load();
		return level.getBlockState(SpaceStation.origin(id).offset(CORE_X, 0, CORE_Z)).is(Blocks.BEACON);
	}

	public static void build(ServerLevel level, int id) {
		StationBuilder b = new StationBuilder(level, SpaceStation.origin(id));
		b.load();
		b.shell();
		b.airlock();
		b.core();
		b.commandDeck();
		b.quarters();
		b.workshop();
		b.mess();
		b.lights();
	}

	/** Takes the hall down (the station was destroyed). What lay in the chests is gone with it. */
	public static void clear(ServerLevel level, int id) {
		StationBuilder b = new StationBuilder(level, SpaceStation.origin(id));
		b.load();
		for (Entity e : level.getEntities((Entity) null, b.box(), x -> !(x instanceof Player))) {
			e.discard();
		}
		for (BlockPos p : BlockPos.betweenClosed(b.at(-2, -2, -2), b.at(WIDTH + 1, HEIGHT + 1, LENGTH + 2))) {
			level.setBlock(p, AIR, QUIET);
		}
	}

	/** Loads (and generates) every chunk of the hall so that blocks can be set and read. */
	private void load() {
		for (int cx = origin.getX() - 3 >> 4; cx <= origin.getX() + WIDTH + 3 >> 4; cx++) {
			for (int cz = origin.getZ() - 3 >> 4; cz <= origin.getZ() + LENGTH + 3 >> 4; cz++) {
				level.getChunk(cx, cz);
			}
		}
	}

	private AABB box() {
		BlockPos a = at(-2, -2, -2);
		BlockPos b = at(WIDTH + 2, HEIGHT + 2, LENGTH + 3);
		return new AABB(a.getX(), a.getY(), a.getZ(), b.getX(), b.getY(), b.getZ());
	}

	// ------------------------------------------------------------------ helpers

	private BlockPos at(int x, int y, int z) {
		return origin.offset(x, y, z);
	}

	private void set(int x, int y, int z, BlockState state) {
		level.setBlock(at(x, y, z), state, FLAGS);
	}

	private void box(int x1, int y1, int z1, int x2, int y2, int z2, BlockState state) {
		for (BlockPos p : BlockPos.betweenClosed(at(x1, y1, z1), at(x2, y2, z2))) {
			level.setBlock(p, state, FLAGS);
		}
	}

	private void faced(int x, int y, int z, BlockState state, Direction facing) {
		set(x, y, z, state.setValue(BlockStateProperties.HORIZONTAL_FACING, facing));
	}

	/** A bed whose foot is at (x, 0, z) and whose head lies one block further towards {@code facing}. */
	private void bed(int x, int z, Direction facing, DyeColor color) {
		BlockState foot = Blocks.BED.pick(color).defaultBlockState().setValue(BedBlock.FACING, facing).setValue(BedBlock.PART, BedPart.FOOT);
		BlockState head = Blocks.BED.pick(color).defaultBlockState().setValue(BedBlock.FACING, facing).setValue(BedBlock.PART, BedPart.HEAD);
		BlockPos footPos = at(x, 0, z);
		level.setBlock(footPos, foot, FLAGS);
		level.setBlock(footPos.relative(facing), head, FLAGS);
	}

	private void chest(int x, int z, Direction facing) {
		set(x, 0, z, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing));
	}

	private void chair(int x, int z, Direction towards) {
		set(x, 0, z, Blocks.QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING, towards).setValue(StairBlock.HALF, Half.BOTTOM));
	}

	// ------------------------------------------------------------------ the hall

	private void shell() {
		int w = WIDTH;
		int h = HEIGHT;
		int l = LENGTH;
		box(-2, -2, -2, w + 1, h + 1, l + 1, BEDROCK);
		box(-1, -1, -1, w, h, l, WALL);
		box(-1, -1, -1, w, -1, l, FLOOR);
		box(-1, h, -1, w, h, l, CEILING);
		box(0, 0, 0, w - 1, h - 1, l - 1, AIR);
		// panel lines in the floor, every four blocks
		for (int x = 0; x < w; x++) {
			for (int z = 0; z < l; z++) {
				if (x % 4 == 0 || z % 4 == 0) {
					set(x, -1, z, FLOOR_LINE);
				}
			}
		}
		// a dark band along the foot of the walls
		for (int x = -1; x <= w; x++) {
			set(x, 0, -1, TRIM);
			set(x, 0, l, TRIM);
		}
		for (int z = -1; z <= l; z++) {
			set(-1, 0, z, TRIM);
			set(w, 0, z, TRIM);
		}
		// a cyan runner from the airlock to the core and on to the windows
		for (int z = 0; z < l; z++) {
			set(CORE_X, -1, z, RUNNER);
			if (z % 4 == 0) {
				set(CORE_X - 1, -1, z, LIGHT);
				set(CORE_X + 1, -1, z, LIGHT);
			}
		}
		// the window: glass in the panel, invisible barrier behind it (nobody can break through into the void)
		BlockState glass = Blocks.GLASS.defaultBlockState();
		for (int x = 3; x <= w - 4; x++) {
			for (int y = 1; y <= h - 2; y++) {
				set(x, y, l, glass);
				set(x, y, l + 1, Blocks.BARRIER.defaultBlockState());
			}
		}
	}

	private void airlock() {
		// warning stripes on the floor in front of the doors
		for (int x = DOOR_X1 - 1; x <= DOOR_X2 + 1; x++) {
			for (int z = 0; z <= 1; z++) {
				set(x, -1, z, (x + z) % 2 == 0 ? Blocks.CONCRETE.pick(DyeColor.YELLOW).defaultBlockState() : Blocks.CONCRETE.pick(DyeColor.BLACK).defaultBlockState());
			}
		}
		for (int x : new int[] {DOOR_X1, DOOR_X2}) {
			BlockState door = Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH);
			set(x, 0, -1, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
			set(x, 1, -1, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
			// red lamp above each door
			set(x, 2, -1, Blocks.REDSTONE_LAMP.defaultBlockState().setValue(BlockStateProperties.LIT, true));
		}
		// frame
		for (int y = 0; y <= 2; y++) {
			set(DOOR_X1 - 1, y, -1, Blocks.CONCRETE.pick(DyeColor.BLACK).defaultBlockState());
			set(DOOR_X2 + 1, y, -1, Blocks.CONCRETE.pick(DyeColor.BLACK).defaultBlockState());
			set(CORE_X, y, -1, Blocks.CONCRETE.pick(DyeColor.BLACK).defaultBlockState());
		}
	}

	/** The core: a beacon on an iron pad, an end rod on each corner of the pad. */
	private void core() {
		for (int x = CORE_X - 1; x <= CORE_X + 1; x++) {
			for (int z = CORE_Z - 1; z <= CORE_Z + 1; z++) {
				set(x, -1, z, Blocks.IRON_BLOCK.defaultBlockState());
			}
		}
		set(CORE_X, 0, CORE_Z, Blocks.BEACON.defaultBlockState());
		for (int dx : new int[] {-1, 1}) {
			for (int dz : new int[] {-1, 1}) {
				set(CORE_X + dx, 0, CORE_Z + dz, Blocks.END_ROD.defaultBlockState());
			}
		}
	}

	/** Desks along the window wall, with panels above them, and the satellite terminal in the middle. */
	private void commandDeck() {
		int z = LENGTH - 1;
		for (int x = 3; x <= WIDTH - 4; x++) {
			set(x, 0, z, Blocks.CONCRETE.pick(DyeColor.BLACK).defaultBlockState());
			set(x, 1, z, Blocks.DAYLIGHT_DETECTOR.defaultBlockState());
		}
		// the terminal stands in front of the desk row
		set(TERMINAL_X, 0, TERMINAL_Z - 1, ModBlocks.SATELLITE_TERMINAL.defaultBlockState());
		set(TERMINAL_X, 0, TERMINAL_Z, Blocks.CONCRETE.pick(DyeColor.BLACK).defaultBlockState());
		set(TERMINAL_X, 1, TERMINAL_Z, Blocks.DAYLIGHT_DETECTOR.defaultBlockState());
		// two seats for the operators
		chair(TERMINAL_X - 1, TERMINAL_Z - 3, Direction.SOUTH);
		chair(TERMINAL_X + 1, TERMINAL_Z - 3, Direction.SOUTH);
	}

	/** Five bunks along the west wall with a locker between every two, lined up like in the ships. */
	private void quarters() {
		DyeColor[] colors = {DyeColor.BLUE, DyeColor.RED, DyeColor.GREEN, DyeColor.GRAY, DyeColor.CYAN};
		int z = 2;
		for (int i = 0; i < 5; i++) {
			bed(0, z, Direction.SOUTH, colors[i]);
			if (i < 4) {
				chest(0, z + 2, Direction.EAST);
			}
			z += 3;
		}
	}

	/** Galley and workshop along the east wall, three supply chests at the far end. */
	private void workshop() {
		int east = WIDTH - 1;
		set(east, 0, 2, Blocks.CRAFTING_TABLE.defaultBlockState());
		faced(east, 0, 3, Blocks.FURNACE.defaultBlockState(), Direction.WEST);
		faced(east, 0, 4, Blocks.FURNACE.defaultBlockState(), Direction.WEST);
		faced(east, 0, 5, Blocks.SMOKER.defaultBlockState(), Direction.WEST);
		faced(east, 0, 6, Blocks.BLAST_FURNACE.defaultBlockState(), Direction.WEST);
		faced(east, 0, 8, Blocks.ANVIL.defaultBlockState(), Direction.NORTH);
		set(east, 0, 9, Blocks.GRINDSTONE.defaultBlockState());
		set(east, 0, 10, Blocks.SMITHING_TABLE.defaultBlockState());
		set(east, 0, 11, Blocks.ENCHANTING_TABLE.defaultBlockState());
		faced(east, 0, 12, Blocks.ENDER_CHEST.defaultBlockState(), Direction.WEST);
		for (int z = 14; z <= 18; z += 2) {
			chest(east, z, Direction.WEST);
		}
	}

	/** A table with chairs on both sides, between the core and the east wall. */
	private void mess() {
		int tx = 21;
		for (int z = 5; z <= 8; z++) {
			set(tx, 0, z, Blocks.QUARTZ_PILLAR.defaultBlockState());
			set(tx, 1, z, Blocks.QUARTZ_SLAB.defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE, SlabType.BOTTOM));
			chair(tx - 1, z, Direction.EAST);
			chair(tx + 1, z, Direction.WEST);
		}
		for (int z : new int[] {5, 8}) {
			set(tx, HEIGHT - 1, z, Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true));
		}
	}

	/** A grid of sea lanterns in the ceiling, so that the hall is bright everywhere. */
	private void lights() {
		for (int x = 2; x < WIDTH - 1; x += 4) {
			for (int z = 2; z < LENGTH - 1; z += 4) {
				set(x, HEIGHT, z, LIGHT);
			}
		}
	}

	/** Blocks that must not be broken by hand (doors, core, terminal, window, shell). */
	public static boolean protectedBlock(BlockState state) {
		return state.is(Blocks.IRON_DOOR) || state.is(Blocks.BEACON) || state.is(ModBlocks.SATELLITE_TERMINAL)
			|| state.is(Blocks.GLASS) || state.is(Blocks.BEDROCK) || state.is(Blocks.BARRIER);
	}

	/** Puts the airlock back when its doors were blown up: the way down must always exist. */
	public static void restoreExit(ServerLevel level, int id) {
		new StationBuilder(level, SpaceStation.origin(id)).airlock();
	}

	/** Used by tests and the admin command: the blocks of the hall that count as "the exit" are still there. */
	public static boolean hasExit(ServerLevel level, int id) {
		BlockPos o = SpaceStation.origin(id);
		return level.getBlockState(o.offset(DOOR_X1, 0, -1)).is(Blocks.IRON_DOOR) || level.getBlockState(o.offset(DOOR_X2, 0, -1)).is(Blocks.IRON_DOOR);
	}

	/** Players of this list are inside the hall (a quick check in blocks around the inside). */
	public static boolean inside(BlockPos origin, BlockPos pos) {
		return pos.getX() >= origin.getX() - 1 && pos.getX() <= origin.getX() + WIDTH && pos.getY() >= origin.getY() - 1
			&& pos.getY() <= origin.getY() + HEIGHT && pos.getZ() >= origin.getZ() - 1 && pos.getZ() <= origin.getZ() + LENGTH;
	}

}
