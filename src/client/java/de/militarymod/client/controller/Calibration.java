package de.militarymod.client.controller;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;

/**
 * Which device axis belongs to which radio channel, and where its minimum, middle and maximum are. Stored in the
 * config folder, so the radio has to be calibrated only once.
 */
public final class Calibration {
	public static final float[] DEADZONES = {0.04F, 0.08F, 0.10F, 0.15F, 0.20F, 0.25F};
	/** Version of the file: 2 raised the dead zone, because the cheap sticks of the radio never rest exactly in the middle. */
	public static final int VERSION = 2;
	public static final float DEFAULT_DEADZONE = 0.10F;
	public static final float[] EXPOS = {0.0F, 0.15F, 0.25F, 0.40F, 0.60F};
	public static final float[] SENSITIVITIES = {0.5F, 0.75F, 1.0F, 1.5F, 2.0F};
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	/** One assigned axis. The raw values are those of the device ({@code -1..1}). */
	public static final class Axis {
		public int index = -1;
		public float min = -1.0F;
		public float center;
		public float max = 1.0F;
		/** The positive direction of the channel is the low end of the raw axis. */
		public boolean invert;
		/**
		 * Where the stick rested when this flight began (NaN = not measured): the middle of a sprung stick wanders
		 * with the trim sliders, so the radio is re-centred at the start of every link. Not saved.
		 */
		public float rest = Float.NaN;
		/**
		 * Some radios announce their axes as signed although they send unsigned bytes (or the other way round), so
		 * that the reading jumps from one end of the range to the other in the middle of the stick's travel. This is
		 * the place where the circle of readings is cut open again (NaN = the axis does not wrap): readings from here
		 * upwards count as they are, readings below are moved down by 2, so that the travel is one piece.
		 * {@code min}, {@code center} and {@code max} are in these straightened values.
		 */
		public float cut = Float.NaN;

		public boolean wraps() {
			return !Float.isNaN(cut);
		}

		/** A raw reading with the wrap-around taken out. */
		public float unwrap(float r) {
			return Float.isNaN(cut) || r < cut ? r : r - 2.0F;
		}

		/** The middle that counts right now. */
		public float middle() {
			return Float.isNaN(rest) ? center : rest;
		}

		public boolean assigned() {
			return index >= 0;
		}

		/** Raw reading to {@code -1..1} around the calibrated middle; positive = positive direction of the channel. */
		public float scale(float[] raw) {
			if (index < 0 || index >= raw.length) {
				return 0.0F;
			}
			return scale(raw[index]);
		}

		public float scale(float r) {
			return scaleUnwrapped(unwrap(r));
		}

		/** Like {@link #scale(float)} for a reading that has been through {@link #unwrap} already. */
		public float scaleUnwrapped(float r) {
			float mid = middle();
			float v;
			if (r >= mid) {
				v = max > mid + 1.0E-4F ? (r - mid) / (max - mid) : 0.0F;
			} else {
				v = mid > min + 1.0E-4F ? (r - mid) / (mid - min) : 0.0F;
			}
			v = Math.max(-1.0F, Math.min(1.0F, v));
			return invert ? -v : v;
		}

		/** Position between the two ends of the axis, 0 (low) to 1 (high). */
		public float position(float[] raw) {
			if (index < 0 || index >= raw.length || max <= min + 1.0E-4F) {
				return 0.0F;
			}
			return Math.max(0.0F, Math.min(1.0F, (unwrap(raw[index]) - min) / (max - min)));
		}

		Axis copy() {
			Axis a = new Axis();
			a.index = index;
			a.min = min;
			a.center = center;
			a.max = max;
			a.invert = invert;
			a.cut = cut;
			return a;
		}
	}

	private final Map<Channel, Axis> axes = new EnumMap<>(Channel.class);
	/** Name of the device this was calibrated with, so that it is picked again next time. */
	public String device = "";
	/** How the values came when this was calibrated ("sdl" or "hid", see {@link JoystickSource#source}): the numbers differ. */
	public String source = "sdl";
	public float deadzone = DEFAULT_DEADZONE;
	public float expo = 0.25F;
	public float sensitivity = 1.0F;

	public Calibration() {
		for (Channel c : Channel.values()) {
			axes.put(c, new Axis());
		}
	}

	public Axis axis(Channel c) {
		return axes.get(c);
	}

	/** The four flight channels are assigned; the knob and the switch are optional. */
	public boolean ready() {
		for (Channel c : Channel.values()) {
			if (!c.optional && !axes.get(c).assigned()) {
				return false;
			}
		}
		return true;
	}

	public boolean assigned(Channel c) {
		return axes.get(c).assigned();
	}

