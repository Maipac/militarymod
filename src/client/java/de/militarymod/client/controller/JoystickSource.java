package de.militarymod.client.controller;

/** One USB joystick, however it is read (SDL in the game, a fake one in the tests). */
public interface JoystickSource {
	/** Reads the current state of the device; call once per tick. */
	void poll();

	boolean connected();

	String name();

	int axisCount();

	/** Raw axis value from -1 to 1. */
	float axis(int index);

	/**
	 * How the values come: "sdl" for SDL's joystick values, "hid" for raw bytes. A calibration only fits the way it was
	 * made in, because the numbers differ.
	 */
	default String source() {
		return "sdl";
	}

	/** Why the device cannot be read at all (SDL missing and so on), or null. */
	String error();
}
