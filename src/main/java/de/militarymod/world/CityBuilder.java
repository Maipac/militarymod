package de.militarymod.world;

import static de.militarymod.world.Blox.G;
import static de.militarymod.world.Blox.concrete;
import static de.militarymod.world.Blox.of;

import de.militarymod.block.ModBlocks;
import de.militarymod.block.SamSiteBlockEntity;
import de.militarymod.block.SentryTurretBlockEntity;
import de.militarymod.entity.ModEntities;
import de.militarymod.entity.SoldierEntity;
import de.militarymod.entity.TankEntity;
import de.militarymod.team.Team;
import java.util.SplittableRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Lays out one city in one chunk: streets and sidewalks, then every lot that reaches into it, then its people. */
final class CityBuilder {
	private CityBuilder() {}

	/** The side that holds occupied cities. */
	static final Team ENEMY = Team.RED;

	private static final int SIDE_ROAD = 3;

	static void build(Canvas canvas, WorldLayout.City city, boolean liberated) {
		if (!canvas.touches(city.x - city.half - 8, city.z - city.half - 8, city.x + city.half + 8, city.z + city.half + 8)) {
			return;
		}
		CityPlan plan = CityPlan.of(city);
		streets(canvas, city);
		parkedCars(canvas, city);
		for (CityPlan.Lot lot : plan.lots) {
			if (canvas.touches(lot.x0() - 4, lot.z0() - 4, lot.x1() + 4, lot.z1() + 4)) {
				lot(canvas, city, lot);
			}
		}
		if (plan.garrison != null) {
			commandPost(canvas, plan.garrison.post(), liberated ? null : ENEMY);
			if (!liberated) {
				garrison(canvas, plan.garrison);
			}
		}
		if (!city.occupied) {
			townsfolk(canvas, city);
		}
	}

	private static void lot(Canvas canvas, WorldLayout.City city, CityPlan.Lot lot) {
		Frame f = new Frame(canvas, lot.x0(), lot.z0(), lot.x1(), lot.z1(), lot.front());
		SplittableRandom random = new SplittableRandom(lot.seed());
		switch (lot.use()) {
			case PLAZA -> Outdoors.plaza(f, random);
			case SQUARE -> Outdoors.square(f, random);
			case TOWER -> Buildings.tower(f, random, lot.floors(), lot.enterable());
			case MIDRISE -> Buildings.midrise(f, random, lot.floors(), lot.enterable());
			case TOWNHOUSE -> Buildings.townhouse(f, random, lot.floors(), lot.enterable());
			case HOUSE -> Buildings.house(f, random, city.style == WorldLayout.Style.AMERICAN, lot.enterable());
			case PARK -> Outdoors.park(f, random);
			case PARKING -> Outdoors.parkingLot(f, random);
			case MARKET -> Landmarks.market(f, random);
			case GAS -> Landmarks.gasStation(f, random);
			case POLICE -> Landmarks.police(f, random);
			case HOSPITAL -> Landmarks.hospital(f, random);
			case WAREHOUSE -> Landmarks.warehouse(f, random);
			case CHURCH -> Landmarks.church(f, random);
			case TOWNHALL -> Landmarks.townHall(f, random, city.style == WorldLayout.Style.AMERICAN);
			case WATERTOWER -> Landmarks.waterTower(f);
			case TVTOWER -> Landmarks.tvTower(f);
			case COURTYARD -> {
				if (f.w >= 7 && f.d >= 7) {
					Outdoors.tree(canvas, f.wx(f.w / 2, f.d / 2), f.wz(f.w / 2, f.d / 2), random);
				}
			}
		}
	}

	// ------------------------------------------------------------------ streets

