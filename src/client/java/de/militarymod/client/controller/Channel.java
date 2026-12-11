package de.militarymod.client.controller;

/**
 * The six channels of the radio. The calibration assigns each of them to one axis of the USB device. The normalised
 * values run from -1 to 1; "positive" is fixed here, whatever the device reports.
 */
public enum Channel {
	/** Left stick up/down: positive = stick up. */
	THROTTLE("throttle", false),
	/** Left stick left/right (rudder): positive = right. */
	YAW("yaw", false),
	/** Right stick up/down (elevator): positive = stick pushed forward (nose down). */
	PITCH("pitch", false),
	/** Right stick left/right (aileron): positive = right. */
	ROLL("roll", false),
	/** CH5 knob: positive = clockwise. Camera tilt of the reconnaissance drone. */
	CAMERA("camera", true),
	/** CH6 switch: every flip fires (marks, detonates). */
	TRIGGER("trigger", true);

	public final String id;
	/** A radio without this channel still flies the drone. */
	public final boolean optional;

	Channel(String id, boolean optional) {
		this.id = id;
		this.optional = optional;
	}

	/** Springs back to the middle by itself (the two flight sticks), as opposed to throttle, knob and switch. */
	public boolean sprung() {
		return this == YAW || this == PITCH || this == ROLL;
	}

	public boolean isSwitch() {
		return this == TRIGGER;
	}

	public static Channel byId(String id) {
		for (Channel c : values()) {
			if (c.id.equals(id)) {
				return c;
			}
		}
		return null;
	}
}
