package de.militarymod.entity;

import net.minecraft.world.entity.Entity;

/**
 * Radar signature of aircraft. A radar of range R only picks up an entity within {@code R * signature}; SAM sites also
 * need a lot longer to lock on to a small signature. Ordinary aircraft have the signature 1. The stealth bomber has the
 * signature 0: no radar, SAM site, air-defence vehicle, ship or enemy fighter ever sees it (see {@link #invisible}).
 * A submarine under water has the signature 0 as well (see {@link SubmarineEntity#radarSignature}).
 */
public final class Stealth {
	/** The spy plane is built from composites and flies high: radars see it only at a quarter of their range. */
	public static final double SPY_PLANE = 0.25;
	/** The flying wing of the stealth bomber reflects nothing: it cannot be detected or locked on to at all. */
	public static final double STEALTH_BOMBER = 0.0;
	/** The air superiority fighter is shaped and coated to be hard to see: a radar picks it up from a third of its range. */
	public static final double RAPTOR = 0.35;

	private Stealth() {}

	public static double signature(Entity e) {
		if (e instanceof SubmarineEntity sub) {
			return sub.radarSignature();
		}
		if (e instanceof StealthBomberEntity) {
			return STEALTH_BOMBER;
		}
		if (e instanceof RaptorEntity) {
			return RAPTOR;
		}
		return e instanceof SpyPlaneEntity ? SPY_PLANE : 1.0;
	}

	/** True for what no radar and no seeker can ever pick up. Always ask this before using {@link #detectionRange}. */
	public static boolean invisible(Entity e) {
		return signature(e) <= 0.0;
	}

	/** Range at which a radar of range {@code radarRange} detects {@code e}. */
	public static double detectionRange(Entity e, double radarRange) {
		return radarRange * signature(e);
	}

	/** Time a seeker needs to lock on to {@code e}, given the time it needs for a normal aircraft. */
	public static int lockTicks(Entity e, int base) {
		double signature = signature(e);
		return signature <= 0.0 ? Integer.MAX_VALUE : (int) Math.ceil(base / signature);
	}
}
