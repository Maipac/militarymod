package de.militarymod.world;

import static de.militarymod.world.Blox.G;
import static de.militarymod.world.Blox.concrete;
import static de.militarymod.world.Blox.of;

import java.util.List;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.state.BlockState;

/** The highways between the cities: asphalt with lane lines, gravel shoulders, bridges over water, lamps near towns. */
final class RoadBuilder {
	private RoadBuilder() {}

	/** The surface of a two-lane-each-way road at the signed distance {@code offset} from its centre line. */
	static BlockState asphalt(int offset, int along) {
		int a = Math.abs(offset);
		if (a == 0) {
			return concrete(DyeColor.YELLOW);
		}
		if (a == WorldLayout.ROAD_HALF || a == 3 && Math.floorMod(along, 8) < 4) {
			return concrete(DyeColor.WHITE);
		}
		return concrete(DyeColor.GRAY);
	}

	static void build(Canvas canvas, WorldLayout layout) {
		List<WorldLayout.Road> roads = layout.roadsNear(canvas.minX, canvas.minZ, canvas.maxX, canvas.maxZ, WorldLayout.ROAD_HALF + 2);
		if (roads.isEmpty()) {
			return;
		}
		int shoulder = WorldLayout.ROAD_HALF + 1;
		for (int x = canvas.minX; x <= canvas.maxX; x++) {
			for (int z = canvas.minZ; z <= canvas.maxZ; z++) {
				WorldLayout.Road eastWest = null;
				WorldLayout.Road northSouth = null;
				WorldLayout.Road edge = null;
				for (WorldLayout.Road road : roads) {
					int offset = road.offset(x, z, shoulder);
					if (offset == Integer.MIN_VALUE) {
						continue;
					}
					if (Math.abs(offset) > WorldLayout.ROAD_HALF) {
						edge = road;
					} else if (road.alongX()) {
						eastWest = road;
					} else {
						northSouth = road;
					}
				}
				if (eastWest == null && northSouth == null && edge == null) {
					continue;
				}
				boolean water = layout.water(x, z);
				if (eastWest != null || northSouth != null) {
					BlockState surface;
					if (eastWest != null && northSouth != null) {
						surface = concrete(DyeColor.GRAY);
					} else {
						WorldLayout.Road road = eastWest != null ? eastWest : northSouth;
						int offset = road.offset(x, z, shoulder);
						surface = asphalt(offset, road.alongX() ? x : z);
					}
					canvas.set(x, G - 1, z, surface);
					canvas.fill(x, G, z, x, G + 5, z, Blox.AIR);
					if (water) {
						pillar(canvas, layout, x, z, eastWest != null ? eastWest : northSouth);
					}
				} else {
					canvas.set(x, G - 1, z, of(water ? Blocks.SMOOTH_STONE : Blocks.GRAVEL));
					canvas.fill(x, G, z, x, G + 5, z, Blox.AIR);
					int along = edge.alongX() ? x : z;
					if (water) {
						boolean alongX = edge.alongX();
						canvas.set(x, G, z, of(Blocks.IRON_BARS).setValue(CrossCollisionBlock.EAST, alongX).setValue(CrossCollisionBlock.WEST, alongX)
							.setValue(CrossCollisionBlock.NORTH, !alongX).setValue(CrossCollisionBlock.SOUTH, !alongX));
					}
					boolean nearTown = false;
					WorldLayout.City city = layout.cellAt(x, z).city();
					if (city != null && city.contains(x, z, 160) && !city.contains(x, z, 0)) {
						nearTown = true;
					}
					if (nearTown && Math.floorMod(along, 24) == 12) {
						Outdoors.lamp(canvas, x, z, false);
					}
				}
			}
		}
	}

	/** A bridge pier every 16 blocks, under the middle of the deck. */
	private static void pillar(Canvas canvas, WorldLayout layout, int x, int z, WorldLayout.Road road) {
		int along = road.alongX() ? x : z;
		int offset = road.offset(x, z, WorldLayout.ROAD_HALF);
		if (Math.floorMod(along, 16) < 2 && Math.abs(offset) <= 2) {
			int floor = WorldLayout.SURFACE_Y - 1 - layout.depth(x, z);
			canvas.fill(x, floor, z, x, G - 2, z, of(Blocks.STONE_BRICKS));
		}
	}
}
