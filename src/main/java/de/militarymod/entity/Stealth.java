package de.militarymod.entity;

import net.minecraft.world.entity.Entity;

/**
 * Radar signature of aircraft. A radar of range R only picks up an entity within {@code R * signature}; SAM sites also
 * need a lot longer to lock on to a small signature. Ordinary aircraft have the signature 1.
 */
public final class Stealth {
	/** The spy plane is built from composites and flies high: radars see it only at a quarter of their range. */
	public static final double SPY_PLANE = 0.25;

	private Stealth() {}

	public static double signature(Entity e) {
		return e instanceof SpyPlaneEntity ? SPY_PLANE : 1.0;
	}

	/** Range at which a radar of range {@code radarRange} detects {@code e}. */
	public static double detectionRange(Entity e, double radarRange) {
		return radarRange * signature(e);
	}

	/** Time a seeker needs to lock on to {@code e}, given the time it needs for a normal aircraft. */
	public static int lockTicks(Entity e, int base) {
		return (int) Math.ceil(base / signature(e));
	}
}
