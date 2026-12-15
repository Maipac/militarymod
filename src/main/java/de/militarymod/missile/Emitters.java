package de.militarymod.missile;

import de.militarymod.block.AirDefenseBlockEntity;
import de.militarymod.block.RadarStationBlockEntity;
import de.militarymod.block.SamSiteBlockEntity;
import de.militarymod.network.ModNetworking;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerBlockEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Loaded radar emitters (SAM sites, missile defense batteries, radar stations). The strike fighter's radar warning
 * receiver picks them up from far away, so they can be marked and attacked.
 */
public final class Emitters {
	public static final int SAM = 0;
	public static final int AIR_DEFENSE = 1;
	public static final int RADAR = 2;

	private static final Map<ResourceKey<Level>, Set<BlockPos>> SITES = new HashMap<>();

	private Emitters() {}

	public static void init() {
		ServerBlockEntityEvents.BLOCK_ENTITY_LOAD.register((be, level) -> {
			if (kind(be) >= 0) {
				SITES.computeIfAbsent(level.dimension(), k -> new HashSet<>()).add(be.getBlockPos().immutable());
			}
		});
		ServerBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register((be, level) -> {
			Set<BlockPos> set = SITES.get(level.dimension());
			if (set != null && kind(be) >= 0) {
				set.remove(be.getBlockPos());
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> SITES.clear());
	}

	private static int kind(BlockEntity be) {
		if (be instanceof SamSiteBlockEntity) {
			return SAM;
		}
		if (be instanceof AirDefenseBlockEntity) {
			return AIR_DEFENSE;
		}
		if (be instanceof RadarStationBlockEntity) {
			return RADAR;
		}
		return -1;
	}

	/** Emitters within {@code range} blocks (horizontally) of {@code c}. */
	public static List<ModNetworking.RadarEmitter> around(ServerLevel level, Vec3 c, double range) {
		List<ModNetworking.RadarEmitter> out = new ArrayList<>();
		Set<BlockPos> set = SITES.get(level.dimension());
		if (set == null) {
			return out;
		}
		Iterator<BlockPos> it = set.iterator();
		while (it.hasNext()) {
			BlockPos pos = it.next();
			double dx = pos.getX() + 0.5 - c.x;
			double dz = pos.getZ() + 0.5 - c.z;
			if (dx * dx + dz * dz > range * range || !level.isLoaded(pos)) {
				continue;
			}
			BlockEntity be = level.getBlockEntity(pos);
			int kind = be == null ? -1 : kind(be);
			if (kind < 0) {
				it.remove(); // destroyed without an unload event
				continue;
			}
			int radius;
			boolean active;
			if (be instanceof SamSiteBlockEntity sam) {
				radius = SamSiteBlockEntity.ENGAGE_RANGE;
				active = sam.active();
			} else if (be instanceof AirDefenseBlockEntity ad) {
				radius = AirDefenseBlockEntity.PROTECTED_RADIUS;
				active = ad.ammo() > 0;
			} else {
				radius = be instanceof RadarStationBlockEntity radar ? radar.range() : RadarStationBlockEntity.RANGE;
				active = true;
			}
			out.add(new ModNetworking.RadarEmitter(kind, pos, radius, active));
			if (out.size() >= 64) {
				break;
			}
		}
		return out;
	}
}
