package de.militarymod.client;

import de.militarymod.entity.Sonar;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** The sonar line of the ship HUDs: the nearest submarine (foreign in cyan, one of ours in green) with distance and bearing, a mine or a torpedo warning. */
final class SonarLine {
	private SonarLine() {}

	/**
	 * {@code distance} is -1 without a contact. A torpedo in the water outranks a foreign submarine, a mine outranks a friendly one
	 * and a quiet sea. {@code range} is what the sonar reaches, shown on a quiet sea so one can tell that it is listening.
	 */
	static CornerHud.Line line(Minecraft mc, int distance, float yaw, boolean mine, boolean torpedo, boolean friendly, int range) {
		if (torpedo) {
			// in a corner now, so it blinks to catch the eye
			int color = mc.player.tickCount / 4 % 2 == 0 ? 0xFFFF4040 : 0xFFFFFFFF;
			return new CornerHud.Line(Component.translatable("hud.militarymod.sonar.torpedo"), color);
		}
		if (distance >= 0 && !friendly) {
			return new CornerHud.Line(Component.translatable("hud.militarymod.sonar.contact", distance,
				Component.translatable("compass." + Sonar.octant(yaw)), Sonar.compass(yaw)), 0xFF60E8FF);
		}
		if (mine) {
			return new CornerHud.Line(Component.translatable("hud.militarymod.sonar.mine"), 0xFFFF9050);
		}
		if (distance >= 0) {
			return new CornerHud.Line(Component.translatable("hud.militarymod.sonar.friendly", distance,
				Component.translatable("compass." + Sonar.octant(yaw)), Sonar.compass(yaw)), 0xFF70E080);
		}
		return new CornerHud.Line(Component.translatable("hud.militarymod.sonar.clear", range), 0xFF7090A0);
	}
}
