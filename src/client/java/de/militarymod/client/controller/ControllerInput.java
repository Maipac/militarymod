package de.militarymod.client.controller;

import java.io.IOException;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The USB radio as the game sees it: the device, its calibration and the shaped channel values of this tick. The
 * device is only touched once somebody needs it (a drone is flown, the calibration screen is open).
 */
public final class ControllerInput {
	public enum Status {
		/** SDL could not be started. */
		UNAVAILABLE,
		/** No device plugged in. */
		NO_DEVICE,
		/** A device is there but the channels are not assigned yet. */
		NOT_CALIBRATED,
		ACTIVE
	}

	private static final Logger LOGGER = LoggerFactory.getLogger("militarymod/controller");
	private static final SdlJoystick JOY = new SdlJoystick();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("militarymod-controller.json");

	private static Calibration calibration;
	private static float[] raw = new float[0];
	private static boolean triggerInit;
	private static boolean triggerHigh;
	private static boolean triggerEdge;
	/** The raw axes, smoothed a little, for finding the resting place of the sticks. */
	private static float[] smooth = new float[0];

	private static final RestFinder REST = new RestFinder();

	private ControllerInput() {}

	public static Calibration calibration() {
		if (calibration == null) {
			calibration = Calibration.load(FILE);
			JOY.prefer(calibration.device);
		}
		return calibration;
	}

	/** Takes over a new calibration and writes it to the config folder. */
	public static void apply(Calibration cal) {
		Calibration c = calibration();
		// the middle found at the start of this flight stays, as long as nothing about that axis was changed
		float[] kept = new float[Channel.values().length];
		for (Channel ch : Channel.values()) {
			Calibration.Axis old = c.axis(ch);
			Calibration.Axis now = cal.axis(ch);
			boolean same = old.index == now.index && Math.abs(old.center - now.center) < 1.0E-6F && Math.abs(old.min - now.min) < 1.0E-6F
				&& Math.abs(old.max - now.max) < 1.0E-6F;
			kept[ch.ordinal()] = same ? old.rest : Float.NaN;
		}
		c.copyFrom(cal);
		for (Channel ch : Channel.values()) {
			c.axis(ch).rest = kept[ch.ordinal()];
		}
		if (JOY.connected()) {
			c.device = JOY.name();
			c.source = JOY.source();
		}
		JOY.prefer(c.device);
		triggerInit = false;
		try {
			c.save(FILE);
		} catch (IOException e) {
			LOGGER.warn("Could not save the controller calibration", e);
		}
	}

	/** Is somebody using the radio right now? Only then the device is read. */
	private static boolean wanted(Minecraft mc) {
		return mc.player != null && (de.militarymod.client.DroneClient.controlling() || mc.gui.screen() instanceof ControllerScreen);
	}

	public static void tick(Minecraft mc) {
		if (!wanted(mc)) {
			return;
		}
		calibration();
		JOY.poll();
		if (raw.length != JOY.axisCount()) {
			raw = new float[JOY.axisCount()];
		}
		for (int i = 0; i < raw.length; i++) {
			raw[i] = JOY.axis(i);
		}
		if (smooth.length != raw.length) {
			smooth = raw.clone();
		}
		for (int i = 0; i < raw.length; i++) {
			// smoothed after the wrap-around of the axis has been taken out
			Channel ch = calibration.channelOf(i);
			float v = ch == null ? raw[i] : calibration.axis(ch).unwrap(raw[i]);
			if (Math.abs(v - smooth[i]) > 1.0F) {
				smooth[i] = v;
			}
			smooth[i] += (v - smooth[i]) * 0.25F;
		}
		trackTrigger();
		trackRest();
	}

	/**
	 * At the start of a link the sticks are watched for a moment ({@link RestFinder}): the sprung ones rest a little
	 * beside the calibrated middle once the trim sliders have been touched or the springs are tired, and a drone
	 * would creep away by itself.
	 */
	private static void trackRest() {
		if (REST.running() && JOY.connected() && calibrated()) {
			REST.add(raw, calibration);
		}
	}

	/** The radio is being measured at the start of a link: the drone gets no orders for a moment. */
	public static boolean measuring() {
		return REST.running();
	}

	/** Was the middle of a stick moved at the start of this link? (Then the HUD says so.) */
	public static boolean restMoved() {
		return REST.moved();
	}

	/** The sprung sticks are where they are right now: that is their middle from now on (saved). */
	public static void captureCenter(Calibration cal) {
		for (Channel c : Channel.values()) {
			Calibration.Axis a = cal.axis(c);
			if (c.sprung() && a.assigned() && a.index < smooth.length) {
				a.center = Math.max(a.min, Math.min(a.max, smooth[a.index]));
				a.rest = Float.NaN;
			}
		}
	}

	/** The switch fires whenever it is flipped, in either direction; its position at the start of the link does not count. */
	private static void trackTrigger() {
		Calibration.Axis a = calibration.axis(Channel.TRIGGER);
		if (!JOY.connected() || !a.assigned()) {
			triggerInit = false;
			return;
		}
		float p = a.position(raw);
		if (!triggerInit) {
			triggerInit = true;
			triggerHigh = p > 0.5F;
		} else if (!triggerHigh && p > 0.65F) {
			triggerHigh = true;
			triggerEdge = true;
		} else if (triggerHigh && p < 0.35F) {
			triggerHigh = false;
			triggerEdge = true;
		}
	}

	/** Forget the switch position and any flip that nobody has used (a new link starts). */
	public static void resetLatches() {
		triggerInit = false;
		triggerEdge = false;
		REST.start();
		if (calibration != null) {
			for (Channel c : Channel.values()) {
				calibration.axis(c).rest = Float.NaN;
			}
		}
	}

	/** True once for each flip of the CH6 switch. */
	public static boolean consumeTrigger() {
		boolean e = triggerEdge;
		triggerEdge = false;
		return e;
	}

	public static Status status() {
		if (JOY.error() != null) {
			return Status.UNAVAILABLE;
		}
		if (!JOY.connected()) {
			return Status.NO_DEVICE;
		}
		return calibrated() ? Status.ACTIVE : Status.NOT_CALIBRATED;
	}

	/**
	 * Are all channels assigned, with numbers that fit the way the device is read now? (A calibration made with SDL's
	 * joystick values does not fit the radio's raw bytes, and the other way round.)
	 */
	public static boolean calibrated() {
		Calibration c = calibration();
		return c.ready() && (!JOY.connected() || c.source.equals(JOY.source()));
	}

	public static boolean active() {
		return status() == Status.ACTIVE;
	}

	/** Shaped value of a channel for this tick, -1..1 (the calibration of the player). */
	public static float value(Channel c) {
		return calibration().value(c, raw);
	}

	/** The raw axes of this tick (do not change them). */
	public static float[] raw() {
		return raw;
	}

	public static String source() {
		return JOY.source();
	}

	public static String deviceName() {
		return JOY.name();
	}

	public static String error() {
		return JOY.error();
	}

	public static int deviceCount() {
		return JOY.deviceCount();
	}

	public static void nextDevice() {
		JOY.cycle();
	}

	public static void shutdown() {
		JOY.shutdown();
	}
}
