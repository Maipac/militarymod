package de.militarymod.client.controller;

/**
 * The input report of the radio: one unsigned byte per axis, 0 to 255, in the order X, Y, Z, Rx, Ry, Rz. Free of
 * any library code, so that it can be tested.
 */
public final class ReportParser {
	public static final int AXES = 6;

	private ReportParser() {}

	/**
	 * Reads the axes out of a report.
	 *
	 * @param report the bytes as read from the device
	 * @param length how many of them are valid
	 * @param out receives the axes as -1 to 1 (byte 0 = -1, byte 255 = +1); untouched when the report is too short
	 * @return whether the report was good
	 */
	public static boolean parse(byte[] report, int length, float[] out) {
		if (length < AXES || length > report.length || out.length < AXES) {
			return false;
		}
		// the radio has no report numbers, so the data are the last six bytes (some systems put a 0 in front)
		int start = length - AXES;
		for (int i = 0; i < AXES; i++) {
			out[i] = (report[start + i] & 0xFF) / 127.5F - 1.0F;
		}
		return true;
	}
}
