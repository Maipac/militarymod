package de.militarymod.structure;

import de.militarymod.block.CramBlockEntity;
import de.militarymod.block.LongRadarBlock;
import de.militarymod.block.LongRadarBlockEntity;
import de.militarymod.block.ModBlocks;
import de.militarymod.block.SamSiteBlockEntity;
import de.militarymod.entity.AswBoatEntity;
import de.militarymod.entity.ModEntities;
import de.militarymod.entity.ShipEntity;
import de.militarymod.entity.SoldierEntity;
import de.militarymod.entity.SubmarineEntity;
import de.militarymod.team.Team;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * A naval base of the Militärwelt, held by one team: a walled yard with barracks, headquarters, depots, air defence and a long
 * range radar, and in the basin three piers with a carrier, two destroyers, a missile cruiser, a submarine in its pen and a
 * submarine hunter. The warships are real ones that can be sailed.
 *
 * <p>The frame is the one of the harbour: origin in the middle of the quay edge, f along the quay, +r towards the sea.
 */
public final class NavyBuilder {
	private NavyBuilder() {}

	/** How high the water stands in its top block: ships float on this. */
	private static final double SURFACE = 0.89;

	/** Builds the part of the naval base that lies in {@code chunkBB}. */
	public static void build(WorldGenLevel level, BoundingBox chunkBB, BlockPos origin, Direction facing, Team team) {
		new NavySite(level, chunkBB, origin, facing, team).build();
	}

	private static final class NavySite extends BaseBuilder.Site {
		private static final int HALF = 104;
		private static final int LAND = 90;
		private static final int BED = HarborBuilder.BED;
		private static final int WATER = HarborBuilder.WATER;
		private static final int WALL = 102;
		private static final int WALL_R = -86;

		NavySite(WorldGenLevel level, BoundingBox box, BlockPos origin, Direction facing, Team team) {
			super(level, box, origin, facing, team);
		}

		@Override
		void build() {
			ground();
			walls();
			yard();
			navyDefences();
			for (int f : new int[] {-56, 0, 56}) {
				pier(f);
			}
			submarinePen();
			breakwater();
			ships();
			navySoldiers();
		}

		// ------------------------------------------------------------------ ground

		@Override
		BlockState floorBlock(int f, int r) {
			if (r >= -10) {
				return r == -3 ? yellow : light;
			}
			if (Math.abs(f) <= 4) {
				return f == 0 && Math.floorMod(r, 4) < 2 ? yellow : gray;
			}
			if (r == -40 || r == -67) {
				return light;
			}
			if (r >= -39 && r <= -12) {
				return Blocks.POLISHED_ANDESITE.defaultBlockState();
			}
			int n = noise(f, r, 1) % 100;
			return n < 40 ? Blocks.GRAVEL.defaultBlockState() : n < 70 ? Blocks.COBBLESTONE.defaultBlockState()
				: n < 90 ? Blocks.ANDESITE.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState();
		}

		private void ground() {
			for (int f = -HALF; f <= HALF; f++) {
				for (int r = -LAND; r <= 0; r++) {
					if (!touches(f, f, r, r)) {
						continue;
					}
					for (int y = 0; y <= 32; y++) {
						BlockPos p = at(f, y, r);
						if (box.isInside(p) && !level.getBlockState(p).isAir()) {
							level.setBlock(p, air, 2);
						}
					}
					set(f, -1, r, floorBlock(f, r));
					if (r == 0 || Math.abs(f) == HALF) {
						fill(f, f, BED, -2, r, r, Blocks.STONE_BRICKS.defaultBlockState());
					}
				}
			}
			for (int f = -HALF + 4; f <= HALF - 4; f += 8) {
				set(f, 0, -1, Blocks.COBBLESTONE_WALL.defaultBlockState());
			}
			for (int f = -90; f <= 90; f += 20) {
				fill(f, f, 0, 4, -8, -8, Blocks.IRON_BARS.defaultBlockState());
				set(f, 5, -8, Blocks.SEA_LANTERN.defaultBlockState());
			}
		}

		// ------------------------------------------------------------------ walls

