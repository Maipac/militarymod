package de.militarymod.structure;

import de.militarymod.block.AirDefenseBlockEntity;
import de.militarymod.block.CramBlockEntity;
import de.militarymod.block.LongRadarBlock;
import de.militarymod.block.LongRadarBlockEntity;
import de.militarymod.block.ModBlocks;
import de.militarymod.block.SamSiteBlockEntity;
import de.militarymod.entity.FighterJetEntity;
import de.militarymod.entity.ModEntities;
import de.militarymod.entity.SoldierEntity;
import de.militarymod.team.Team;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * The air force base of the Militärwelt. It stands on the same ground as the big military base and has its runway, apron, wall
 * and minefield, but it is all about flying: a row of arched hardened shelters with fighters, Raptors and A-10s (four of them
 * manned, they scramble like at the military base), a hangar with two B-2 stealth bombers, a heavy bomber and a C-130 transport
 * on big pads, helicopters, a long range radar, fuel and bomb depots and plenty of air defence.
 */
public final class AirBaseBuilder {
	private AirBaseBuilder() {}

	/** Shelters reach from here (the open front, towards the apron) to the back wall. */
	private static final int SHELTER_FRONT = -24;
	private static final int SHELTER_BACK = 2;
	private static final int SHELTER_HALF = 8;
	private static final int TOWER_R = -12;
	/** The hall of the stealth bombers. */
	private static final int HALL_F0 = 60;
	private static final int HALL_F1 = 112;

	/** Builds the part of the air base that lies in {@code chunkBB}. */
	public static void build(WorldGenLevel level, BoundingBox chunkBB, BlockPos origin, Direction facing, Team team) {
		new AirSite(level, chunkBB, origin, facing, team).build();
	}

	private static final class AirSite extends BaseBuilder.Site {
		AirSite(WorldGenLevel level, BoundingBox box, BlockPos origin, Direction facing, Team team) {
			super(level, box, origin, facing, team);
		}

		@Override
		void build() {
			groundwork();
			perimeter();
			for (BaseLayout.Stall stall : BaseLayout.shelters()) {
				shelter(stall.f());
			}
			airControlTower();
			bomberHall();
			airCompound();
			airDefences();
			mines();
			airAircraft();
			airSoldiers();
		}

		// ------------------------------------------------------------------ ground

		@Override
		BlockState floorBlock(int f, int r) {
			int af = Math.abs(f);
			if (r <= BaseLayout.LANE_R0) {
				return super.floorBlock(f, r); // runway, shoulder, mine strip and the hold line
			}
			if (r <= BaseLayout.LANE_R1 && af <= BaseLayout.WALL_F) {
				if (r == BaseLayout.LANE_MID && Math.floorMod(f, 4) < 3) {
					return yellow;
				}
				if (r >= BaseLayout.LANE_MID && stallColumn(f)) {
					return yellow;
				}
				if (r == BaseLayout.LANE_R0 + 2 && Math.floorMod(f, 16) == 8) {
					return Blocks.SEA_LANTERN.defaultBlockState();
				}
				return light;
			}
			if (r <= SHELTER_BACK + 2 && af <= BaseLayout.WALL_F) {
				// concrete between the shelters, a yellow line out of each
				return stallColumn(f) && r < BaseLayout.STALL_R - 6 ? yellow : Blocks.POLISHED_ANDESITE.defaultBlockState();
			}
			if (r >= 8 && r <= 13 && af <= BaseLayout.WALL_F) {
				return r == 10 && Math.floorMod(f, 6) < 3 ? white : gray;
			}
			if (r == 7 || r == 14 || r == 15) {
				return light;
			}
			if (af <= 3 && r >= 14 && r <= BaseLayout.WALL_R) {
				return f == 0 && Math.floorMod(r, 4) < 2 ? yellow : gray;
			}
			int n = noise(f, r, 1) % 100;
			return n < 70 ? Blocks.GRASS_BLOCK.defaultBlockState() : n < 85 ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.GRAVEL.defaultBlockState();
		}

		private static boolean stallColumn(int f) {
			for (BaseLayout.Stall stall : BaseLayout.shelters()) {
				if (stall.f() == f) {
					return true;
				}
			}
			return false;
		}

		// ------------------------------------------------------------------ shelters

		/** The height of the arch at distance {@code a} from the middle of a shelter. */
		private static int arch(int a) {
			if (a > SHELTER_HALF) {
				return 0;
			}
			double t = a / (SHELTER_HALF + 0.6);
			return 2 + (int) Math.round(6.0 * Math.sqrt(1.0 - t * t));
		}

