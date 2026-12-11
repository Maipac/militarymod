package de.militarymod.client.controller;

/**
 * Finds where the sprung sticks rest. The middle of a cheap stick wanders (trim sliders, tired springs), so at the
 * start of every link the radio is watched for a moment: a stick that was still, and not far from the calibrated
 * middle, rests there, and that place is its middle for this flight.
 */
public final class RestFinder {
	/** How long the radio is watched (ticks). */
	public static final int TICKS = 12;
	/** A stick only counts when it was this still (raw units, the whole travel is 2). */
	public static final float STILL = 0.06F;
	/** ... and when it was no further than this share of the half travel from the calibrated middle. */
	public static final float NEAR = 0.40F;
	/** A device that has not reported yet reads exactly 0 on every axis; so many ticks of that are not counted. */
	public static final int SILENT_TICKS = 40;

	private int left;
	private int count;
	private float[] sum = new float[0];
	private float[] lo = new float[0];
	private float[] hi = new float[0];
	private boolean moved;
	private int silent;

	/** Starts watching (a new link). */
	public void start() {
		left = TICKS;
		count = 0;
		moved = false;
		silent = 0;
	}

	public boolean running() {
		return left > 0;
	}

	/** Did the middle of a stick move noticeably? */
	public boolean moved() {
		return moved;
	}

	/** One tick of readings. When the time is up, the resting places go into {@code cal}; returns true then. */
	public boolean add(float[] raw, Calibration cal) {
		if (left <= 0) {
			return false;
		}
		if (count == 0 && silent < SILENT_TICKS && allZero(raw)) {
			// the device has not sent anything yet: wait for the first real reading
			silent++;
			return false;
		}
		if (sum.length != raw.length) {
			sum = new float[raw.length];
			lo = new float[raw.length];
			hi = new float[raw.length];
			count = 0;
			left = TICKS;
		}
		for (int i = 0; i < raw.length; i++) {
			Channel ch = cal.channelOf(i);
			float v = ch == null ? raw[i] : cal.axis(ch).unwrap(raw[i]);
			if (count == 0) {
				sum[i] = 0.0F;
				lo[i] = v;
				hi[i] = v;
			}
			sum[i] += v;
			lo[i] = Math.min(lo[i], v);
			hi[i] = Math.max(hi[i], v);
		}
		count++;
		if (--left > 0) {
			return false;
		}
		moved = false;
		for (Channel c : Channel.values()) {
			Calibration.Axis a = cal.axis(c);
			if (!c.sprung() || !a.assigned() || a.index >= raw.length) {
				continue;
			}
			float avg = sum[a.index] / count;
			float off = Math.abs(a.scaleUnwrapped(avg));
			if (hi[a.index] - lo[a.index] <= STILL && off <= NEAR) {
				a.rest = Math.max(a.min, Math.min(a.max, avg));
				moved |= off > 0.01F;
			}
		}
		return true;
	}

	private static boolean allZero(float[] raw) {
		for (float v : raw) {
			if (v != 0.0F) {
				return false;
			}
		}
		return true;
	}
}