		private void walls() {
			BlockState alongF = bars(facing, facing.getOpposite());
			BlockState alongR = bars(right, left);
			for (int f = -WALL; f <= WALL; f++) {
				if (Math.abs(f) <= 4) {
					continue; // the gate
				}
				boolean post = Math.floorMod(f, 8) == 0;
				fill(f, f, 0, 2, WALL_R, WALL_R, light);
				set(f, 3, WALL_R, post ? light : alongF);
				if (post) {
					set(f, 4, WALL_R, Blocks.LANTERN.defaultBlockState());
				}
			}
			for (int r = WALL_R; r <= -6; r++) {
				for (int f : new int[] {-WALL, WALL}) {
					boolean post = Math.floorMod(r, 8) == 0;
					fill(f, f, 0, 2, r, r, light);
					set(f, 3, r, post ? light : alongR);
					if (post) {
						set(f, 4, r, Blocks.LANTERN.defaultBlockState());
					}
				}
			}
			for (int f : new int[] {-5, 5}) {
				fill(f, f, 0, 4, WALL_R, WALL_R, gray);
				fill(f, f, 5, 6, WALL_R, WALL_R, flag);
			}
			fill(-4, 4, 6, 6, WALL_R, WALL_R, light);
			watchtower(-98, -82, 0, 1, 9);
			watchtower(98, -82, 0, 1, 9);
			watchtower(-98, -10, 0, -1, 9);
			watchtower(98, -10, 0, -1, 9);
			for (int f : new int[] {-12, 12}) {
				fill(f, f, 0, 9, -14, -14, Blocks.IRON_BARS.defaultBlockState());
				set(f, 10, -14, Blocks.BANNER.pick(BaseBuilder.dye(team)).defaultBlockState());
			}
		}

		// ------------------------------------------------------------------ yard

		private void yard() {
			building(-92, -73, -63, -46, -83, Use.BARRACKS);
			building(-69, -50, -63, -46, -60, Use.BARRACKS);
			building(-46, -29, -63, -46, -38, Use.MESS);
			building(12, 36, -63, -46, 23, Use.HEADQUARTERS);
			building(40, 52, -63, -46, 45, Use.COMMS);
			building(56, 75, -63, -46, 65, Use.BARRACKS);
			chest(16, 0, -47, left, SiteLoot.COMMAND);
			chest(32, 0, -47, left, SiteLoot.MILITARY);
			chest(-31, 0, -47, left, SiteLoot.MILITARY);
			// ammunition depot
			if (touches(58, 92, -38, -14)) {
				floor(58, 92, -38, -14, light);
				fill(58, 92, 0, 1, -38, -38, light);
				fill(58, 58, 0, 1, -38, -14, light);
				fill(92, 92, 0, 1, -38, -14, light);
				for (int f = 62; f <= 90; f += 3) {
					for (int r = -34; r <= -20; r += 4) {
						set(f, 0, r, Blocks.BARREL.defaultBlockState());
						if (noise(f, r, 6) % 3 == 0) {
							set(f, 1, r, Blocks.BARREL.defaultBlockState());
						}
					}
				}
				chest(60, 0, -36, facing, SiteLoot.MILITARY);
				chest(90, 0, -36, facing.getOpposite(), SiteLoot.COMMAND);
			}
			if (touches(-96, -62, -40, -14)) {
				floor(-96, -62, -40, -14, gray);
				tank(-88, -28, 5, 7);
				tank(-74, -28, 5, 7);
			}
			// motor pool
			float toSea = right.toYRot();
			park(ModEntities.TROOP_CARRIER, -48, -24, toSea);
			park(ModEntities.TROOP_CARRIER, -40, -24, toSea);
			park(ModEntities.RECON_JEEP, -30, -24, toSea);
			park(ModEntities.RECON_JEEP, -22, -24, toSea);
			park(ModEntities.MISSILE_DEFENSE_VEHICLE, 22, -24, toSea);
			park(ModEntities.ANTI_AIR_VEHICLE, 34, -24, toSea);
			park(ModEntities.COMMAND_VEHICLE, 46, -24, toSea);
			helipad(-52, -76);
			helipad(-36, -76);
			park(ModEntities.ATTACK_HELICOPTER, -52, -76, toSea);
			park(ModEntities.ATTACK_HELICOPTER, -36, -76, toSea);
			longRadar(88, -56);
		}

