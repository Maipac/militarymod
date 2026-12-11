package de.militarymod.client.controller;

/**
 * The throttle stick does not spring back, so it rests wherever it was left. It is locked at the start of every
 * link and unlocks once it has been in the middle third (reconnaissance drone, falcon) or at the bottom (kamikaze
 * drone) - so that nothing sinks or races away without a touch.
 */
public final class Throttle {
	/** The reconnaissance drone holds its height while the throttle is this near the middle. */
	public static final float HOVER = 0.15F;
	public static final float UNLOCK_MIDDLE = 0.35F;
	public static final float UNLOCK_BOTTOM = -0.9F;

	private boolean free;

	public void reset() {
		free = false;
	}

	public boolean locked() {
		return !free;
	}

	/**
	 * The throttle the drone may use.
	 *
	 * @param bottomMode the stick is a speed with "bottom = off" (kamikaze drone), otherwise "middle = hold" 
	 * @param t the shaped throttle, -1..1
	 */
	public float use(boolean bottomMode, float t) {
		if (!free) {
			free = bottomMode ? t <= UNLOCK_BOTTOM : Math.abs(t) <= UNLOCK_MIDDLE;
		}
		if (!free) {
			return bottomMode ? -1.0F : 0.0F;
		}
		return t;
	}

	/** A wide band around the middle in which the reconnaissance drone holds its height. */
	public static float hover(float t) {
		float m = Math.abs(t);
		if (m <= HOVER) {
			return 0.0F;
		}
		return Math.copySign((m - HOVER) / (1.0F - HOVER), t);
	}
}