	private static void streets(Canvas canvas, WorldLayout.City city) {
		int p = city.period;
		boolean american = city.style == WorldLayout.Style.AMERICAN;
		for (int x = canvas.minX; x <= canvas.maxX; x++) {
			for (int z = canvas.minZ; z <= canvas.maxZ; z++) {
				int u = x - city.x;
				int v = z - city.z;
				if (Math.abs(u) > city.half + p || Math.abs(v) > city.half + p) {
					continue;
				}
				int ku = Math.floorDiv(u + p / 2, p);
				int kv = Math.floorDiv(v + p / 2, p);
				int du = u - ku * p;
				int dv = v - kv * p;
				int bu = Math.floorDiv(u, p);
				int bv = Math.floorDiv(v, p);
				boolean nearU = Math.abs(du) <= city.streetHalf(ku);
				boolean nearV = Math.abs(dv) <= city.streetHalf(kv);
				int roadU = ku == 0 ? WorldLayout.ROAD_HALF : SIDE_ROAD;
				int roadV = kv == 0 ? WorldLayout.ROAD_HALF : SIDE_ROAD;
				BlockState surface = null;
				boolean lamp = false;
				if (nearU && nearV) {
					if (!(city.block(ku - 1, kv - 1) || city.block(ku, kv - 1) || city.block(ku - 1, kv) || city.block(ku, kv))) {
						continue;
					}
					boolean onU = Math.abs(du) <= roadU;
					boolean onV = Math.abs(dv) <= roadV;
					if (onU && onV) {
						surface = road(american, ku == 0 || kv == 0, x, z);
					} else if (onU || onV) {
						// crosswalk stripes where a sidewalk carries on across the other street
						boolean stripe = american && Math.floorMod(onU ? du : dv, 2) == 0;
						surface = stripe ? concrete(DyeColor.WHITE) : road(american, ku == 0 || kv == 0, x, z);
					} else {
						surface = sidewalk(american, x, z);
					}
				} else if (nearU && (city.block(ku - 1, bv) || city.block(ku, bv))) {
					if (Math.abs(du) > roadU) {
						surface = sidewalk(american, x, z);
						lamp = Math.abs(du) == roadU + 1 && Math.floorMod(v, 14) == 7;
					} else if (ku == 0) {
						surface = RoadBuilder.asphalt(du, z);
					} else {
						surface = american && du == 0 && Math.floorMod(v, 6) < 3 ? concrete(DyeColor.YELLOW) : road(american, false, x, z);
					}
				} else if (nearV && (city.block(bu, kv - 1) || city.block(bu, kv))) {
					if (Math.abs(dv) > roadV) {
						surface = sidewalk(american, x, z);
						lamp = Math.abs(dv) == roadV + 1 && Math.floorMod(u, 14) == 7;
					} else if (kv == 0) {
						surface = RoadBuilder.asphalt(dv, x);
					} else {
						surface = american && dv == 0 && Math.floorMod(u, 6) < 3 ? concrete(DyeColor.YELLOW) : road(american, false, x, z);
					}
				}
				if (surface == null) {
					continue;
				}
				canvas.set(x, G - 1, z, surface);
				canvas.fill(x, G, z, x, G + 4, z, Blox.AIR);
				if (lamp) {
					Outdoors.lamp(canvas, x, z, !american);
				}
			}
		}
	}

	private static BlockState road(boolean american, boolean avenue, int x, int z) {
		if (american || avenue) {
			return concrete(DyeColor.GRAY);
		}
		int mixed = Math.floorMod(x * 31 + z * 57 + x * z, 9);
		return of(mixed < 2 ? Blocks.ANDESITE : Blocks.COBBLESTONE);
	}

	private static BlockState sidewalk(boolean american, int x, int z) {
		if (american) {
			return of(Blocks.SMOOTH_STONE);
		}
		return of(Math.floorMod(x * 13 + z * 7 + x * z, 11) == 0 ? Blocks.ANDESITE : Blocks.STONE_BRICKS);
	}

