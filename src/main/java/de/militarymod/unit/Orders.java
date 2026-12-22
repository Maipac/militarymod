package de.militarymod.unit;

import de.militarymod.entity.Crewed;
import de.militarymod.entity.SoldierEntity;
import de.militarymod.world.MilitaryWorld;
import de.militarymod.world.WorldLayout;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** How a group of soldiers, some of them at the wheel of vehicles, carries out an order. */
public final class Orders {
	/** The area defended outside a city, around the spot pointed at. */
	private static final int DEFEND_RADIUS = 48;
	/** Room between vehicles sent to the same place. */
	private static final double LAND_SPACING = 8.0;
	private static final double SEA_SPACING = 30.0;

	private Orders() {}

	/** Who an order goes to: all the soldiers, and the vehicles some of them drive. */
	public record Group(List<SoldierEntity> soldiers, List<Crewed> vehicles) {
		/** The vehicles are those whose driver is one of the soldiers, the one nearest to {@code from} first (it leads). */
		public static Group of(List<SoldierEntity> soldiers, Vec3 from) {
			List<Crewed> vehicles = new ArrayList<>();
			for (SoldierEntity s : soldiers) {
				if (s.getVehicle() instanceof Crewed c && c.npcDriver() == s) {
					vehicles.add(c);
				}
			}
			vehicles.sort(Comparator.comparingDouble(c -> c.vehicle().distanceToSqr(from)));
			return new Group(soldiers, vehicles);
		}

		/** The vehicle a soldier rides in that takes part, or null for a soldier on foot (or in anything else). */
		@Nullable Crewed vehicleOf(SoldierEntity s) {
			return s.getVehicle() instanceof Crewed c && vehicles.contains(c) ? c : null;
		}

		/** The vehicle ahead in the column: the one before it of the same kind (ships do not follow jeeps). */
		@Nullable UUID ahead(Crewed vehicle) {
			for (int i = vehicles.indexOf(vehicle) - 1; i >= 0; i--) {
				if (vehicles.get(i).afloat() == vehicle.afloat()) {
					return vehicles.get(i).vehicle().getUUID();
				}
			}
			return null;
		}

		boolean leads(Crewed vehicle) {
			return ahead(vehicle) == null;
		}

		/** Where this vehicle stands when all of them are sent to {@code target}: side by side, across the way there. */
		BlockPos spread(Crewed vehicle, BlockPos target) {
			List<Crewed> same = vehicles.stream().filter(c -> c.afloat() == vehicle.afloat()).toList();
			int index = same.indexOf(vehicle);
			if (same.size() < 2 || index < 0) {
				return target;
			}
			Vec3 way = Vec3.atCenterOf(target).subtract(same.get(0).vehicle().position()).multiply(1.0, 0.0, 1.0);
			Vec3 across = way.lengthSqr() < 1.0 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(-way.z, 0.0, way.x).normalize();
			// 0, 1, -1, 2, -2, ...
			int place = index % 2 == 1 ? (index + 1) / 2 : -index / 2;
			Vec3 offset = across.scale(place * (vehicle.afloat() ? SEA_SPACING : LAND_SPACING));
			return target.offset((int) Math.round(offset.x), 0, (int) Math.round(offset.z));
		}
	}

	public static void follow(Player commander, Group group) {
		for (SoldierEntity s : group.soldiers()) {
			s.setOwner(commander.getUUID());
			Crewed c = group.vehicleOf(s);
			s.orderFollow(c == null ? null : group.ahead(c));
		}
	}

	/** The leading vehicle of each kind stays with {@code escorted}, the others behind it; soldiers on foot follow the commander. */
	static void escort(Player commander, Group group, Entity escorted) {
		for (SoldierEntity s : group.soldiers()) {
			s.setOwner(commander.getUUID());
			Crewed c = group.vehicleOf(s);
			if (c == null) {
				s.orderFollow();
			} else if (group.leads(c)) {
				s.orderEscort(escorted.getUUID());
			} else {
				s.orderFollow(group.ahead(c));
			}
		}
	}

	public static void hold(Group group) {
		group.soldiers().forEach(SoldierEntity::orderIdle);
	}

	public static void guard(Group group, BlockPos pos) {
		for (SoldierEntity s : group.soldiers()) {
			Crewed c = group.vehicleOf(s);
			s.orderGuard(c == null ? pos : group.spread(c, pos), SoldierEntity.DEFAULT_GUARD_RADIUS);
		}
	}

	public static void assault(Group group, BlockPos pos, @Nullable LivingEntity creature) {
		for (SoldierEntity s : group.soldiers()) {
			Crewed c = group.vehicleOf(s);
			s.orderAssault(c == null ? pos : group.spread(c, pos), creature);
		}
	}

