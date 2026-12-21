package de.militarymod.client;

import de.militarymod.entity.SubmarineEntity;
import de.militarymod.missile.MissileType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** Heads-up display on board the submarine: depth gauge, helm data, the tubes and the key hints. */
final class SubmarineHud {
	private SubmarineHud() {}

	/** Blocks per tick to knots (one block is a metre, a tick a twentieth of a second). */
	private static final double KNOTS = 20.0 * 1.944;
	/** The gauge on the right shows this many metres below the surface. */
	private static final int GAUGE_METRES = 40;
	/** A missile only leaves a boat that has (nearly) stopped, see SubmarineEntity. */
	private static final double LAUNCH_SPEED = 0.12;

	static void draw(GuiGraphicsExtractor g, Minecraft mc, SubmarineEntity sub) {
		if (mc.player == null) {
			return;
		}
		int w = g.guiWidth();
		int h = g.guiHeight();
		boolean captain = sub.isCaptain(mc.player);
		double speed = sub.speedNow();
		int knots = (int) Math.round(Math.abs(speed) * KNOTS);
		// the boat's depth is that of its axis, a block and a half below the top of the hull
		int metres = Math.max(0, Math.round(sub.depth() + (float) (SubmarineEntity.HULL_H / 2.0)));
		String state = sub.surfaced() ? "surfaced" : sub.periscopeDepth() ? "periscope" : "submerged";
		Component status = Component.translatable(captain ? "hud.militarymod.sub.status" : "hud.militarymod.sub.status_crew", sub.getName(),
			Component.translatable("hud.militarymod.sub.state." + state), metres, knots, Math.round(sub.throttle() * 100) + "%",
			(int) sub.getHealth(), (int) sub.getMaxHealth());
		box(g, mc, status, (w - mc.font.width(status)) / 2, h - 96, sub.submerged() ? 0xFF60B0FF : 0xFF60E0FF);

		boolean ballistic = sub.selectedMissile() == MissileType.BALLISTIC;
		BlockPos target = sub.target();
		Component weapons = Component.translatable("hud.militarymod.sub.tubes",
			(ballistic ? "" : "▶ ") + Component.translatable("hud.militarymod.slot.cruise").getString() + " " + sub.cruise(),
			(ballistic ? "▶ " : "") + Component.translatable("hud.militarymod.slot.ballistic").getString() + " " + sub.ballistic(),
			SubmarineEntity.TUBES,
			target == null ? Component.translatable("hud.militarymod.ship.no_target") : Component.literal(target.getX() + " / " + target.getZ()));
		box(g, mc, weapons, (w - mc.font.width(weapons)) / 2, h - 112, sub.stock() == 0 ? 0xFFFF5050 : 0xFFFFE040);

		Component ready;
		int readyColor;
		if (sub.stock() == 0) {
			ready = Component.translatable("hud.militarymod.sub.empty");
			readyColor = 0xFFFF5050;
		} else if (Math.abs(speed) > LAUNCH_SPEED) {
			ready = Component.translatable("hud.militarymod.sub.too_fast");
			readyColor = 0xFFFF9050;
		} else if (sub.reload() > 0) {
			ready = Component.translatable("hud.militarymod.sub.reload", (sub.reload() + 19) / 20);
			readyColor = 0xFFFFB040;
		} else {
			ready = Component.translatable("hud.militarymod.sub.ready");
			readyColor = 0xFF70E080;
		}
		box(g, mc, ready, (w - mc.font.width(ready)) / 2, h - 128, readyColor);

		Component keys = Component.translatable(captain ? "hud.militarymod.sub.keys" : "hud.militarymod.sub.keys_crew",
			mc.options.keyJump.getTranslatedKeyMessage(), mc.options.keySprint.getTranslatedKeyMessage(),
			MilitaryModClient.jetWeaponKey.getTranslatedKeyMessage(), MilitaryModClient.gunshipAutopilotKey.getTranslatedKeyMessage());
		box(g, mc, keys, 6, 6, 0xFF90A0B0);

		drawGauge(g, mc, sub, w, h, metres);
	}

	/** The depth gauge: a bar from the surface down, with a marker where the boat is and a tick every ten metres. */
	private static void drawGauge(GuiGraphicsExtractor g, Minecraft mc, SubmarineEntity sub, int w, int h, int metres) {
		int x = w - 26;
		int top = h / 2 - 70;
		int bottom = h / 2 + 70;
		g.fill(x - 3, top - 12, x + 25, bottom + 4, 0x90000000);
		g.fill(x + 8, top, x + 10, bottom, 0xFF3060A0);
		for (int m = 0; m <= GAUGE_METRES; m += 10) {
			int y = top + (bottom - top) * m / GAUGE_METRES;
			g.fill(x + 4, y, x + 14, y + 1, 0xFF80B0E0);
			g.text(mc.font, String.valueOf(m), x + 16, y - 4, 0xFFB0D0F0, false);
		}
		int y = top + (bottom - top) * Math.min(metres, GAUGE_METRES) / GAUGE_METRES;
		int color = sub.surfaced() ? 0xFF60E0FF : sub.periscopeDepth() ? 0xFFFFE040 : 0xFFFF9040;
		g.fill(x, y - 2, x + 20, y + 3, color);
		g.text(mc.font, Component.translatable("hud.militarymod.sub.depth"), x - 1, top - 10, 0xFFB0D0F0, false);
	}

	private static void box(GuiGraphicsExtractor g, Minecraft mc, Component text, int x, int y, int color) {
		int tw = mc.font.width(text);
		g.fill(x - 4, y - 3, x + tw + 4, y + 11, 0x90000000);
		g.text(mc.font, text, x, y, color, true);
	}
}