		private BlockState camo(int f, int r) {
			int n = noise(f / 3, r / 3, 11) % 10;
			return n < 5 ? Blocks.DYED_TERRACOTTA.pick(DyeColor.GREEN).defaultBlockState()
				: n < 8 ? Blocks.CONCRETE.pick(DyeColor.GRAY).defaultBlockState()
				: Blocks.DYED_TERRACOTTA.pick(DyeColor.GRAY).defaultBlockState();
		}

		/** A hardened aircraft shelter: an arched concrete shell, open towards the apron. */
		private void shelter(int cf) {
			if (!touches(cf - SHELTER_HALF, cf + SHELTER_HALF, SHELTER_FRONT, SHELTER_BACK)) {
				return;
			}
			for (int df = -SHELTER_HALF; df <= SHELTER_HALF; df++) {
				int a = Math.abs(df);
				int top = arch(a);
				int step = Math.min(arch(a + 1) + 1, top);
				for (int r = SHELTER_FRONT; r <= SHELTER_BACK; r++) {
					boolean front = r == SHELTER_FRONT;
					for (int y = a == SHELTER_HALF ? 0 : step; y <= top; y++) {
						set(cf + df, y, r, front ? light : camo(cf + df, r));
					}
					floor(cf + df, cf + df, r, r, gray);
				}
				// back wall with a vent
				for (int y = 0; y < top; y++) {
					set(cf + df, y, SHELTER_BACK, y == 3 && a <= 2 ? Blocks.IRON_BARS.defaultBlockState() : light);
				}
			}
			// lamps under the roof and by the side walls
			for (int r = SHELTER_FRONT + 4; r <= SHELTER_BACK - 3; r += 8) {
				set(cf, arch(0), r, Blocks.SEA_LANTERN.defaultBlockState());
				floor(cf - SHELTER_HALF + 1, cf - SHELTER_HALF + 1, r, r, Blocks.SEA_LANTERN.defaultBlockState());
				floor(cf + SHELTER_HALF - 1, cf + SHELTER_HALF - 1, r, r, Blocks.SEA_LANTERN.defaultBlockState());
			}
			set(cf - SHELTER_HALF + 1, 0, SHELTER_BACK - 1, Blocks.BARREL.defaultBlockState());
			set(cf - SHELTER_HALF + 2, 0, SHELTER_BACK - 1, Blocks.ANVIL.defaultBlockState());
		}

		// ------------------------------------------------------------------ control tower

		private void airControlTower() {
			int cr = TOWER_R;
			if (!touches(-7, 7, cr - 7, cr + 7)) {
				return;
			}
			// the operations building at its foot
			for (int f = -13; f <= 13; f++) {
				for (int r = cr - 4; r <= cr + 12; r++) {
					boolean wall = f == -13 || f == 13 || r == cr - 4 || r == cr + 12;
					for (int y = 0; y <= 4; y++) {
						BlockState s = wall ? light : air;
						if (wall && (y == 1 || y == 2) && Math.floorMod(f + r, 4) == 0) {
							s = Blocks.GLASS.defaultBlockState();
						}
						if (r == cr - 4 && Math.abs(f) <= 1 && y <= 2) {
							s = air;
						}
						set(f, y, r, s);
					}
					set(f, 5, r, wall ? flag : gray);
					if (!wall && Math.floorMod(f, 6) == 3 && Math.floorMod(r - cr, 5) == 2) {
						set(f, 4, r, Blocks.SEA_LANTERN.defaultBlockState());
					}
				}
			}
			floor(-12, 12, cr - 3, cr + 11, Blocks.POLISHED_ANDESITE.defaultBlockState());
			for (int f = -10; f <= -6; f += 2) {
				set(f, 0, cr + 10, Blocks.LECTERN.defaultBlockState());
				set(-f, 0, cr + 10, Blocks.CRAFTING_TABLE.defaultBlockState());
			}
			chest(11, 0, cr + 10, left, SiteLoot.COMMAND);
			chest(-11, 0, cr + 10, left, SiteLoot.MILITARY);
			// the shaft with its ladder rises out of the middle of the building
			for (int df = -2; df <= 2; df++) {
				for (int dr = -2; dr <= 2; dr++) {
					if (Math.abs(df) != 2 && Math.abs(dr) != 2) {
						continue;
					}
					boolean corner = Math.abs(df) == 2 && Math.abs(dr) == 2;
					for (int y = 0; y <= 20; y++) {
						BlockState s = corner ? gray : light;
						if (df == 0 && dr == -2 && y <= 1) {
							s = air;
						}
						set(df, y, cr + dr, s);
					}
				}
			}
			BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, facing);
			for (int y = 0; y <= 21; y++) {
				set(-1, y, cr, ladder);
			}
			for (int df = -4; df <= 4; df++) {
				for (int dr = -4; dr <= 4; dr++) {
					if (!(df == -1 && dr == 0)) {
						set(df, 21, cr + dr, gray);
					}
					if (Math.abs(df) == 4 || Math.abs(dr) == 4) {
						boolean corner = Math.abs(df) == 4 && Math.abs(dr) == 4;
						for (int y = 22; y <= 24; y++) {
							set(df, y, cr + dr, corner ? gray : Blocks.STAINED_GLASS.pick(DyeColor.CYAN).defaultBlockState());
						}
					}
				}
			}
			for (int df = -5; df <= 5; df++) {
				for (int dr = -5; dr <= 5; dr++) {
					set(df, 25, cr + dr, Math.abs(df) == 5 || Math.abs(dr) == 5 ? flag : gray);
				}
			}
			set(0, 24, cr, Blocks.SEA_LANTERN.defaultBlockState());
			set(0, 26, cr, ModBlocks.RADAR_STATION.defaultBlockState());
			for (int y = 26; y <= 29; y++) {
				set(4, y, cr + 4, Blocks.END_ROD.defaultBlockState());
				set(-4, y, cr - 4, Blocks.END_ROD.defaultBlockState());
			}
		}

