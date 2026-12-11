package de.militarymod.client;

import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;

/**
 * Answer of the server to "copy this target onto the target memory", shown inside the radar screens (an open screen
 * covers the action bar). The satellite screen keeps its own status line.
 */
final class TransferStatus {
	private static Component message;
	private static boolean ok;
	private static long until;

	private TransferStatus() {}

	static void show(Component text, boolean success) {
		message = text;
		ok = success;
		until = Util.getMillis() + 8000L;
	}

	static void clear() {
		message = null;
	}

	/** The lines to draw under the transfer button, empty when there is nothing (any more) to say. */
	static List<FormattedCharSequence> lines(Font font, int width) {
		if (message == null || Util.getMillis() > until) {
			return List.of();
		}
		return font.split(message, width);
	}

	static int color() {
		return ok ? 0xFF60FF60 : 0xFFFF6060;
	}
}
