package de.militarymod.structure;

import de.militarymod.MilitaryMod;
import de.militarymod.block.AirDefenseBlockEntity;
import de.militarymod.block.CramBlockEntity;
import de.militarymod.block.LandmineBlock;
import de.militarymod.block.LongRadarBlock;
import de.militarymod.block.LongRadarBlockEntity;
import de.militarymod.block.ModBlocks;
import de.militarymod.block.SamSiteBlockEntity;
import de.militarymod.entity.GeneralEntity;
import de.militarymod.entity.ModEntities;
import de.militarymod.entity.SoldierEntity;
import de.militarymod.entity.TankEntity;
import de.militarymod.team.Team;
import de.militarymod.world.Site;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * A stronghold of the enemy, the hardest place of the Militärwelt: a minefield, a high wall with one gate and watchtowers,
 * a yard with barracks, tanks and heavy air defence, and in the middle the keep with the war room of the general (see
 * {@link GeneralEntity}), his officers above and a vault behind him. The keep has a core of obsidian, so that bombs do not
 * simply open it. The gate looks towards {@code +r}.
 */
public final class StrongholdBuilder {
	private static final ResourceKey<LootTable> VAULT = ResourceKey.create(Registries.LOOT_TABLE,
		MilitaryMod.id("chests/stronghold_vault"));

	/** The outer wall, two blocks thick, the outer face at this distance from the middle. */
	private static final int WALL = Site.STRONGHOLD_WALL;
	/** The keep: half its width, its back and its front (outer faces). */
	private static final int KEEP = 16;
	private static final int KEEP_BACK = -36;
	private static final int KEEP_FRONT = -4;
	/** The wall of obsidian between the war room and the vault behind it. */
	private static final int VAULT_R = -31;
	/** Floors inside the keep: the ceiling of the war room, the upper floor and the roof. */
	private static final int CEILING = 7;
	private static final int UPPER = 9;
	private static final int ROOF = 14;

	private StrongholdBuilder() {}

	/** Builds the part of the stronghold that lies in {@code chunkBB}. */
	public static void build(WorldGenLevel level, BoundingBox chunkBB, BlockPos origin, Direction facing, Team team,
		String general, String name) {
		new Fortress(level, chunkBB, origin, facing, team, general, name).build();
	}

	private static final class Fortress extends BaseBuilder.Site {
		private final String general;
		private final String name;
		private final BlockState obsidian = Blocks.OBSIDIAN.defaultBlockState();

		Fortress(WorldGenLevel level, BoundingBox box, BlockPos origin, Direction facing, Team team, String general, String name) {
			super(level, box, origin, facing, team);
			this.general = general;
			this.name = name;
		}

		@Override
		void build() {
			groundwork();
			outerWall();
			towers();
			barricades();
			yard();
			keep();
			warRoom();
			vault();
			upperFloor();
			roof();
			airDefences();
			mines();
			garrison();
		}

		// ------------------------------------------------------------------ ground

		@Override
		void groundwork() {
			BlockState stone = Blocks.STONE.defaultBlockState();
			for (int x = box.minX(); x <= box.maxX(); x++) {
				for (int z = box.minZ(); z <= box.maxZ(); z++) {
					int dx = x - origin.getX();
					int dz = z - origin.getZ();
					int f = dx * facing.getStepX() + dz * facing.getStepZ();
					int r = dx * right.getStepX() + dz * right.getStepZ();
					if (Math.abs(f) > WALL + 5 || Math.abs(r) > WALL + 5) {
						continue; // the minefield stays as nature made it
					}
					for (int y = 0; y < 32; y++) {
						BlockPos p = new BlockPos(x, origin.getY() + y, z);
						if (box.isInside(p) && !level.getBlockState(p).isAir()) {
							level.setBlock(p, air, 2);
						}
					}
					for (int y = -2; y >= -8; y--) {
						BlockPos p = new BlockPos(x, origin.getY() + y, z);
						if (!box.isInside(p) || !softGround(level.getBlockState(p))) {
							break;
						}
						level.setBlock(p, stone, 2);
					}
					BlockPos floor = new BlockPos(x, origin.getY() - 1, z);
					if (box.isInside(floor)) {
						level.setBlock(floor, floorBlock(f, r), 2);
					}
				}
			}
		}

