package de.militarymod.client;

import de.militarymod.entity.AswBoatEntity;
import de.militarymod.entity.Sonar;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** Heads-up display on board the escort boat: helm data, torpedoes and mines, the sonar and the key hints. */
final class AswBoatHud {
	private AswBoatHud() {}

	/** Blocks per tick to knots (one block is a metre, a tick a twentieth of a second). */
	private static final double KNOTS = 20.0 * 1.944;

	static void draw(GuiGraphicsExtractor g, Minecraft mc, AswBoatEntity boat) {
		if (mc.player == null) {
			return;
		}
		boolean captain = boat.seatOf(mc.player) == 0;
		int knots = (int) Math.round(Math.abs(boat.speedNow()) * KNOTS);
		List<CornerHud.Line> helm = CornerHud.lines();
		helm.add(new CornerHud.Line(boat.getName(), 0xFF60E0FF));
		helm.add(new CornerHud.Line(Component.translatable("hud.militarymod.ship.hull", (int) boat.getHealth(), (int) boat.getMaxHealth()), 0xFF60E0FF));
		helm.add(new CornerHud.Line(captain
			? Component.translatable("hud.militarymod.ship.speed", knots, Math.round(boat.throttle() * 100) + "%")
			: Component.translatable("hud.militarymod.ship.speed_crew", knots), 0xFF60E0FF));
		CornerHud.draw(g, mc, CornerHud.Corner.BOTTOM_LEFT, helm);

		boolean mines = boat.minesSelected();
		BlockPos target = boat.target();
		int stock = mines ? boat.mines() : boat.torpedoes();
		int stockColor = stock == 0 ? 0xFFFF5050 : 0xFFFFE040;
		List<CornerHud.Line> weapons = CornerHud.lines();
		weapons.add(new CornerHud.Line(Component.literal((mines ? "" : "▶ ")
			+ Component.translatable("hud.militarymod.asw.weapon.0").getString() + " " + boat.torpedoes()), stockColor));
		weapons.add(new CornerHud.Line(Component.literal((mines ? "▶ " : "")
			+ Component.translatable("hud.militarymod.asw.weapon.1").getString() + " " + boat.mines()), stockColor));
		weapons.add(new CornerHud.Line(Component.translatable("hud.militarymod.ship.target",
			target == null ? Component.translatable("hud.militarymod.ship.no_target") : Component.literal(target.getX() + " / " + target.getZ())), stockColor));
		if (stock == 0) {
			weapons.add(new CornerHud.Line(Component.translatable("hud.militarymod.asw.empty"), 0xFFFF5050));
		} else if (boat.reload() > 0) {
			weapons.add(new CornerHud.Line(Component.translatable("hud.militarymod.asw.reload", (boat.reload() + 19) / 20), 0xFFFFB040));
		} else {
			weapons.add(new CornerHud.Line(Component.translatable("hud.militarymod.asw.ready"), 0xFF70E080));
		}
		CornerHud.draw(g, mc, CornerHud.Corner.BOTTOM_RIGHT, weapons);

		List<CornerHud.Line> sonar = CornerHud.lines();
		sonar.add(SonarLine.line(mc, boat.sonarDistance(), boat.sonarYaw(), boat.sonarMine(), boat.sonarTorpedo(), boat.sonarFriendly(),
			(int) AswBoatEntity.SONAR_RANGE));
		if (boat.lockDistance() >= 0) {
			int number = boat.lockNumber();
			Object direction = Component.translatable("compass." + Sonar.octant(boat.lockYaw()));
			Component lock = number == 0
				? Component.translatable("hud.militarymod.asw.lock_lost", boat.lockDistance(), direction)
				: Component.translatable(number % 100 > 1 ? "hud.militarymod.asw.lock_of" : "hud.militarymod.asw.lock",
					boat.lockDistance(), direction, Sonar.compass(boat.lockYaw()), number / 100, number % 100);
			sonar.add(new CornerHud.Line(lock, number == 0 ? 0xFFB09070 : 0xFFFF7050));
		}
		CornerHud.draw(g, mc, CornerHud.Corner.TOP_RIGHT, sonar);

		List<CornerHud.Line> corner = CornerHud.lines();
		if (!captain && boat.mode() != 0) {
			corner.add(new CornerHud.Line(Component.translatable("hud.militarymod.asw.mode." + boat.mode()), 0xFF70E0A0));
		}
		if (CornerHud.hintsVisible(mc, boat.getId(), captain ? 0 : 1)) {
			CornerHud.addAll(corner, Component.translatable(captain ? "hud.militarymod.asw.keys" : "hud.militarymod.asw.keys_crew",
				MilitaryModClient.jetWeaponKey.getTranslatedKeyMessage(), MilitaryModClient.gunshipAutopilotKey.getTranslatedKeyMessage(),
				MilitaryModClient.sonarTargetKey.getTranslatedKeyMessage()), 0xFF90A0B0);
		}
		CornerHud.draw(g, mc, CornerHud.Corner.TOP_LEFT, corner);
	}
}
