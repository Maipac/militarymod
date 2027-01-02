package de.militarymod.missile;

import de.militarymod.block.AirDefenseBlockEntity;
import de.militarymod.block.CramBlockEntity;
import de.militarymod.block.RadarStationBlockEntity;
import de.militarymod.block.SamSiteBlockEntity;
import de.militarymod.block.SentryTurretBlockEntity;
import de.militarymod.network.ModNetworking;
import java.util.ArrayList;
import java.util.Comparator;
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
 * Loaded radar emitters and defence towers (SAM sites, missile defense batteries, radar stations, MG turrets, C-RAMs).
 * The strike fighter's radar warning receiver picks them up from far away, so they can be marked and attacked; radar
 * stations and radar vehicles show the towers among them as contacts.
 */
public final class Emitters {
	public static final int SAM = 0;
	public static final int AIR_DEFENSE = 1;
	public static final int RADAR = 2;
	public static final int SENTRY = 3;
	public static final int CRAM = 4;
	/** Most emitters one strike radar picture carries. */
	private static final int MAX_EMITTERS = 64;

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
		if (be instanceof SentryTurretBlockEntity) {
			return SENTRY;
		}
		if (be instanceof CramBlockEntity) {
			return CRAM;
		}
		return -1;
	}

	/** Loaded emitters and towers within {@code range} blocks (horizontally) of {@code c}, the nearest first. */
	private static List<BlockEntity> loaded(ServerLevel level, Vec3 c, double range) {
		List<BlockEntity> out = new ArrayList<>();
		Set<BlockPos> set = SITES.get(level.dimension());
		if (set == null) {
			return out;
		}
		Iterator<BlockPos> it = set.iterator();
		while (it.hasNext()) {
			BlockPos pos = it.next();
			if (distanceSqr(pos, c) > range * range || !level.isLoaded(pos)) {
				continue;
			}
			BlockEntity be = level.getBlockEntity(pos);
			if (be == null || kind(be) < 0) {
				it.remove(); // destroyed without an unload event
				continue;
			}
			out.add(be);
		}
		out.sort(Comparator.comparingDouble(be -> distanceSqr(be.getBlockPos(), c)));
		return out;
	}

	private static double distanceSqr(BlockPos pos, Vec3 c) {
		double dx = pos.getX() + 0.5 - c.x;
		double dz = pos.getZ() + 0.5 - c.z;
		return dx * dx + dz * dz;
	}

	/** The defence towers (no radar stations) within {@code range} blocks of {@code c}, the nearest first. */
	public static List<BlockEntity> towers(ServerLevel level, Vec3 c, double range) {
		List<BlockEntity> out = loaded(level, c, range);
		out.removeIf(be -> kind(be) == RADAR);
		return out;
	}

	/** Emitters within {@code range} blocks (horizontally) of {@code c}. */
	public static List<ModNetworking.RadarEmitter> around(ServerLevel level, Vec3 c, double range) {
		List<BlockEntity> found = loaded(level, c, range);
		// MG turrets stand around by the dozen: they must not push a SAM site off the picture
		found.sort(Comparator.comparingInt(be -> kind(be) == SENTRY ? 1 : 0));
		List<ModNetworking.RadarEmitter> out = new ArrayList<>();
		for (BlockEntity be : found) {
			int radius;
			boolean active;
			if (be instanceof SamSiteBlockEntity sam) {
				radius = SamSiteBlockEntity.ENGAGE_RANGE;
				active = sam.active();
			} else if (be instanceof AirDefenseBlockEntity ad) {
				radius = AirDefenseBlockEntity.PROTECTED_RADIUS;
				active = ad.ammo() > 0;
			} else if (be instanceof SentryTurretBlockEntity sentry) {
				radius = (int) SentryTurretBlockEntity.RANGE;
				active = sentry.ammo() > 0 && sentry.mode() != SentryTurretBlockEntity.MODE_OFF;
			} else if (be instanceof CramBlockEntity cram) {
				radius = (int) CramBlockEntity.RANGE;
				active = cram.ammo() > 0 && cram.mode() != CramBlockEntity.MODE_OFF;
			} else {
				radius = be instanceof RadarStationBlockEntity radar ? radar.range() : RadarStationBlockEntity.RANGE;
				active = true;
			}
			out.add(new ModNetworking.RadarEmitter(kind(be), be.getBlockPos(), radius, active));
			if (out.size() >= MAX_EMITTERS) {
				break;
			}
		}
		return out;
	}
}
