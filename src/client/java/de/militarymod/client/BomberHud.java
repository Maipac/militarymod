package de.militarymod.client;

import de.militarymod.entity.HeavyBomberEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** Heads-up display of the heavy bomber: flight data, the bomb bay with the selected kind, and the bomb sight. */
final class BomberHud {
	private BomberHud() {}

	static void draw(GuiGraphicsExtractor g, Minecraft mc, HeavyBomberEntity jet, float partialTick) {
		if (mc.player == null) {
			return;
		}
		int w = g.guiWidth();
		int h = g.guiHeight();
		boolean airborne = !jet.onGround();
		if (jet.total() > 0 && airborne) {
			BombSight.draw(g, mc, jet, partialTick);
		}
		boolean stall = jet.speed() < jet.stallSpeed() && airborne;
		Component flight = Component.translatable("hud.militarymod.bomber", (int) Math.round(jet.speed() * 72.0), (int) jet.getY(),
			Math.round(jet.throttle() * 100), (int) jet.getHealth(), (int) jet.getMaxHealth());
		box(g, mc, flight, (w - mc.font.width(flight)) / 2, h - 96, stall ? 0xFFFF5050 : 0xFF60E0FF);

		// the bay: one entry per kind of bomb, the selected one highlighted
		Component[] entries = new Component[HeavyBomberEntity.KINDS];
		int total = 0;
		for (int k = 0; k < entries.length; k++) {
			entries[k] = Component.literal((jet.selected() == k ? "▶ " : "  ") + HeavyBomberEntity.itemOf(k).getDefaultInstance().getHoverName().getString()
				+ " " + jet.count(k));
			total += mc.font.width(entries[k]) + 14;
		}
		int x = (w - total) / 2 + 7;
		int y = h - 112;
		g.fill(x - 7, y - 3, x + total - 7, y + 11, 0x90000000);
		for (int k = 0; k < entries.length; k++) {
			int color = jet.count(k) <= 0 ? 0xFFFF5050 : jet.selected() == k ? 0xFFFFE040 : 0xFFB0B0B0;
			g.text(mc.font, entries[k], x, y, color, true);
			x += mc.font.width(entries[k]) + 14;
		}
		Component keys = Component.translatable("hud.militarymod.bomber.keys", MilitaryModClient.jetWeaponKey.getTranslatedKeyMessage(),
			MilitaryModClient.flareKey.getTranslatedKeyMessage());
		box(g, mc, keys, 6, 6, 0xFF90A0B0);
		Component camera = Component.translatable(BomberCamera.sightOn() ? "hud.militarymod.bomber.cam_sight" : "hud.militarymod.bomber.cam_chase",
			MilitaryModClient.bombSightKey.getTranslatedKeyMessage(), BomberCamera.distance());
		box(g, mc, camera, 6, 20, BomberCamera.sightOn() ? 0xFFFFE040 : 0xFF90A0B0);
		if (stall && mc.player.tickCount / 5 % 2 == 0) {
			g.centeredText(mc.font, Component.translatable("hud.militarymod.jet_stall"), w / 2, h / 2 + 20, 0xFFFF4040);
		}
	}

	private static void box(GuiGraphicsExtractor g, Minecraft mc, Component text, int x, int y, int color) {
		int tw = mc.font.width(text);
		g.fill(x - 4, y - 3, x + tw + 4, y + 11, 0x90000000);
		g.text(mc.font, text, x, y, color, true);
	}
}