		@Override
		BlockState floorBlock(int f, int r) {
			int af = Math.abs(f);
			if (af <= 4 && r > KEEP_FRONT) {
				return f == 0 && Math.floorMod(r, 4) < 2 ? yellow : gray;
			}
			if (af > WALL || Math.abs(r) > WALL) {
				return noise(f, r, 1) % 3 == 0 ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.GRAVEL.defaultBlockState();
			}
			if (af <= 24 && r >= 10 && r <= 44) {
				return (Math.floorDiv(f, 3) + Math.floorDiv(r, 3)) % 2 == 0 ? light : Blocks.POLISHED_ANDESITE.defaultBlockState();
			}
			if (af % 16 == 8 && Math.floorMod(r, 16) == 8) {
				return Blocks.SEA_LANTERN.defaultBlockState();
			}
			int n = noise(f, r, 2) % 100;
			return n < 55 ? Blocks.ANDESITE.defaultBlockState() : n < 80 ? Blocks.GRAVEL.defaultBlockState()
				: Blocks.COARSE_DIRT.defaultBlockState();
		}

		// ------------------------------------------------------------------ outer wall and towers

		private void outerWall() {
			for (int f = -WALL; f <= WALL; f++) {
				for (int r = -WALL; r <= WALL; r++) {
					int edge = Math.max(Math.abs(f), Math.abs(r));
					if (edge < WALL - 1) {
						continue;
					}
					boolean gate = r >= WALL - 1 && Math.abs(f) <= 4;
					boolean outer = edge == WALL;
					for (int y = gate ? 6 : 0; y <= 7; y++) {
						set(f, y, r, y == 7 ? black : outer && y == 5 ? flag : gray);
					}
					if (outer && Math.floorMod(f + r, 3) != 0) {
						set(f, 8, r, gray);
					}
				}
			}
			// the gate posts carry the banners of the enemy
			for (int f : new int[] {-5, 5}) {
				set(f, 8, WALL, black);
				set(f, 9, WALL, Blocks.BANNER.pick(BaseBuilder.dye(team)).defaultBlockState());
				set(f, 3, WALL + 1, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
				set(f, 4, WALL + 1, black);
			}
		}

		/** Where the watchtowers stand: (f, r, door df, door dr). */
		private static final int[][] TOWERS = {
			{-WALL + 4, WALL - 5, 0, -1}, {WALL - 4, WALL - 5, 0, -1}, {-WALL + 4, -WALL + 5, 0, 1}, {WALL - 4, -WALL + 5, 0, 1},
			{-10, WALL - 5, 0, -1}, {10, WALL - 5, 0, -1}};

		private void towers() {
			for (int[] tower : TOWERS) {
				watchtower(tower[0], tower[1], tower[2], tower[3], 12);
			}
		}

		/** Cover in the yard, for both sides: low walls in front of the gate and before the keep. */
		private void barricades() {
			for (int side : new int[] {-1, 1}) {
				barricade(side * 8, side * 18, 42);
				barricade(side * 22, side * 30, 30);
				barricade(side * 6, side * 12, 12);
				barricade(side * 6, side * 10, 2);
			}
		}

		private void barricade(int f0, int f1, int r) {
			fill(Math.min(f0, f1), Math.max(f0, f1), 0, 0, r, r + 1, Blocks.STONE_BRICKS.defaultBlockState());
			for (int f = Math.min(f0, f1); f <= Math.max(f0, f1); f += 2) {
				set(f, 1, r + 1, Blocks.COBBLESTONE_SLAB.defaultBlockState());
			}
		}

		// ------------------------------------------------------------------ the yard

		private void yard() {
			building(-52, -30, 8, 20, -42, Use.BARRACKS);
			building(30, 52, 8, 20, 40, Use.INFIRMARY);
			building(-52, -30, -32, -20, -42, Use.COMMS);
			building(30, 52, -32, -20, 40, Use.MESS);
			chest(-50, 0, 18, facing, SiteLoot.MILITARY);
			chest(50, 0, 18, facing.getOpposite(), SiteLoot.WAREHOUSE);
			chest(-50, 0, -22, facing, SiteLoot.COMMAND);
			chest(50, 0, -22, facing.getOpposite(), SiteLoot.MILITARY);
			tank(-44, -44, 4, 6);
			tank(44, -44, 4, 6);
			for (int f = -52; f <= -34; f += 3) {
				set(f, 0, 34, Blocks.BARREL.defaultBlockState());
				set(-f, 0, 34, Blocks.BARREL.defaultBlockState());
			}
			parkTank(-18, 24);
			parkTank(18, 24);
		}

		private void parkTank(int f, int r) {
			TankEntity tank = spawn(ModEntities.TANK, f, 0, r, right.toYRot());
			if (tank != null) {
				tank.setGarrison(team);
				level.addFreshEntity(tank);
			}
		}

		// ------------------------------------------------------------------ the keep

		/** Walls of concrete around a core of obsidian, the two ceilings likewise. */
		private void keep() {
			if (!touches(-KEEP, KEEP, KEEP_BACK, KEEP_FRONT)) {
				return;
			}
			for (int f = -KEEP; f <= KEEP; f++) {
				for (int r = KEEP_BACK; r <= KEEP_FRONT; r++) {
					int in = Math.min(KEEP - Math.abs(f), Math.min(r - KEEP_BACK, KEEP_FRONT - r));
					if (in <= 1) {
						// lamps set into the inner wall, or the dark obsidian would swallow all light
						boolean lamps = Math.floorMod(f + r, 6) == 0;
						for (int y = 0; y <= ROOF + 1; y++) {
							BlockState inner = lamps && (y == 3 || y == UPPER + 2) ? Blocks.SEA_LANTERN.defaultBlockState() : obsidian;
							set(f, y, r, in == 1 ? inner : y == 5 || y == ROOF ? flag : gray);
						}
						// merlons on the roof
						if (in == 0 && Math.floorMod(f + r, 3) != 0) {
							set(f, ROOF + 2, r, gray);
						}
						continue;
					}
					set(f, -1, r, Math.floorMod(f, 4) == 0 || Math.floorMod(r, 4) == 0 ? gray : light);
					set(f, CEILING, r, obsidian);
					set(f, CEILING + 1, r, light);
					set(f, ROOF, r, obsidian);
					set(f, ROOF + 1, r, gray);
				}
			}
			// the gate of the keep and a side door on each flank
			doorway(-2, 2, KEEP_FRONT - 1, KEEP_FRONT, 3);
			doorway(-KEEP, -KEEP + 1, -21, -19, 2);
			doorway(KEEP - 1, KEEP, -21, -19, 2);
			for (int f : new int[] {-3, 3}) {
				for (int y = 0; y <= 4; y++) {
					set(f, y, KEEP_FRONT, black);
				}
				set(f, 0, KEEP_FRONT + 1, black);
				set(f, 1, KEEP_FRONT + 1, Blocks.BANNER.pick(BaseBuilder.dye(team)).defaultBlockState());
			}
			// arrow slits for the officers upstairs
			for (int f = -10; f <= 10; f += 5) {
				slit(f, KEEP_BACK, f, KEEP_BACK + 1);
				slit(f, KEEP_FRONT, f, KEEP_FRONT - 1);
			}
			for (int r = -30; r <= -10; r += 5) {
				slit(-KEEP, r, -KEEP + 1, r);
				slit(KEEP, r, KEEP - 1, r);
			}
		}

		private void doorway(int f0, int f1, int r0, int r1, int top) {
			fill(f0, f1, 0, top, r0, r1, air);
		}

		private void slit(int f0, int r0, int f1, int r1) {
			set(f0, UPPER + 1, r0, air);
			set(f1, UPPER + 1, r1, air);
		}

		/** The war room of the general: pillars and sandbags as cover, his desk at the far end, a red runner up to it. */
		private void warRoom() {
			if (!touches(-KEEP, KEEP, KEEP_BACK, KEEP_FRONT)) {
				return;
			}
			BlockState carpet = Blocks.CARPET.pick(DyeColor.RED).defaultBlockState();
			fill(-1, 1, 0, 0, -23, KEEP_FRONT - 2, carpet);
			for (int f : new int[] {-9, 8}) {
				for (int r : new int[] {-25, -13}) {
					fill(f, f + 1, 0, CEILING - 1, r, r + 1, light);
				}
			}
			for (int side : new int[] {-1, 1}) {
				for (int a = 4; a <= 7; a++) {
					set(side * a, 0, -10, Blocks.STONE_BRICKS.defaultBlockState());
				}
				set(side * 13, 0, -28, Blocks.BARREL.defaultBlockState());
				set(side * 12, 0, -29, Blocks.BARREL.defaultBlockState());
				set(side * 5, 0, -29, Blocks.BANNER.pick(BaseBuilder.dye(team)).defaultBlockState());
			}
			// the map table and the desk, with a gap in the middle
			for (int f : new int[] {-3, -2, 2, 3}) {
				set(f, 0, -25, Math.abs(f) == 2 ? Blocks.CARTOGRAPHY_TABLE.defaultBlockState() : Blocks.LECTERN.defaultBlockState());
			}
			BlockState lamp = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
			for (int f = -12; f <= 12; f += 6) {
				for (int r = -28; r <= -8; r += 5) {
					set(f, CEILING - 1, r, lamp);
				}
			}
			// up to the officers
			BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, facing.getOpposite());
			for (int y = 0; y <= UPPER - 1; y++) {
				set(KEEP - 2, y, -9, ladder);
			}
		}

