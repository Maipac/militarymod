package de.militarymod.client.controller;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Walks through the calibration without knowing which axis is which: for each channel the pilot moves the matching
 * stick, switch or knob, and the wizard picks the axis that moved the most. The end position the pilot leaves the
 * control in (for sticks the last extreme reached) tells which direction is positive. Free of any Minecraft code.
 * <p>
 * Some radios send readings that jump from one end of the range to the other in the middle of a stick's travel
 * (signed against unsigned bytes). The wizard follows each axis from tick to tick, takes such a jump out, and
 * remembers where the circle of readings has to be cut open ({@link Calibration.Axis#cut}).
 */
public final class CalibrationWizard {
	/** An axis has to move at least this far for a stick or a knob (the full travel is about 2). */
	public static final float MIN_RANGE = 0.8F;
	/** A switch only jumps between two positions, which may be close together on a cheap radio. */
	public static final float MIN_RANGE_SWITCH = 0.3F;
	private static final int CENTER_SAMPLES = 10;
	private static final float EXTREME = 0.15F;
	/**
	 * From one tick to the next a stick cannot travel this far (two thirds of the whole range): that is a wrap-around.
	 * A real jump is 2 minus the distance the stick moved in that tick, so it is found up to a third of the travel per tick.
	 */
	private static final float WRAP_JUMP = 1.3F;
	/**
	 * A travel as long as the whole circle has no place left to cut. A byte axis whose reading wraps in the middle of
	 * the travel leaves a gap of one step (0.008) between its two ends, which is enough.
	 */
	private static final float MAX_ARC = 1.999F;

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
	/** The previous reading and the number of wrap-arounds so far, per axis. */
	private float[] prev = new float[0];
	private int[] turns = new int[0];
	private boolean[] wrapped = new boolean[0];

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
		// a switch really does jump from one end to the other; for everything else that is a wrap-around
		Channel ch = channel();
		boolean follow = ch == null || !ch.isSwitch();
		for (int i = 0; i < raw.length; i++) {
			if (follow) {
				float d = raw[i] - prev[i];
				if (d < -WRAP_JUMP) {
					turns[i]++;
					wrapped[i] = true;
				} else if (d > WRAP_JUMP) {
					turns[i]--;
					wrapped[i] = true;
				}
			}
			prev[i] = raw[i];
			float u = raw[i] + 2.0F * turns[i];
			if (u < lo[i]) {
				lo[i] = u;
			}
			if (u > hi[i]) {
				hi[i] = u;
			}
			float range = hi[i] - lo[i];
			if (range > MIN_RANGE_SWITCH) {
				if (u >= hi[i] - EXTREME * range) {
					lastHi[i] = ticks;
				}
				if (u <= lo[i] + EXTREME * range) {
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
		prev = raw.clone();
		turns = new int[raw.length];
		wrapped = new boolean[raw.length];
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
			for (int i = 0; i < centerRaw.length; i++) {
				centerRaw[i] = mean(i);
			}
		} else {
			Channel c = channel();
			int i = candidate();
			Calibration.Axis a = result.axis(c);
			a.index = i;
			a.cut = Float.NaN;
			float low = lo[i];
			float high = hi[i];
			if (wrapped[i] && !c.isSwitch()) {
				if (high - low >= MAX_ARC) {
					// jumps all over the circle: that is a glitch, not a wrap-around
					low = Math.max(low, -1.0F);
					high = Math.min(high, 1.0F);
				} else {
					// the travel crosses the jump: cut the circle open in the middle of the part that is not used
					float cutU = (low + high) / 2.0F + 1.0F;
					float cut = cutU - 2.0F * (float) Math.floor((cutU + 1.0F) / 2.0F);
					float shift = cutU - cut;
					a.cut = cut;
					low -= shift;
					high -= shift;
				}
			}
			a.min = low;
			a.max = high;
			a.invert = !c.isSwitch() && lastLo[i] > lastHi[i];
			if (c.sprung() && i < centerRaw.length) {
				a.center = Math.max(low, Math.min(high, a.unwrap(centerRaw[i])));
			} else {
				// throttle, knob and switch do not spring back: their middle is the middle of the travel
				a.center = (low + high) / 2.0F;
			}
		}
		step++;
		restartStep();
		return true;
	}

	/**
	 * The average of the last readings of an axis. A reading that sits on the jump of a wrapping axis flickers between
	 * the two ends, so the average is taken on the circle in that case.
	 */
	private float mean(int axis) {
		float min = Float.MAX_VALUE;
		float max = -Float.MAX_VALUE;
		for (float[] sample : recent) {
			if (axis < sample.length) {
				min = Math.min(min, sample[axis]);
				max = Math.max(max, sample[axis]);
			}
		}
		double sum = 0.0;
		double sin = 0.0;
		double cos = 0.0;
		for (float[] sample : recent) {
			if (axis < sample.length) {
				sum += sample[axis];
				sin += Math.sin(Math.PI * sample[axis]);
				cos += Math.cos(Math.PI * sample[axis]);
			}
		}
		if (max - min <= 1.0F) {
			return (float) (sum / recent.size());
		}
		return (float) (Math.atan2(sin, cos) / Math.PI);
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
