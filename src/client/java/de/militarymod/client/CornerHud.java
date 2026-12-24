package de.militarymod.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.HumanoidArm;

/**
 * Small text blocks in the corners of the screen, used on board the ships: the middle stays free for aiming.
 */
final class CornerHud {
	private CornerHud() {}

	enum Corner { TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT }

	record Line(Component text, int color) {}

	/** Height of one line in font pixels. */
	private static final int LINE = 10;
	private static final int MARGIN = 3;
	/** Half the width of the hotbar in GUI pixels; the off hand slot sits to its left. */
	private static final int HOTBAR_HALF = 91;
	private static final int OFFHAND = 29;
	/** How long the key hints stay after boarding or changing seats, in ticks. */
	private static final int HINT_TICKS = 200;

	private static long hintKey = Long.MIN_VALUE;
	private static int hintSince;
	private static int hintSeen;

	/**
	 * Size of the text relative to the rest of the GUI: about half, but whole screen pixels per font pixel
	 * and never fewer than two of them, so it stays sharp and readable.
	 */
	static float scale(Minecraft mc) {
		int gui = Math.max(1, mc.getWindow().getGuiScale());
		int pixels = Math.min(gui, Math.max(2, Math.round(gui * 0.5F)));
		return (float) pixels / gui;
	}

	static List<Line> lines() {
		return new ArrayList<>();
	}

	/** True for a short while after the player took this seat of this vehicle: the key hints are only shown then. */
	static boolean hintsVisible(Minecraft mc, int vehicleId, int seat) {
		int now = mc.player.tickCount;
		long key = ((long) vehicleId << 8) | (seat & 0xFF);
		if (key != hintKey || now < hintSince || now - hintSeen > 10) {
			hintKey = key;
			hintSince = now;
		}
		hintSeen = now;
		return now - hintSince < HINT_TICKS;
	}

	/** Adds a translation that holds several lines, separated by line breaks. */
	static void addAll(List<Line> lines, Component text, int color) {
		for (String part : text.getString().split("\n")) {
			lines.add(new Line(Component.literal(part), color));
		}
	}

	static void draw(GuiGraphicsExtractor g, Minecraft mc, Corner corner, List<Line> lines) {
		if (lines.isEmpty()) {
			return;
		}
		float s = scale(mc);
		int textWidth = 0;
		for (Line line : lines) {
			textWidth = Math.max(textWidth, mc.font.width(line.text()));
		}
		int boxWidth = textWidth + 4;
		int boxHeight = lines.size() * LINE + 2;
		int w = g.guiWidth();
		int h = g.guiHeight();
		boolean right = corner == Corner.TOP_RIGHT || corner == Corner.BOTTOM_RIGHT;
		boolean bottom = corner == Corner.BOTTOM_LEFT || corner == Corner.BOTTOM_RIGHT;
		int anchorX = right ? w - MARGIN : MARGIN;
		int anchorY = bottom ? h - MARGIN : MARGIN;
		// the off hand slot only shows while something is in it, on the side opposite the main hand
		boolean offhandHere = !mc.player.getOffhandItem().isEmpty() && (mc.player.getMainArm() == HumanoidArm.RIGHT) != right;
		int beside = w / 2 - HOTBAR_HALF - (offhandHere ? OFFHAND : 0) - 2 * MARGIN;
		if (bottom && boxWidth * s > beside) {
			// no room beside the hotbar: move above the hearts
			anchorY = h - 62;
		}
		if (corner == Corner.TOP_RIGHT && !mc.player.getActiveEffects().isEmpty()) {
			anchorY += 52;
		}
		g.pose().pushMatrix();
		g.pose().translate(anchorX, anchorY);
		g.pose().scale(s, s);
		int x = right ? -boxWidth : 0;
		int y = bottom ? -boxHeight : 0;
		g.fill(x, y, x + boxWidth, y + boxHeight, 0x60000000);
		for (int i = 0; i < lines.size(); i++) {
			Line line = lines.get(i);
			int lx = right ? x + boxWidth - 2 - mc.font.width(line.text()) : x + 2;
			g.text(mc.font, line.text(), lx, y + 2 + i * LINE, line.color(), true);
		}
		g.pose().popMatrix();
	}
}
