package de.militarymod.client;

import de.militarymod.entity.AswBoatEntity;
import de.militarymod.entity.Sonar;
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
		int w = g.guiWidth();
		int h = g.guiHeight();
		boolean captain = boat.seatOf(mc.player) == 0;
		int knots = (int) Math.round(Math.abs(boat.speedNow()) * KNOTS);
		Component status = Component.translatable(captain ? "hud.militarymod.asw.status" : "hud.militarymod.asw.status_crew", boat.getName(), knots,
			Math.round(boat.throttle() * 100) + "%", (int) boat.getHealth(), (int) boat.getMaxHealth());
		box(g, mc, status, (w - mc.font.width(status)) / 2, h - 96, 0xFF60E0FF);

		boolean mines = boat.minesSelected();
		BlockPos target = boat.target();
		Component weapons = Component.translatable("hud.militarymod.asw.weapons",
			(mines ? "" : "▶ ") + Component.translatable("hud.militarymod.asw.weapon.0").getString() + " " + boat.torpedoes(),
			(mines ? "▶ " : "") + Component.translatable("hud.militarymod.asw.weapon.1").getString() + " " + boat.mines(),
			target == null ? Component.translatable("hud.militarymod.ship.no_target") : Component.literal(target.getX() + " / " + target.getZ()));
		int stock = mines ? boat.mines() : boat.torpedoes();
		box(g, mc, weapons, (w - mc.font.width(weapons)) / 2, h - 112, stock == 0 ? 0xFFFF5050 : 0xFFFFE040);

		Component ready;
		int readyColor;
		if (stock == 0) {
			ready = Component.translatable("hud.militarymod.asw.empty");
			readyColor = 0xFFFF5050;
		} else if (boat.reload() > 0) {
			ready = Component.translatable("hud.militarymod.asw.reload", (boat.reload() + 19) / 20);
			readyColor = 0xFFFFB040;
		} else {
			ready = Component.translatable("hud.militarymod.asw.ready");
			readyColor = 0xFF70E080;
		}
		box(g, mc, ready, (w - mc.font.width(ready)) / 2, h - 128, readyColor);

		SonarLine.draw(g, mc, boat.sonarDistance(), boat.sonarYaw(), boat.sonarMine(), boat.sonarTorpedo(), boat.sonarFriendly(), (int) AswBoatEntity.SONAR_RANGE, w, h - 144);

		if (boat.lockDistance() >= 0) {
			int number = boat.lockNumber();
			Object direction = Component.translatable("compass." + Sonar.octant(boat.lockYaw()));
			Component lock = number == 0
				? Component.translatable("hud.militarymod.asw.lock_lost", boat.lockDistance(), direction)
				: Component.translatable(number % 100 > 1 ? "hud.militarymod.asw.lock_of" : "hud.militarymod.asw.lock",
					boat.lockDistance(), direction, Sonar.compass(boat.lockYaw()), number / 100, number % 100);
			box(g, mc, lock, (w - mc.font.width(lock)) / 2, h - 160, number == 0 ? 0xFFB09070 : 0xFFFF7050);
		}

		Component keys = Component.translatable(captain ? "hud.militarymod.asw.keys" : "hud.militarymod.asw.keys_crew",
			MilitaryModClient.jetWeaponKey.getTranslatedKeyMessage(), MilitaryModClient.gunshipAutopilotKey.getTranslatedKeyMessage(),
			MilitaryModClient.sonarTargetKey.getTranslatedKeyMessage());
		box(g, mc, keys, 6, 6, 0xFF90A0B0);
		if (!captain && boat.mode() != 0) {
			Component mode = Component.translatable("hud.militarymod.asw.mode." + boat.mode());
			box(g, mc, mode, 6, 22, 0xFF70E0A0);
		}
	}

	private static void box(GuiGraphicsExtractor g, Minecraft mc, Component text, int x, int y, int color) {
		int tw = mc.font.width(text);
		g.fill(x - 4, y - 3, x + tw + 4, y + 11, 0x90000000);
		g.text(mc.font, text, x, y, color, true);
	}
}