		private void helipad(int cf, int cr) {
			if (!touches(cf - 6, cf + 6, cr - 6, cr + 6)) {
				return;
			}
			floor(cf - 5, cf + 5, cr - 5, cr + 5, gray);
			floor(cf - 5, cf + 5, cr - 5, cr - 5, white);
			floor(cf - 5, cf + 5, cr + 5, cr + 5, white);
			floor(cf - 2, cf - 2, cr - 3, cr + 3, white);
			floor(cf + 2, cf + 2, cr - 3, cr + 3, white);
			floor(cf - 2, cf + 2, cr, cr, white);
		}

		private void longRadar(int cf, int cr) {
			if (!touches(cf - 3, cf + 3, cr - 3, cr + 3)) {
				return;
			}
			for (int df = -2; df <= 2; df++) {
				for (int dr = -2; dr <= 2; dr++) {
					for (int y = 0; y <= 4; y++) {
						set(cf + df, y, cr + dr, Math.abs(df) == 2 && Math.abs(dr) == 2 ? gray : light);
					}
				}
			}
			BlockState radar = ModBlocks.LONG_RADAR.defaultBlockState();
			BlockPos base = at(cf, 5, cr);
			if (box.isInside(base)) {
				level.setBlock(base, radar, 2);
				level.setBlock(base.above(), radar.setValue(LongRadarBlock.HALF, DoubleBlockHalf.UPPER), 2);
				if (level.getBlockEntity(base) instanceof LongRadarBlockEntity be) {
					be.setTeam(team);
				}
			}
		}

		private void navyDefences() {
			for (int[] site : new int[][] {{-80, -77}, {-12, -77}, {40, -77}, {74, -77}}) {
				floor(site[0] - 2, site[0] + 2, site[1] - 2, site[1] + 2, Blocks.STONE_BRICKS.defaultBlockState());
				BlockPos pos = at(site[0], 0, site[1]);
				if (box.isInside(pos)) {
					level.setBlock(pos, ModBlocks.SAM_SITE.defaultBlockState(), 2);
					if (level.getBlockEntity(pos) instanceof SamSiteBlockEntity be) {
						be.setupBase(team, SamSiteBlockEntity.CAPACITY);
					}
				}
			}
			for (int[] site : new int[][] {{-70, -5}, {70, -5}, {20, -77}, {90, -77}}) {
				BlockPos pos = at(site[0], 0, site[1]);
				if (box.isInside(pos)) {
					level.setBlock(pos, ModBlocks.CRAM.defaultBlockState(), 2);
					if (level.getBlockEntity(pos) instanceof CramBlockEntity be) {
						be.load(CramBlockEntity.CAPACITY / CramBlockEntity.ROUNDS_PER_ITEM);
						be.setTeam(team);
					}
				}
			}
			nest(-9, -82, 0, -1);
			nest(9, -82, 0, -1);
		}

		// ------------------------------------------------------------------ basin

		/** A concrete pier 7 wide from the quay into the basin. */
		private void pier(int cf) {
			if (!touches(cf - 3, cf + 3, 1, 76)) {
				return;
			}
			fill(cf - 3, cf + 3, -1, -1, 1, 76, light);
			fill(cf, cf, -1, -1, 1, 76, yellow);
			for (int r = 4; r <= 76; r += 8) {
				for (int f : new int[] {cf - 3, cf + 3}) {
					fill(f, f, BED, -2, r, r, gray);
					set(f, 0, r, Blocks.COBBLESTONE_WALL.defaultBlockState());
				}
				fill(cf - 2, cf + 2, BED, -2, r, r, Blocks.STONE_BRICKS.defaultBlockState());
			}
			for (int r = 12; r <= 72; r += 20) {
				set(cf, 0, r, Blocks.BARREL.defaultBlockState());
			}
			fill(cf, cf, 0, 3, 76, 76, Blocks.IRON_BARS.defaultBlockState());
			set(cf, 4, 76, Blocks.SEA_LANTERN.defaultBlockState());
		}

		/** A roofed pen for the submarine, open towards the sea. */
		private void submarinePen() {
			if (!touches(68, 94, 1, 46)) {
				return;
			}
			BlockState wall = concrete(DyeColor.GRAY);
			fill(68, 70, BED, 7, 1, 44, wall);
			fill(92, 94, BED, 7, 1, 44, wall);
			fill(71, 91, 7, 8, 1, 44, wall);
			fill(68, 94, 9, 9, 1, 44, Blocks.MOSS_BLOCK.defaultBlockState());
			for (int r = 6; r <= 42; r += 9) {
				set(70, 4, r, Blocks.SEA_LANTERN.defaultBlockState());
				set(92, 4, r, Blocks.SEA_LANTERN.defaultBlockState());
				set(81, 7, r, Blocks.SEA_LANTERN.defaultBlockState());
			}
		}