		/** Behind an iron door, opened with the button beside it. */
		private void vault() {
			if (!touches(-KEEP, KEEP, KEEP_BACK, VAULT_R + 1)) {
				return;
			}
			fill(-KEEP + 2, KEEP - 2, 0, CEILING - 1, VAULT_R, VAULT_R, obsidian);
			BlockState door = Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, left);
			set(0, 0, VAULT_R, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
			set(0, 1, VAULT_R, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
			set(1, 1, VAULT_R + 1, Blocks.STONE_BUTTON.defaultBlockState()
				.setValue(ButtonBlock.FACE, AttachFace.WALL).setValue(ButtonBlock.FACING, right));
			// and one inside, so that nobody is locked in
			set(1, 1, VAULT_R - 1, Blocks.STONE_BUTTON.defaultBlockState()
				.setValue(ButtonBlock.FACE, AttachFace.WALL).setValue(ButtonBlock.FACING, left));
			floor(-KEEP + 2, KEEP - 2, KEEP_BACK + 2, VAULT_R - 1, yellow);
			for (int f : new int[] {-8, -4, 4, 8}) {
				chest(f, 0, KEEP_BACK + 2, right, VAULT);
			}
			for (int f : new int[] {-12, 12}) {
				set(f, 0, KEEP_BACK + 2, Blocks.GOLD_BLOCK.defaultBlockState());
				set(f, 0, KEEP_BACK + 3, Blocks.IRON_BLOCK.defaultBlockState());
			}
			for (int f = -9; f <= 9; f += 6) {
				set(f, CEILING - 1, KEEP_BACK + 3, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
			}
		}

		private void upperFloor() {
			if (!touches(-KEEP, KEEP, KEEP_BACK, KEEP_FRONT)) {
				return;
			}
			// the holes of the ladders
			set(KEEP - 2, CEILING, -9, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, facing.getOpposite()));
			set(KEEP - 2, CEILING + 1, -9, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, facing.getOpposite()));
			for (int f = -12; f <= -4; f += 2) {
				bedAt(f, -32, 0, -1, BaseBuilder.dye(team));
				bedAt(-f, -32, 0, -1, BaseBuilder.dye(team));
			}
			for (int f = -3; f <= 3; f++) {
				set(f, UPPER, -20, Blocks.OAK_FENCE.defaultBlockState());
				set(f, UPPER + 1, -20, Blocks.OAK_PRESSURE_PLATE.defaultBlockState());
			}
			chest(12, UPPER, -24, facing.getOpposite(), SiteLoot.MILITARY);
			chest(-12, UPPER, -24, facing, SiteLoot.COMMAND);
			for (int f = -9; f <= 9; f += 6) {
				for (int r = -28; r <= -10; r += 9) {
					set(f, ROOF - 1, r, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
				}
			}
		}

		private void roof() {
			if (!touches(-KEEP, KEEP, KEEP_BACK, KEEP_FRONT)) {
				return;
			}
			BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, facing);
			for (int y = UPPER; y <= ROOF + 1; y++) {
				set(-KEEP + 2, y, -9, ladder);
			}
			for (int f : new int[] {-11, 11}) {
				cram(f, ROOF + 2, KEEP_BACK + 4);
			}
			// the long range radar: nobody flies up to this stronghold unseen
			BlockState radar = ModBlocks.LONG_RADAR.defaultBlockState();
			BlockPos base = at(0, ROOF + 2, -26);
			if (box.isInside(base)) {
				level.setBlock(base, radar, 2);
				level.setBlock(base.above(), radar.setValue(LongRadarBlock.HALF, DoubleBlockHalf.UPPER), 2);
				if (level.getBlockEntity(base) instanceof LongRadarBlockEntity be) {
					be.setTeam(team);
				}
			}
		}

