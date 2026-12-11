package de.militarymod.client.controller;

import java.nio.ByteBuffer;
import org.lwjgl.sdl.SDLHIDAPI;
import org.lwjgl.sdl.SDL_hid_device_info;

/**
 * Reads the radio ("ART TECH GAME.", sold as Modelcraft RC flight simulator VII) through SDL's HID access, byte by
 * byte, instead of through SDL's joystick part. The radio's report descriptor has a small mistake: it states the
 * range of its axes as 0xFF in one byte, which is -1 with a sign. macOS then reads the bytes as signed (the value
 * jumps in the middle of the stick's travel, where the springs rest) and SDL scales them to the range it has seen
 * so far, so that the numbers change from run to run. The raw bytes have none of that.
 */
final class RawHid {
	/** USB vendor and product of the radio. */
	static final short VENDOR = 0x0603;
	static final short PRODUCT = 0x1A13;
	static final int AXES = ReportParser.AXES;
	/** Ticks without any report after which the device is given up on (the radio sends about 62 per second). */
	private static final int SILENT_TICKS = 40;

	private long device;
	private final ByteBuffer buffer = ByteBuffer.allocateDirect(64);
	private final byte[] report = new byte[64];
	private boolean gotReport;
	private int silent;

	static boolean isRadio(short vendor, short product) {
		return vendor == VENDOR && product == PRODUCT;
	}

	boolean isOpen() {
		return device != 0;
	}

	/** Has the radio sent a report yet? Until then its axes are not known. */
	boolean hasData() {
		return device != 0 && gotReport;
	}

	/** Is the radio plugged in (whether or not it is open)? */
	static boolean present() {
		SDL_hid_device_info info = null;
		try {
			info = SDLHIDAPI.SDL_hid_enumerate(VENDOR, PRODUCT);
			return info != null;
		} finally {
			if (info != null) {
				SDLHIDAPI.SDL_hid_free_enumeration(info);
			}
		}
	}

	/** Opens the radio; false if it is not there or cannot be opened. */
	boolean open() {
		close();
		SDL_hid_device_info info = null;
		try {
			SDLHIDAPI.SDL_hid_init();
			info = SDLHIDAPI.SDL_hid_enumerate(VENDOR, PRODUCT);
			if (info == null) {
				return false;
			}
			// (the path as text: the binding rejects the byte buffer, it has no 0 at its end)
			device = SDLHIDAPI.SDL_hid_open_path(info.pathString());
		} catch (Throwable t) {
			device = 0;
		} finally {
			if (info != null) {
				try {
					SDLHIDAPI.SDL_hid_free_enumeration(info);
				} catch (Throwable ignored) {
					// nothing to do
				}
			}
		}
		gotReport = false;
		silent = 0;
		return device != 0;
	}

	/**
	 * Takes in all reports that have arrived since the last tick; the newest one counts.
	 *
	 * @return false when the device is gone or silent: it has been closed then
	 */
	boolean poll(float[] out) {
		if (device == 0) {
			return false;
		}
		try {
			boolean any = false;
			for (int round = 0; round < 32; round++) {
				buffer.clear();
				int n = SDLHIDAPI.SDL_hid_read_timeout(device, buffer, 0);
				if (n < 0) {
					close();
					return false;
				}
				if (n == 0) {
					break;
				}
				for (int i = 0; i < n && i < report.length; i++) {
					report[i] = buffer.get(i);
				}
				any |= ReportParser.parse(report, n, out);
			}
			if (any) {
				gotReport = true;
				silent = 0;
			} else if (!gotReport && ++silent > SILENT_TICKS) {
				// open, but nothing comes (no permission?): let the joystick part of SDL try
				close();
				return false;
			}
			return true;
		} catch (Throwable t) {
			close();
			return false;
		}
	}

	void close() {
		if (device != 0) {
			try {
				SDLHIDAPI.SDL_hid_close(device);
			} catch (Throwable ignored) {
				// shutting down anyway
			}
		}
		device = 0;
	}
}
