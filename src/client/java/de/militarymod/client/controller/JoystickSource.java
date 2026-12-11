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

	/** Why the device cannot be read at all (SDL missing and so on), or null. */
	String error();
}