		// ------------------------------------------------------------------ air defence

		private void airDefences() {
			for (int[] site : new int[][] {{-40, 40}, {40, 40}, {-20, -46}, {20, -46}}) {
				pad(site[0], site[1]);
				BlockPos pos = at(site[0], 0, site[1]);
				if (box.isInside(pos)) {
					level.setBlock(pos, ModBlocks.SAM_SITE.defaultBlockState(), 2);
					if (level.getBlockEntity(pos) instanceof SamSiteBlockEntity be) {
						be.setupBase(team, SamSiteBlockEntity.CAPACITY);
					}
				}
			}
			pad(0, -46);
			BlockPos battery = at(0, 0, -46);
			if (box.isInside(battery)) {
				level.setBlock(battery, ModBlocks.AIR_DEFENSE.defaultBlockState(), 2);
				if (level.getBlockEntity(battery) instanceof AirDefenseBlockEntity be) {
					be.load(AirDefenseBlockEntity.CAPACITY);
					be.setTeam(team);
				}
			}
			for (int[] site : new int[][] {{-48, 48}, {48, 48}}) {
				pad(site[0], site[1]);
				cram(site[0], 0, site[1]);
			}
			// sentry guns: inside the gate and along the front wall
			nest(-8, WALL - 11, 0, 1);
			nest(8, WALL - 11, 0, 1);
			nest(-30, WALL - 6, 0, 1);
			nest(30, WALL - 6, 0, 1);
		}

