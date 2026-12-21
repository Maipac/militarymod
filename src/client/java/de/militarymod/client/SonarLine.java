package de.militarymod.client;

import de.militarymod.entity.Sonar;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** The sonar line of the ship HUDs: the nearest submarine (foreign in cyan, one of ours in green) with distance and bearing, a mine or a torpedo warning. */
final class SonarLine {
	private SonarLine() {}

	/**
	 * {@code distance} is -1 without a contact. A torpedo in the water outranks a foreign submarine, a mine outranks a friendly one
	 * and a quiet sea. {@code range} is what the sonar reaches, shown on a quiet sea so one can tell that it is listening.
	 */
	static void draw(GuiGraphicsExtractor g, Minecraft mc, int distance, float yaw, boolean mine, boolean torpedo, boolean friendly, int range, int width, int y) {
		Component text;
		int color;
		if (torpedo) {
			text = Component.translatable("hud.militarymod.sonar.torpedo");
			color = 0xFFFF4040;
		} else if (distance >= 0 && !friendly) {
			text = Component.translatable("hud.militarymod.sonar.contact", distance, Component.translatable("compass." + Sonar.octant(yaw)), Sonar.compass(yaw));
			color = 0xFF60E8FF;
		} else if (mine) {
			text = Component.translatable("hud.militarymod.sonar.mine");
			color = 0xFFFF9050;
		} else if (distance >= 0) {
			text = Component.translatable("hud.militarymod.sonar.friendly", distance, Component.translatable("compass." + Sonar.octant(yaw)), Sonar.compass(yaw));
			color = 0xFF70E080;
		} else {
			text = Component.translatable("hud.militarymod.sonar.clear", range);
			color = 0xFF7090A0;
		}
		int x = (width - mc.font.width(text)) / 2;
		int tw = mc.font.width(text);
		g.fill(x - 4, y - 3, x + tw + 4, y + 11, 0x90000000);
		g.text(mc.font, text, x, y, color, true);
	}
}