		// ------------------------------------------------------------------ the hall of the stealth bombers

		private void bomberHall() {
			int back = 6;
			int front = -26;
			if (!touches(HALL_F0, HALL_F1, front, back)) {
				return;
			}
			for (int f = HALL_F0; f <= HALL_F1; f++) {
				for (int r = front; r <= back; r++) {
					boolean end = f == HALL_F0 || f == HALL_F1;
					for (int y = 0; y <= 9; y++) {
						BlockState s = null;
						if (end || r == back) {
							s = Blocks.CONCRETE.pick(DyeColor.GRAY).defaultBlockState();
						} else if (r == front) {
							s = y >= 8 || (f - HALL_F0) % 26 == 0 ? gray : air;
						}
						if (s != null) {
							set(f, y, r, s);
						}
					}
					set(f, 10, r, r == front || r == back || end ? flag : Blocks.CONCRETE.pick(DyeColor.GRAY).defaultBlockState());
					floor(f, f, r, r, r == front + 1 && Math.floorMod(f, 4) < 2 ? yellow : black);
					if (!end && Math.floorMod(f - HALL_F0, 7) == 3 && (r == -20 || r == -11 || r == -2)) {
						set(f, 10, r, Blocks.SEA_LANTERN.defaultBlockState());
						floor(f, f, r, r, Blocks.SEA_LANTERN.defaultBlockState());
					}
				}
			}
			for (int f = HALL_F0 + 4; f <= HALL_F1 - 4; f += 6) {
				set(f, 0, back - 1, Blocks.BARREL.defaultBlockState());
			}
			chest(HALL_F0 + 2, 0, back - 1, facing, SiteLoot.MILITARY);
		}

		// ------------------------------------------------------------------ the compound north of the service road

		private void airCompound() {
			building(-96, -77, 16, 27, -87, Use.BARRACKS);
			building(-73, -54, 16, 27, -64, Use.BARRACKS);
			building(-50, -33, 16, 27, -42, Use.MESS);
			building(12, 36, 16, 27, 23, Use.HEADQUARTERS);
			building(40, 52, 16, 27, 45, Use.COMMS);
			chest(15, 0, 26, left, SiteLoot.COMMAND);
			chest(-35, 0, 26, left, SiteLoot.MILITARY);
			transportPad();
			bomberPad();
			helipad(-44, 42);
			helipad(-26, 42);
			fuel();
			bombDump();
			longRadar(-108, 46);
		}

		private void pad(int f0, int f1, int r0, int r1) {
			floor(f0, f1, r0, r1, gray);
			floor(f0, f1, r0, r0, yellow);
			floor(f0, f1, r1, r1, yellow);
			floor(f0, f0, r0, r1, yellow);
			floor(f1, f1, r0, r1, yellow);
			for (int f : new int[] {f0, f1}) {
				floor(f, f, r0, r0, Blocks.SEA_LANTERN.defaultBlockState());
				floor(f, f, r1, r1, Blocks.SEA_LANTERN.defaultBlockState());
			}
		}

		private void transportPad() {
			if (!touches(-96, -60, 30, 56)) {
				return;
			}
			pad(-96, -60, 30, 56);
			floor(-90, -66, 43, 43, white);
		}