		private void cram(int f, int y, int r) {
			BlockPos pos = at(f, y, r);
			if (box.isInside(pos)) {
				level.setBlock(pos, ModBlocks.CRAM.defaultBlockState(), 2);
				if (level.getBlockEntity(pos) instanceof CramBlockEntity be) {
					be.load(CramBlockEntity.CAPACITY / CramBlockEntity.ROUNDS_PER_ITEM);
					be.setTeam(team);
				}
			}
		}

		// ------------------------------------------------------------------ minefield

		/** Mines all around the wall on a loose grid; only the road to the gate is clear. */
		@Override
		void mines() {
			BlockState mine = ModBlocks.LANDMINE.defaultBlockState().setValue(LandmineBlock.TEAM, LandmineBlock.Marking.of(team));
			int half = Site.STRONGHOLD_HALF;
			for (int cf = -half / 4; cf <= half / 4; cf++) {
				for (int cr = -half / 4; cr <= half / 4; cr++) {
					int n = noise(cf, cr, 3);
					if (n % 100 >= 40) {
						continue;
					}
					int f = cf * 4 + 1 + ((n >> 8) & 1);
					int r = cr * 4 + 1 + ((n >> 9) & 1);
					if (Math.abs(f) > half || Math.abs(r) > half || Math.abs(f) <= WALL + 6 && Math.abs(r) <= WALL + 6
						|| r > 0 && Math.abs(f) <= 7) {
						continue;
					}
					BlockPos column = at(f, 0, r);
					if (!box.isInside(column)) {
						continue;
					}
					int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, column.getX(), column.getZ());
					BlockPos pos = new BlockPos(column.getX(), y, column.getZ());
					BlockState here = level.getBlockState(pos);
					if (!box.isInside(pos) || !(here.isAir() || here.canBeReplaced()) || !here.getFluidState().isEmpty() || !mine.canSurvive(level, pos)) {
						continue;
					}
					level.setBlock(pos, mine, 2);
					// worldgen does not call onPlace: start the mine's own scan for standing feet by hand
					level.scheduleTick(pos, ModBlocks.LANDMINE, 4);
				}
			}
		}