		private void breakwater() {
			for (int f = -HALF + 1; f <= HALF - 1; f++) {
				for (int r = 1; r <= 114; r++) {
					boolean arm = Math.abs(f) >= HALF - 5 || r >= 109 && Math.abs(f) >= 34;
					if (!arm || !touches(f, f, r, r)) {
						continue;
					}
					int n = noise(f, r, 9) % 10;
					fill(f, f, BED, -2, r, r, Blocks.STONE.defaultBlockState());
					set(f, -1, r, n < 4 ? Blocks.COBBLESTONE.defaultBlockState() : n < 7 ? Blocks.ANDESITE.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState());
					if (n == 9) {
						set(f, 0, r, Blocks.COBBLESTONE.defaultBlockState());
					}
				}
			}
			// harbour lights at the entrance: red to port, green to starboard
			for (int f : new int[] {-36, 36}) {
				fill(f, f, 0, 5, 111, 111, light);
				set(f, 6, 111, Blocks.STAINED_GLASS.pick(f < 0 ? DyeColor.RED : DyeColor.GREEN).defaultBlockState());
				set(f, 7, 111, Blocks.SEA_LANTERN.defaultBlockState());
			}
		}

		// ------------------------------------------------------------------ ships and people

		/** Puts a ship (or boat) into the water with its bow towards the sea. {@code draft}: how deep it sits. */
		private <T extends Mob> void moor(EntityType<T> type, double draft, int f, int r) {
			BlockPos p = at(f, WATER, r);
			if (!box.isInside(p)) {
				return;
			}
			T ship = type.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
			if (ship == null) {
				return;
			}
			float yaw = right.toYRot();
			ship.snapTo(p.getX() + 0.5, p.getY() + SURFACE - draft, p.getZ() + 0.5, yaw, 0.0F);
			ship.setYHeadRot(yaw);
			ship.setYBodyRot(yaw);
			level.addFreshEntity(ship);
		}

		private void ships() {
			moor(ModEntities.CARRIER_SHIP, ShipEntity.DRAFT, -28, 44);
			moor(ModEntities.DESTROYER, ShipEntity.DRAFT, 14, 24);
			moor(ModEntities.DESTROYER, ShipEntity.DRAFT, 42, 24);
			moor(ModEntities.MISSILE_CRUISER, ShipEntity.DRAFT, 28, 70);
			moor(ModEntities.SUBMARINE, SubmarineEntity.SURFACE_DRAFT, 81, 22);
			moor(ModEntities.ASW_BOAT, AswBoatEntity.DRAFT, -76, 26);
		}

		private void navySoldiers() {
			for (int[] tower : new int[][] {{-98, -82}, {98, -82}, {-98, -10}, {98, -10}}) {
				soldier(SoldierEntity.Role.SNIPER, tower[0], 10, tower[1], 24);
			}
			soldier(SoldierEntity.Role.RIFLEMAN, -7, 0, -83, 9);
			soldier(SoldierEntity.Role.RIFLEMAN, 7, 0, -83, 9);
			soldier(SoldierEntity.Role.GUNNER, 0, 0, -70, 9);
			for (int f : new int[] {-56, 0, 56}) {
				soldier(SoldierEntity.Role.RIFLEMAN, f, 0, 30, 8);
				soldier(SoldierEntity.Role.RIFLEMAN, f, 0, 62, 8);
			}
			for (int f : new int[] {-82, -38, 18, 50, 84}) {
				soldier(SoldierEntity.Role.RIFLEMAN, f, 0, -12, 10);
			}
			soldier(SoldierEntity.Role.GUNNER, -84, 0, -43, 9);
			soldier(SoldierEntity.Role.GUNNER, -18, 0, -40, 9);
			soldier(SoldierEntity.Role.MEDIC, -40, 0, -43, 9);
			soldier(SoldierEntity.Role.GUNNER, 30, 0, -42, 9);
			soldier(SoldierEntity.Role.RIFLEMAN, 66, 0, -42, 9);
			soldier(SoldierEntity.Role.RIFLEMAN, 76, 0, -26, 9);
		}
	}
}
