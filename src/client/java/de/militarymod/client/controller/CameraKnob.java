package de.militarymod.client.controller;

/**
 * The CH5 knob sets the camera angle, but only while it is being turned, so the mouse still works, and a knob that
 * only flickers by a step or two does nothing.
 */
public final class CameraKnob {
	/** The knob must move this far before it takes over the camera ... */
	public static final float START = 0.04F;
	/** ... and then it is followed as long as it moves by more than this per tick. */
	public static final float STEP = 0.01F;
	public static final int IDLE_TICKS = 20;
	public static final float RANGE = 80.0F;

	private float last = Float.NaN;
	private boolean follow;
	private int idle;

	public void reset() {
		last = Float.NaN;
		follow = false;
		idle = 0;
	}

	/** The camera angle the knob asks for this tick, or NaN when it asks for nothing. */
	public float pitch(float v) {
		if (Float.isNaN(last)) {
			last = v;
			return Float.NaN;
		}
		if (!follow) {
			// the anchor stays where it was, so that a slow turn adds up
			if (Math.abs(v - last) < START) {
				return Float.NaN;
			}
			follow = true;
		} else if (Math.abs(v - last) < STEP) {
			if (++idle > IDLE_TICKS) {
				follow = false;
				last = v;
			}
			return Float.NaN;
		}
		idle = 0;
		last = v;
		// clockwise looks up
		return -v * RANGE;
	}
}
