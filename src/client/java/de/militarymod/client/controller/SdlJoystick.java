package de.militarymod.client.controller;

import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.List;
import org.lwjgl.sdl.SDLError;
import org.lwjgl.sdl.SDLInit;
import org.lwjgl.sdl.SDLJoystick;
import org.lwjgl.sdl.SDLStdinc;

/**
 * Reads a USB joystick through SDL3, which is what this Minecraft version uses for its window. The game itself never
 * starts SDL's joystick part, so it is started here, the first time somebody needs it. SDL's own joystick events are
 * switched off (the game's event loop has no use for them); the state is read by hand once per tick.
 * <p>
 * A radio like the Modelcraft RC flight simulator shows up as a plain HID joystick, so no driver is needed.
 */
public final class SdlJoystick implements JoystickSource {
	private static final int RESCAN_TICKS = 20;

	private record Device(int id, String name) {}

	private boolean started;
	private String error;
	private long handle;
	private String name = "";
	private float[] values = new float[0];
	private final List<Device> devices = new ArrayList<>();
	private int rescan;
	private String preferred = "";

	/** The name of the device to pick when several are plugged in. */
	public void prefer(String deviceName) {
		this.preferred = deviceName == null ? "" : deviceName;
	}

	private void start() {
		started = true;
		try {
			if (!SDLInit.SDL_InitSubSystem(SDLInit.SDL_INIT_JOYSTICK)) {
				error = "SDL: " + SDLError.SDL_GetError();
				return;
			}
			SDLJoystick.SDL_SetJoystickEventsEnabled(false);
		} catch (Throwable t) {
			error = t.toString();
		}
	}

	@Override
	public void poll() {
		if (!started) {
			start();
		}
		if (error != null) {
			return;
		}
		try {
			SDLJoystick.SDL_UpdateJoysticks();
			if (handle != 0 && !SDLJoystick.SDL_JoystickConnected(handle)) {
				close();
			}
			if (--rescan <= 0) {
				rescan = RESCAN_TICKS;
				if (handle == 0) {
					scan();
				} else {
					listDevices();
				}
			}
			if (handle != 0) {
				for (int i = 0; i < values.length; i++) {
					values[i] = Math.max(-1.0F, SDLJoystick.SDL_GetJoystickAxis(handle, i) / 32767.0F);
				}
			}
		} catch (Throwable t) {
			error = t.toString();
			close();
		}
	}

	private void listDevices() {
		devices.clear();
		IntBuffer ids = SDLJoystick.SDL_GetJoysticks();
		if (ids == null) {
			return;
		}
		try {
			while (ids.hasRemaining()) {
				int id = ids.get();
				String n = SDLJoystick.SDL_GetJoystickNameForID(id);
				devices.add(new Device(id, n == null ? "?" : n));
			}
		} finally {
			// SDL allocated the list, and the binding does not free it (from its start, not from the read position)
			ids.rewind();
			SDLStdinc.SDL_free(ids);
		}
	}

	private void scan() {
		listDevices();
		Device pick = null;
		for (Device d : devices) {
			if (!preferred.isEmpty() && d.name().equals(preferred)) {
				pick = d;
				break;
			}
		}
		if (pick == null && !devices.isEmpty()) {
			pick = devices.get(0);
		}
		if (pick != null) {
			open(pick);
		}
	}

	private void open(Device d) {
		long h = SDLJoystick.SDL_OpenJoystick(d.id());
		if (h == 0) {
			return;
		}
		handle = h;
		String n = SDLJoystick.SDL_GetJoystickName(h);
		name = n == null ? d.name() : n;
		values = new float[Math.max(0, SDLJoystick.SDL_GetNumJoystickAxes(h))];
	}

	/** Several devices are plugged in: switch to the next one. */
	public void cycle() {
		if (error != null || !started) {
			return;
		}
		try {
			int current = handle != 0 ? SDLJoystick.SDL_GetJoystickID(handle) : -1;
			close();
			listDevices();
			if (devices.isEmpty()) {
				return;
			}
			int index = -1;
			for (int i = 0; i < devices.size(); i++) {
				if (devices.get(i).id() == current) {
					index = i;
				}
			}
			open(devices.get((index + 1) % devices.size()));
			preferred = name;
		} catch (Throwable t) {
			error = t.toString();
			close();
		}
	}

	/** Devices plugged in, as of the last look (once a second). */
	public int deviceCount() {
		return devices.size();
	}

	private void close() {
		if (handle != 0) {
			try {
				SDLJoystick.SDL_CloseJoystick(handle);
			} catch (Throwable ignored) {
				// shutting down anyway
			}
		}
		handle = 0;
		values = new float[0];
		name = "";
		rescan = 0;
	}

	public void shutdown() {
		close();
		if (started && error == null) {
			try {
				SDLInit.SDL_QuitSubSystem(SDLInit.SDL_INIT_JOYSTICK);
			} catch (Throwable ignored) {
				// shutting down anyway
			}
		}
		started = false;
	}

	@Override
	public boolean connected() {
		return handle != 0;
	}

	@Override
	public String name() {
		return name;
	}

	@Override
	public int axisCount() {
		return values.length;
	}

	@Override
	public float axis(int index) {
		return index >= 0 && index < values.length ? values[index] : 0.0F;
	}

	@Override
	public String error() {
		return error;
	}
}
