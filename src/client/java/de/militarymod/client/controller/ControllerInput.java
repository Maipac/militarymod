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
		c.copyFrom(cal);
		if (JOY.connected()) {
			c.device = JOY.name();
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
		trackTrigger();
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
		return calibration().ready() ? Status.ACTIVE : Status.NOT_CALIBRATED;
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
