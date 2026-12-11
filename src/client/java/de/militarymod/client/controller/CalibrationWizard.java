package de.militarymod.client.controller;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Walks through the calibration without knowing which axis is which: for each channel the pilot moves the matching
 * stick, switch or knob, and the wizard picks the axis that moved the most. The end position the pilot leaves the
 * control in (for sticks the last extreme reached) tells which direction is positive. Free of any Minecraft code.
 */
public final class CalibrationWizard {
	/** An axis has to move at least this far for a stick or a knob (the full travel is about 2). */
	public static final float MIN_RANGE = 0.8F;
	/** A switch only jumps between two positions, which may be close together on a cheap radio. */
	public static final float MIN_RANGE_SWITCH = 0.3F;
	private static final int CENTER_SAMPLES = 10;
	private static final float EXTREME = 0.15F;

	/** A step is the middle position of the sticks (null channel) or one channel. */
	private record Step(Channel channel) {}

	private final Calibration result;
	private final List<Step> steps = new ArrayList<>();
	private final Deque<float[]> recent = new ArrayDeque<>();
	private float[] centerRaw = new float[0];
	private int step;
	private int ticks;
	private float[] lo = new float[0];
	private float[] hi = new float[0];
	private int[] lastLo = new int[0];
	private int[] lastHi = new int[0];
	private float[] now = new float[0];

	/** The whole calibration; the old values are discarded. */
	public CalibrationWizard(Calibration base) {
		this.result = base.copy();
		for (Channel c : Channel.values()) {
			Calibration.Axis a = result.axis(c);
			a.index = -1;
		}
		steps.add(new Step(null));
		for (Channel c : Channel.values()) {
			steps.add(new Step(c));
		}
	}

	/** Only one channel again; everything else stays as it was. */
	public CalibrationWizard(Calibration base, Channel only) {
		this.result = base.copy();
		result.axis(only).index = -1;
		if (only.sprung()) {
			steps.add(new Step(null));
		}
		steps.add(new Step(only));
	}

	public Calibration result() {
		return result;
	}

	public boolean finished() {
		return step >= steps.size();
	}

	public int stepNumber() {
		return Math.min(step + 1, steps.size());
	}

	public int stepCount() {
		return steps.size();
	}

	/** The channel that is being calibrated, or null for the middle position step (and when finished). */
	public Channel channel() {
		return finished() ? null : steps.get(step).channel();
	}

	public boolean centerStep() {
		return !finished() && steps.get(step).channel() == null;
	}

	/** Feed the current raw axis values; call once per tick. */
	public void tick(float[] raw) {
		if (finished()) {
			return;
		}
		if (raw.length != lo.length) {
			begin(raw);
		}
		ticks++;
		now = raw.clone();
		recent.addLast(now);
		while (recent.size() > CENTER_SAMPLES) {
			recent.removeFirst();
		}
		for (int i = 0; i < raw.length; i++) {
			if (raw[i] < lo[i]) {
				lo[i] = raw[i];
			}
			if (raw[i] > hi[i]) {
				hi[i] = raw[i];
			}
			float range = hi[i] - lo[i];
			if (range > MIN_RANGE_SWITCH) {
				if (raw[i] >= hi[i] - EXTREME * range) {
					lastHi[i] = ticks;
				}
				if (raw[i] <= lo[i] + EXTREME * range) {
					lastLo[i] = ticks;
				}
			}
		}
	}

	private void begin(float[] raw) {
		lo = raw.clone();
		hi = raw.clone();
		lastLo = new int[raw.length];
		lastHi = new int[raw.length];
		now = raw.clone();
		ticks = 0;
		recent.clear();
	}

	private void restartStep() {
		lo = new float[0];
		hi = new float[0];
		if (now.length > 0) {
			begin(now);
		}
	}

	/** The axis that moved the most in this step and is not used by another channel; -1 if nothing moved. */
	public int candidate() {
		Channel c = channel();
		if (c == null) {
			return -1;
		}
		int best = -1;
		float bestRange = 0.0F;
		for (int i = 0; i < lo.length; i++) {
			if (result.axisTaken(i, c)) {
				continue;
			}
			float range = hi[i] - lo[i];
			if (range > bestRange) {
				bestRange = range;
				best = i;
			}
		}
		return bestRange >= 0.15F ? best : -1;
	}

	/** How far the candidate has moved, 0..2. */
	public float candidateRange() {
		int i = candidate();
		return i < 0 ? 0.0F : hi[i] - lo[i];
	}

	public boolean canAdvance() {
		if (finished()) {
			return false;
		}
		if (centerStep()) {
			return now.length > 0 && !recent.isEmpty();
		}
		Channel c = channel();
		return candidate() >= 0 && candidateRange() >= (c.isSwitch() ? MIN_RANGE_SWITCH : MIN_RANGE);
	}

	/** Takes over what was measured in this step; false if there was not enough movement yet. */
	public boolean advance() {
		if (!canAdvance()) {
			return false;
		}
		if (centerStep()) {
			centerRaw = new float[now.length];
			for (float[] sample : recent) {
				for (int i = 0; i < centerRaw.length && i < sample.length; i++) {
					centerRaw[i] += sample[i] / recent.size();
				}
			}
		} else {
			Channel c = channel();
			int i = candidate();
			Calibration.Axis a = result.axis(c);
			a.index = i;
			a.min = lo[i];
			a.max = hi[i];
			a.invert = !c.isSwitch() && lastLo[i] > lastHi[i];
			if (c.sprung() && i < centerRaw.length) {
				a.center = Math.max(lo[i], Math.min(hi[i], centerRaw[i]));
			} else {
				// throttle, knob and switch do not spring back: their middle is the middle of the travel
				a.center = (lo[i] + hi[i]) / 2.0F;
			}
		}
		step++;
		restartStep();
		return true;
	}

	/** Leaves an optional channel unassigned. */
	public boolean skip() {
		Channel c = channel();
		if (c == null || !c.optional) {
			return false;
		}
		result.axis(c).index = -1;
		step++;
		restartStep();
		return true;
	}

	public boolean canSkip() {
		Channel c = channel();
		return c != null && c.optional;
	}

	/** Highest and lowest value seen for an axis in this step (for the display). */
	public float seenLow(int i) {
		return i < lo.length ? lo[i] : 0.0F;
	}

	public float seenHigh(int i) {
		return i < hi.length ? hi[i] : 0.0F;
	}
}