	/** The channel as the game uses it: {@code -1..1}, with dead zone and expo; 0 when the channel is not assigned. */
	public float value(Channel c, float[] raw) {
		Axis a = axes.get(c);
		if (!a.assigned() || c.isSwitch()) {
			return 0.0F;
		}
		float v = a.scale(raw);
		if (c == Channel.CAMERA) {
			return v;
		}
		float dz = c == Channel.THROTTLE ? Math.max(deadzone, 0.08F) : deadzone;
		float mag = Math.abs(v);
		if (mag < dz) {
			return 0.0F;
		}
		mag = (mag - dz) / (1.0F - dz);
		if (c.sprung()) {
			mag = (1.0F - expo) * mag + expo * mag * mag * mag;
		}
		return Math.copySign(mag, v);
	}

	public Calibration copy() {
		Calibration c = new Calibration();
		c.copyFrom(this);
		return c;
	}

	public void copyFrom(Calibration o) {
		for (Channel c : Channel.values()) {
			axes.put(c, o.axes.get(c).copy());
		}
		device = o.device;
		source = o.source;
		deadzone = o.deadzone;
		expo = o.expo;
		sensitivity = o.sensitivity;
	}

	/** The axis indexes already used by a channel other than {@code except}. */
	public boolean axisTaken(int index, Channel except) {
		for (Channel c : Channel.values()) {
			if (c != except && axes.get(c).index == index) {
				return true;
			}
		}
		return false;
	}

	/** Which channel uses this axis, or null. */
	public Channel channelOf(int index) {
		for (Channel c : Channel.values()) {
			if (axes.get(c).index == index) {
				return c;
			}
		}
		return null;
	}

	// ------------------------------------------------------------------ file

	public static Calibration load(Path file) {
		Calibration cal = new Calibration();
		if (!Files.isRegularFile(file)) {
			return cal;
		}
		try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			JsonObject root = JsonParser.parseReader(in).getAsJsonObject();
			cal.device = string(root, "device", "");
			cal.source = string(root, "source", "sdl");
			cal.deadzone = clamp(number(root, "deadzone", cal.deadzone), 0.0F, 0.4F);
			if (number(root, "version", 1.0F) < VERSION) {
				// files of the first version have the small dead zone, with which the drone crept away by itself
				cal.deadzone = Math.max(cal.deadzone, DEFAULT_DEADZONE);
			}
			cal.expo = clamp(number(root, "expo", cal.expo), 0.0F, 0.9F);
			cal.sensitivity = clamp(number(root, "sensitivity", cal.sensitivity), 0.25F, 3.0F);
			JsonObject channels = root.has("channels") ? root.getAsJsonObject("channels") : new JsonObject();
			for (Channel c : Channel.values()) {
				if (!channels.has(c.id)) {
					continue;
				}
				JsonObject o = channels.getAsJsonObject(c.id);
				Axis a = cal.axes.get(c);
				a.index = (int) number(o, "axis", -1);
				a.min = number(o, "min", -1.0F);
				a.center = number(o, "center", 0.0F);
				a.max = number(o, "max", 1.0F);
				a.invert = o.has("invert") && o.get("invert").getAsBoolean();
				a.cut = o.has("wrap") ? number(o, "wrap", Float.NaN) : Float.NaN;
				if (a.index < 0 || !(a.min < a.max)) {
					a.index = -1;
				}
			}
		} catch (IOException | RuntimeException e) {
			// a broken file just means: calibrate again
			return new Calibration();
		}
		return cal;
	}

	public void save(Path file) throws IOException {
		JsonObject root = new JsonObject();
		root.addProperty("version", VERSION);
		root.addProperty("device", device);
		root.addProperty("source", source);
		root.addProperty("deadzone", deadzone);
		root.addProperty("expo", expo);
		root.addProperty("sensitivity", sensitivity);
		JsonObject channels = new JsonObject();
		for (Channel c : Channel.values()) {
			Axis a = axes.get(c);
			JsonObject o = new JsonObject();
			o.addProperty("axis", a.index);
			o.addProperty("min", a.min);
			o.addProperty("center", a.center);
			o.addProperty("max", a.max);
			o.addProperty("invert", a.invert);
			if (a.wraps()) {
				o.addProperty("wrap", a.cut);
			}
			channels.add(c.id, o);
		}
		root.add("channels", channels);
		Files.createDirectories(file.getParent());
		try (Writer out = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
			GSON.toJson(root, out);
		}
	}

	private static float number(JsonObject o, String key, float fallback) {
		JsonElement e = o.get(key);
		return e != null && e.isJsonPrimitive() ? e.getAsFloat() : fallback;
	}

	private static String string(JsonObject o, String key, String fallback) {
		JsonElement e = o.get(key);
		return e != null && e.isJsonPrimitive() ? e.getAsString() : fallback;
	}

	private static float clamp(float v, float lo, float hi) {
		return Math.max(lo, Math.min(hi, v));
	}
}