	public static void patrol(Group group, List<BlockPos> route) {
		for (SoldierEntity s : group.soldiers()) {
			Crewed c = group.vehicleOf(s);
			if (c == null || group.leads(c)) {
				s.orderPatrol(route);
			} else {
				// the first vehicle drives the route, the others stay behind it
				s.orderFollow(group.ahead(c));
			}
		}
	}

	/** What {@link #defend} came to: the city defended (null in open country), its middle and the posts taken. */
	public record Defence(WorldLayout.@Nullable City city, BlockPos center, List<BlockPos> posts) {}

	/**
	 * Defend a city of the Militärwelt, or else the area around {@code at}: vehicles take posts on a ring and look
	 * outwards, soldiers spread over the area, ships hold the water at the spot.
	 */
	public static Defence defend(ServerLevel level, Group group, BlockPos at) {
		WorldLayout.City city = MilitaryWorld.cityAt(level, at.getX(), at.getZ());
		BlockPos around = city == null ? at : new BlockPos(city.x, at.getY(), city.z);
		int area = city == null ? DEFEND_RADIUS : city.half + 16;
		BlockPos center = around.atY(groundLevel(level, around));
		List<BlockPos> posts = new ArrayList<>();
		List<Crewed> land = group.vehicles().stream().filter(c -> !c.afloat()).toList();
		double ring = Math.min(area * 0.6, 14.0 + 4.0 * land.size());
		List<SoldierEntity> walking = new ArrayList<>();
		for (SoldierEntity s : group.soldiers()) {
			Crewed c = group.vehicleOf(s);
			if (c == null) {
				walking.add(s);
			} else if (c.afloat()) {
				s.orderDefend(group.spread(c, at), at, 96);
			} else {
				double angle = Math.PI * 2.0 * land.indexOf(c) / land.size();
				BlockPos post = post(level, center, center.getX() + 0.5 + Math.cos(angle) * ring, center.getZ() + 0.5 + Math.sin(angle) * ring);
				posts.add(post);
				s.orderDefend(post, center, area);
			}
		}
		double reach = Math.min(area * 0.75, 8.0 + 8.0 * Math.sqrt(walking.size()));
		for (int i = 0; i < walking.size(); i++) {
			double angle = i * 2.39996;
			double r = reach * Math.sqrt((i + 0.5) / walking.size());
			BlockPos post = post(level, center, center.getX() + 0.5 + Math.cos(angle) * r, center.getZ() + 0.5 + Math.sin(angle) * r);
			posts.add(post);
			walking.get(i).orderDefend(post, center, area);
		}
		return new Defence(city, center, posts);
	}

	/** The height of the streets or fields around {@code at}, not that of the roofs. */
	private static int groundLevel(ServerLevel level, BlockPos at) {
		List<Integer> heights = new ArrayList<>();
		for (int dx = -16; dx <= 16; dx += 4) {
			for (int dz = -16; dz <= 16; dz += 4) {
				BlockPos column = at.offset(dx, 0, dz);
				if (level.isLoaded(column)) {
					heights.add(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ()));
				}
			}
		}
		if (heights.isEmpty()) {
			return at.getY();
		}
		heights.sort(Comparator.naturalOrder());
		return heights.get(heights.size() / 4);
	}

	/** A spot on the ground near x, z: about as high as the middle of the area, not on a roof or in the water. */
	private static BlockPos post(ServerLevel level, BlockPos center, double x, double z) {
		for (int r = 0; r <= 8; r++) {
			for (int k = 0; k < (r == 0 ? 1 : 8); k++) {
				double angle = k * Math.PI / 4.0;
				BlockPos column = BlockPos.containing(x + Math.cos(angle) * r * 1.5, center.getY(), z + Math.sin(angle) * r * 1.5);
				if (!level.isLoaded(column)) {
					continue;
				}
				BlockPos spot = column.atY(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ()));
				if (Math.abs(spot.getY() - center.getY()) <= 4 && level.getFluidState(spot.below()).isEmpty()) {
					return spot;
				}
			}
		}
		return BlockPos.containing(x, center.getY(), z);
	}

	/** A glitter where the order leads. */
	public static void marker(ServerLevel level, List<BlockPos> points) {
		for (BlockPos p : points) {
			level.sendParticles(ParticleTypes.END_ROD, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 12, 0.3, 0.8, 0.3, 0.02);
		}
	}

	/** The vehicles that have heard the order. */
	public static void acknowledge(ServerLevel level, Group group) {
		for (Crewed vehicle : group.vehicles()) {
			Entity e = vehicle.vehicle();
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, e.getX(), e.getY() + e.getBbHeight() + 0.8, e.getZ(), 8, 0.8, 0.3, 0.8, 0.0);
		}
	}
}