	/** Cars at the kerb of the side streets. */
	private static void parkedCars(Canvas canvas, WorldLayout.City city) {
		int p = city.period;
		int reach = city.half / p + 1;
		for (int k = -reach; k <= reach; k++) {
			if (k == 0) {
				continue;
			}
			for (int b = -reach; b < reach; b++) {
				if (!city.block(k - 1, b) && !city.block(k, b)) {
					continue;
				}
				for (int slot = 0; slot < 2; slot++) {
					long hash = WorldLayout.mix(city.seed, k, b * 2L + slot, 71);
					if (Math.floorMod(hash, 100) >= (city.occupied ? 8 : 24)) {
						continue;
					}
					int along = b * p + 8 + slot * (p / 2 - 7);
					boolean positive = (hash & 256) != 0;
					SplittableRandom random = new SplittableRandom(hash);
					// on the north-south street
					int x = city.x + k * p + (positive ? 2 : -3);
					int z = city.z + along;
					if (canvas.touches(x, z, x + 1, z + 3)) {
						Outdoors.car(canvas, x, z, positive ? Direction.NORTH : Direction.SOUTH, random);
					}
					// and on the east-west street, if there is one here
					if ((hash & 512) != 0 && (city.block(b, k - 1) || city.block(b, k))) {
						int ex = city.x + along;
						int ez = city.z + k * p + (positive ? 2 : -3);
						if (canvas.touches(ex, ez, ex + 3, ez + 1)) {
							Outdoors.car(canvas, ex, ez, positive ? Direction.EAST : Direction.WEST, new SplittableRandom(hash >>> 1));
						}
					}
				}
			}
		}
	}

	// ------------------------------------------------------------------ the enemy

	private static DyeColor dye(Team team) {
		return team == null ? DyeColor.WHITE : switch (team) {
			case RED -> DyeColor.RED;
			case BLUE -> DyeColor.BLUE;
			case GREEN -> DyeColor.GREEN;
			case YELLOW -> DyeColor.YELLOW;
		};
	}

	/** The cloth of the flag over a command post, in the colour of whoever holds the city (white once it is free). */
	static Iterable<BlockPos> flagCloth(BlockPos post) {
		return BlockPos.betweenClosed(post.offset(1, 7, 0), post.offset(4, 9, 0));
	}

	static BlockState flag(Team team) {
		return Blox.wool(dye(team));
	}