		// ------------------------------------------------------------------ garrison

		private void garrison() {
			// snipers on the towers and on the roof of the keep
			for (int[] tower : TOWERS) {
				soldier(SoldierEntity.Role.SNIPER, tower[0], 13, tower[1], 30);
			}
			soldier(SoldierEntity.Role.SNIPER, -12, ROOF + 2, KEEP_FRONT - 3, 30);
			soldier(SoldierEntity.Role.SNIPER, 12, ROOF + 2, KEEP_FRONT - 3, 30);
			// gate and yard
			soldier(SoldierEntity.Role.RIFLEMAN, -6, 0, WALL - 14, 12);
			soldier(SoldierEntity.Role.RIFLEMAN, 6, 0, WALL - 14, 12);
			soldier(SoldierEntity.Role.GUNNER, -14, 0, 38, 12);
			soldier(SoldierEntity.Role.GUNNER, 14, 0, 38, 12);
			soldier(SoldierEntity.Role.RIFLEMAN, -26, 0, 26, 12);
			soldier(SoldierEntity.Role.RIFLEMAN, 26, 0, 26, 12);
			soldier(SoldierEntity.Role.RIFLEMAN, -36, 0, 2, 12);
			soldier(SoldierEntity.Role.MEDIC, 36, 0, 2, 12);
			soldier(SoldierEntity.Role.RIFLEMAN, -28, 0, -44, 12);
			soldier(SoldierEntity.Role.RIFLEMAN, 28, 0, -44, 12);
			// the war room: the general and his bodyguard
			soldier(SoldierEntity.Role.RIFLEMAN, -5, 0, -8, 8);
			soldier(SoldierEntity.Role.RIFLEMAN, 5, 0, -8, 8);
			soldier(SoldierEntity.Role.HEAVY, -6, 0, -22, 8);
			soldier(SoldierEntity.Role.COMMANDO, 6, 0, -22, 8);
			soldier(SoldierEntity.Role.COMMANDO, 0, UPPER, -16, 8);
			soldier(SoldierEntity.Role.GUNNER, 0, UPPER, -26, 8);
			GeneralEntity boss = spawn(ModEntities.GENERAL, 0, 0, -27, right.toYRot());
			if (boss != null) {
				boss.appoint(team, general, name);
				boss.setGarrison(true);
				boss.orderGuard(at(0, 0, -22), GeneralEntity.POST_RADIUS);
				level.addFreshEntity(boss);
			}
		}
	}
}