		private void bomberPad() {
			if (!touches(62, 102, 29, 57)) {
				return;
			}
			pad(62, 102, 29, 57);
			floor(82, 82, 33, 53, white);
		}

		private void helipad(int cf, int cr) {
			if (!touches(cf - 6, cf + 6, cr - 6, cr + 6)) {
				return;
			}
			pad(cf - 5, cf + 5, cr - 5, cr + 5);
			floor(cf - 2, cf - 2, cr - 3, cr + 3, white);
			floor(cf + 2, cf + 2, cr - 3, cr + 3, white);
			floor(cf - 2, cf + 2, cr, cr, white);
		}

		private void fuel() {
			if (!touches(14, 56, 30, 57)) {
				return;
			}
			floor(14, 56, 30, 56, gray);
			tank(22, 38, 5, 7);
			tank(36, 38, 5, 7);
			tank(29, 50, 5, 7);
			tank(45, 50, 5, 7);
			for (int f = 16; f <= 54; f += 3) {
				set(f, 0, 56, Blocks.BARREL.defaultBlockState());
			}
		}

		/** Three earth covered bomb bunkers with their doors towards the hall. */
		private void bombDump() {
			for (int k = 0; k < 3; k++) {
				int cr = 22 + k * 12;
				if (!touches(105, 114, cr - 4, cr + 4)) {
					continue;
				}
				for (int df = -4; df <= 4; df++) {
					for (int dr = -4; dr <= 4; dr++) {
						int height = 4 - Math.max(Math.abs(df), Math.abs(dr)) / 2 - (Math.abs(df) + Math.abs(dr) > 6 ? 1 : 0);
						for (int y = 0; y <= height; y++) {
							boolean inside = Math.abs(dr) <= 2 && df <= 2 && y <= 2;
							BlockState s = inside ? air : y == height ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.DIRT.defaultBlockState();
							set(110 + df, y, cr + dr, s);
						}
					}
				}
				for (int dr = -2; dr <= 2; dr++) {
					floor(106, 112, cr + dr, cr + dr, gray);
					set(106, 2, cr + dr, light);
				}
				set(106, 0, cr - 2, light);
				set(106, 1, cr - 2, light);
				set(106, 0, cr + 2, light);
				set(106, 1, cr + 2, light);
				set(112, 0, cr - 1, Blocks.TNT.defaultBlockState());
				set(112, 0, cr + 1, Blocks.BARREL.defaultBlockState());
				chest(112, 0, cr, facing.getOpposite(), SiteLoot.MILITARY);
				set(110, 2, cr, Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
			}
		}

		/** The long range radar tower on a low concrete base, watching for the side that holds the base. */
		private void longRadar(int cf, int cr) {
			if (!touches(cf - 3, cf + 3, cr - 3, cr + 3)) {
				return;
			}
			for (int df = -2; df <= 2; df++) {
				for (int dr = -2; dr <= 2; dr++) {
					for (int y = 0; y <= 2; y++) {
						set(cf + df, y, cr + dr, Math.abs(df) == 2 && Math.abs(dr) == 2 ? gray : light);
					}
				}
			}
			BlockState radar = ModBlocks.LONG_RADAR.defaultBlockState();
			BlockPos base = at(cf, 3, cr);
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
			for (int[] site : new int[][] {{-80, -84}, {-40, -84}, {0, -84}, {40, -84}, {80, -84}, {-12, 40}, {8, 50}}) {
				samPad(site[0], site[1]);
				BlockPos pos = at(site[0], 0, site[1]);
				if (box.isInside(pos)) {
					level.setBlock(pos, ModBlocks.SAM_SITE.defaultBlockState(), 2);
					if (level.getBlockEntity(pos) instanceof SamSiteBlockEntity be) {
						be.setupBase(team, SamSiteBlockEntity.CAPACITY);
					}
				}
			}
			for (int[] site : new int[][] {{-20, -84}, {20, -84}}) {
				samPad(site[0], site[1]);
				BlockPos battery = at(site[0], 0, site[1]);
				if (box.isInside(battery)) {
					level.setBlock(battery, ModBlocks.AIR_DEFENSE.defaultBlockState(), 2);
					if (level.getBlockEntity(battery) instanceof AirDefenseBlockEntity be) {
						be.load(AirDefenseBlockEntity.CAPACITY);
						be.setTeam(team);
					}
				}
			}
			for (int[] site : new int[][] {{-60, -80}, {60, -80}, {-106, -80}, {106, -80}, {-12, 52}, {56, 12}}) {
				samPad(site[0], site[1]);
				BlockPos pos = at(site[0], 0, site[1]);
				if (box.isInside(pos)) {
					level.setBlock(pos, ModBlocks.CRAM.defaultBlockState(), 2);
					if (level.getBlockEntity(pos) instanceof CramBlockEntity be) {
						be.load(CramBlockEntity.CAPACITY / CramBlockEntity.ROUNDS_PER_ITEM);
						be.setTeam(team);
					}
				}
			}
			nest(-9, 54, 0, 1);
			nest(9, 54, 0, 1);
			nest(-112, -86, -1, 0);
			nest(112, -86, 1, 0);
			nest(-112, 12, -1, 0);
		}

		private void samPad(int cf, int cr) {
			if (!touches(cf - 2, cf + 2, cr - 2, cr + 2)) {
				return;
			}
			floor(cf - 2, cf + 2, cr - 2, cr + 2, Blocks.STONE_BRICKS.defaultBlockState());
		}

		// ------------------------------------------------------------------ aircraft and people

		@SuppressWarnings("unchecked")
		private void airAircraft() {
			float out = BaseLayout.stallYaw(facing);
			for (BaseLayout.Stall stall : BaseLayout.shelters()) {
				Mob mob = spawn((EntityType<Mob>) BaseLayout.typeOf(stall.kind()), stall.f(), 0, stall.r(), out);
				if (!(mob instanceof FighterJetEntity jet)) {
					continue;
				}
				jet.setStores(stall.kind() == BaseLayout.Kind.FIGHTER ? 4 : 6, 2);
				if (stall.pilot()) {
					SoldierEntity pilot = spawn(ModEntities.SOLDIER, stall.f(), 0, stall.r(), out);
					if (pilot != null) {
						pilot.setup(team, SoldierEntity.Role.RIFLEMAN);
						pilot.setGarrison(true);
						if (jet.seatPilot(pilot)) {
							pilot.orderGuard(at(stall.f(), 0, stall.r()), SoldierEntity.DEFAULT_GUARD_RADIUS);
							jet.assignToBase(origin, facing, stall);
						}
					}
				}
				level.addFreshEntityWithPassengers(jet);
			}
			// two stealth bombers in the hall, noses out
			park(ModEntities.STEALTH_BOMBER, 74, -10, out);
			park(ModEntities.STEALTH_BOMBER, 98, -10, out);
			park(ModEntities.HEAVY_BOMBER, 82, 43, out);
			park(ModEntities.TRANSPORT_PLANE, -78, 43, facing.toYRot());
			park(ModEntities.ATTACK_HELICOPTER, -44, 42, out);
			park(ModEntities.ATTACK_HELICOPTER, -26, 42, out);
			park(ModEntities.RECON_JEEP, -18, 30, facing.toYRot());
			park(ModEntities.RECON_JEEP, 6, 30, facing.toYRot());
			park(ModEntities.COMMAND_VEHICLE, -20, 4, out);
			park(ModEntities.ANTI_AIR_VEHICLE, 20, 4, out);
		}

		private void airSoldiers() {
			for (int[] tower : WATCHTOWERS) {
				soldier(SoldierEntity.Role.SNIPER, tower[0], 10, tower[1], 24);
			}
			soldier(SoldierEntity.Role.SNIPER, 2, 22, TOWER_R, 24);
			soldier(SoldierEntity.Role.RIFLEMAN, -6, 0, 56, 9);
			soldier(SoldierEntity.Role.RIFLEMAN, 6, 0, 56, 9);
			soldier(SoldierEntity.Role.GUNNER, 0, 0, 34, 9);
			for (int f : new int[] {-95, -59, -23, 21, 57}) {
				soldier(SoldierEntity.Role.RIFLEMAN, f, 0, -28, 10);
			}
			soldier(SoldierEntity.Role.GUNNER, 86, 0, -18, 10);
			soldier(SoldierEntity.Role.RIFLEMAN, -87, 0, 20, 8);
			soldier(SoldierEntity.Role.GUNNER, -64, 0, 20, 8);
			soldier(SoldierEntity.Role.MEDIC, -42, 0, 20, 8);
			soldier(SoldierEntity.Role.RIFLEMAN, 24, 0, 20, 8);
			soldier(SoldierEntity.Role.RIFLEMAN, 46, 0, 21, 8);
			soldier(SoldierEntity.Role.GUNNER, -78, 0, 28, 9);
			soldier(SoldierEntity.Role.RIFLEMAN, 100, 0, 44, 9);
			soldier(SoldierEntity.Role.RIFLEMAN, -40, 0, -81, 8);
			soldier(SoldierEntity.Role.RIFLEMAN, 40, 0, -81, 8);
		}
	}
}