	private static void commandPost(Canvas canvas, BlockPos post, Team team) {
		if (!canvas.touches(post.getX() - 6, post.getZ() - 6, post.getX() + 6, post.getZ() + 6)) {
			return;
		}
		int px = post.getX();
		int pz = post.getZ();
		// a low ring of sandbags, open to all four sides
		for (int dx = -4; dx <= 4; dx++) {
			for (int dz = -4; dz <= 4; dz++) {
				int ring = Math.max(Math.abs(dx), Math.abs(dz));
				canvas.set(px + dx, G - 1, pz + dz, of(Blocks.COARSE_DIRT));
				if (ring == 4 && Math.abs(dx) > 1 && Math.abs(dz) > 1 || ring == 4 && Math.abs(dx) == 4 && Math.abs(dz) == 4) {
					canvas.set(px + dx, G, pz + dz, of(Blocks.SMOOTH_SANDSTONE_SLAB));
				}
			}
		}
		canvas.fill(px, G, pz, px, G + 9, pz, of(Blocks.STONE_BRICK_WALL));
		for (BlockPos cloth : flagCloth(post)) {
			canvas.set(cloth.getX(), cloth.getY(), cloth.getZ(), flag(team));
		}
		canvas.set(px - 2, G, pz - 2, of(Blocks.LODESTONE));
		canvas.set(px - 1, G, pz - 2, of(Blocks.CARTOGRAPHY_TABLE));
		canvas.set(px - 2, G + 1, pz - 2, of(Blocks.LANTERN));
		if (team != null) {
			canvas.loot(px + 2, G, pz - 2, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH), Blox.COMMAND, post.asLong());
		}
	}

	private static void garrison(Canvas canvas, CityPlan.Garrison garrison) {
		for (CityPlan.Guard guard : garrison.guards()) {
			BlockPos at = guard.pos();
			SoldierEntity soldier = canvas.create(ModEntities.SOLDIER, at.getX(), at.getY(), at.getZ(), 0.0F);
			if (soldier == null) {
				continue;
			}
			soldier.setup(ENEMY, SoldierEntity.Role.values()[guard.role()]);
			soldier.setGarrison(true);
			soldier.orderGuard(at, guard.radius());
			canvas.add(soldier);
		}
		for (CityPlan.Gun gun : garrison.guns()) {
			sentry(canvas, gun);
		}
		for (BlockPos at : garrison.tanks()) {
			TankEntity tank = canvas.create(ModEntities.TANK, at.getX(), at.getY(), at.getZ(), 0.0F);
			if (tank != null) {
				tank.setGarrison(ENEMY);
				canvas.add(tank);
			}
		}
		for (BlockPos at : garrison.sams()) {
			if (!canvas.touches(at.getX() - 2, at.getZ() - 2, at.getX() + 2, at.getZ() + 2)) {
				continue;
			}
			canvas.fill(at.getX() - 1, G - 1, at.getZ() - 1, at.getX() + 1, G - 1, at.getZ() + 1, of(Blocks.STONE_BRICKS));
			if (canvas.inside(at.getX(), at.getZ())) {
				canvas.set(at.getX(), at.getY(), at.getZ(), of(ModBlocks.SAM_SITE));
				if (canvas.level.getBlockEntity(at) instanceof SamSiteBlockEntity sam) {
					sam.setupBase(ENEMY, SamSiteBlockEntity.CAPACITY);
				}
			}
		}
	}

	/** A raised sentry gun behind sandbags at a checkpoint. */
	private static void sentry(Canvas canvas, CityPlan.Gun gun) {
		BlockPos at = gun.pos();
		if (!canvas.touches(at.getX() - 2, at.getZ() - 2, at.getX() + 2, at.getZ() + 2)) {
			return;
		}
		Direction out = gun.outwards();
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				canvas.set(at.getX() + dx, at.getY(), at.getZ() + dz, of(Blocks.STONE_BRICKS));
				if ((dx != 0 || dz != 0) && dx * out.getStepX() + dz * out.getStepZ() >= 0) {
					canvas.set(at.getX() + dx, at.getY() + 1, at.getZ() + dz, of(Blocks.SMOOTH_SANDSTONE_SLAB));
				}
			}
		}
		if (canvas.inside(at.getX(), at.getZ())) {
			BlockPos turret = at.above();
			canvas.set(turret.getX(), turret.getY(), turret.getZ(), of(ModBlocks.SENTRY_TURRET));
			if (canvas.level.getBlockEntity(turret) instanceof SentryTurretBlockEntity be) {
				be.setupOutpost(ENEMY, 128);
			}
		}
	}

	// ------------------------------------------------------------------ townsfolk

	private static void townsfolk(Canvas canvas, WorldLayout.City city) {
		int count = switch (city.kind) {
			case METROPOLIS -> 14;
			case CITY -> 9;
			default -> 5;
		};
		int p = city.period;
		for (int n = 0; n < count; n++) {
			// on the sidewalks near the middle
			long hash = WorldLayout.mix(city.seed, n, 0, 81);
			int k = (int) Math.floorMod(hash, 5L) - 2;
			int x = city.x + k * p + (k == 0 ? 6 : 4);
			int z = city.z + (int) Math.floorMod(hash >>> 8, (long) p * 3) - p * 3 / 2;
			Villager villager = canvas.create(EntityTypes.VILLAGER, x, G, z, 0.0F);
			if (villager != null && canvas.get(x, G, z).isAir()) {
				canvas.add(villager);
			}
		}
	}
}
