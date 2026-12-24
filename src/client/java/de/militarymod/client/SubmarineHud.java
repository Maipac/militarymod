package de.militarymod.client;

import de.militarymod.entity.SubmarineEntity;
import de.militarymod.missile.MissileType;
import java.util.List;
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
		boolean captain = sub.isCaptain(mc.player);
		double speed = sub.speedNow();
		int knots = (int) Math.round(Math.abs(speed) * KNOTS);
		// the boat's depth is that of its axis, a block and a half below the top of the hull
		int metres = Math.max(0, Math.round(sub.depth() + (float) (SubmarineEntity.HULL_H / 2.0)));
		String state = sub.surfaced() ? "surfaced" : sub.periscopeDepth() ? "periscope" : "submerged";
		int helmColor = sub.submerged() ? 0xFF60B0FF : 0xFF60E0FF;

		List<CornerHud.Line> helm = CornerHud.lines();
		helm.add(new CornerHud.Line(sub.getName(), helmColor));
		helm.add(new CornerHud.Line(Component.translatable("hud.militarymod.ship.hull", (int) sub.getHealth(), (int) sub.getMaxHealth()), helmColor));
		helm.add(new CornerHud.Line(Component.translatable("hud.militarymod.sub.dive",
			Component.translatable("hud.militarymod.sub.state." + state), metres), helmColor));
		helm.add(new CornerHud.Line(captain
			? Component.translatable("hud.militarymod.ship.speed", knots, Math.round(sub.throttle() * 100) + "%")
			: Component.translatable("hud.militarymod.ship.speed_crew", knots), helmColor));
		CornerHud.draw(g, mc, CornerHud.Corner.BOTTOM_LEFT, helm);

		boolean ballistic = sub.selectedMissile() == MissileType.BALLISTIC;
		BlockPos target = sub.target();
		int tubeColor = sub.stock() == 0 ? 0xFFFF5050 : 0xFFFFE040;
		List<CornerHud.Line> weapons = CornerHud.lines();
		weapons.add(new CornerHud.Line(Component.literal((ballistic ? "" : "▶ ")
			+ Component.translatable("hud.militarymod.slot.cruise").getString() + " " + sub.cruise()), tubeColor));
		weapons.add(new CornerHud.Line(Component.literal((ballistic ? "▶ " : "")
			+ Component.translatable("hud.militarymod.slot.ballistic").getString() + " " + sub.ballistic()), tubeColor));
		weapons.add(new CornerHud.Line(Component.translatable("hud.militarymod.sub.tubes", sub.stock(), SubmarineEntity.TUBES), tubeColor));
		weapons.add(new CornerHud.Line(Component.translatable("hud.militarymod.ship.target",
			target == null ? Component.translatable("hud.militarymod.ship.no_target") : Component.literal(target.getX() + " / " + target.getZ())), tubeColor));
		if (sub.stock() == 0) {
			weapons.add(new CornerHud.Line(Component.translatable("hud.militarymod.sub.empty"), 0xFFFF5050));
		} else if (Math.abs(speed) > LAUNCH_SPEED) {
			weapons.add(new CornerHud.Line(Component.translatable("hud.militarymod.sub.too_fast"), 0xFFFF9050));
		} else if (sub.reload() > 0) {
			weapons.add(new CornerHud.Line(Component.translatable("hud.militarymod.sub.reload", (sub.reload() + 19) / 20), 0xFFFFB040));
		} else {
			weapons.add(new CornerHud.Line(Component.translatable("hud.militarymod.sub.ready"), 0xFF70E080));
		}
		CornerHud.draw(g, mc, CornerHud.Corner.BOTTOM_RIGHT, weapons);

		if (CornerHud.hintsVisible(mc, sub.getId(), captain ? 0 : 1)) {
			List<CornerHud.Line> keys = CornerHud.lines();
			CornerHud.addAll(keys, Component.translatable(captain ? "hud.militarymod.sub.keys" : "hud.militarymod.sub.keys_crew",
				mc.options.keyJump.getTranslatedKeyMessage(), mc.options.keySprint.getTranslatedKeyMessage(),
				MilitaryModClient.jetWeaponKey.getTranslatedKeyMessage(), MilitaryModClient.gunshipAutopilotKey.getTranslatedKeyMessage()), 0xFF90A0B0);
			CornerHud.draw(g, mc, CornerHud.Corner.TOP_LEFT, keys);
		}

		drawGauge(g, mc, sub, metres);
	}

	/** The depth gauge: a bar from the surface down, with a marker where the boat is and a tick every ten metres. */
	private static void drawGauge(GuiGraphicsExtractor g, Minecraft mc, SubmarineEntity sub, int metres) {
		// same small size as the text, pinned to the middle of the right edge
		float s = CornerHud.scale(mc);
		g.pose().pushMatrix();
		g.pose().translate(g.guiWidth(), g.guiHeight() / 2);
		g.pose().scale(s, s);
		int x = -26;
		int top = -70;
		int bottom = 70;
		g.fill(x - 3, top - 12, x + 25, bottom + 4, 0x60000000);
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
		g.pose().popMatrix();
	}
}
