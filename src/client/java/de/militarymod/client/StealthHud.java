package de.militarymod.client;

import de.militarymod.entity.StealthBomberEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** Heads-up display of the stealth bomber: flight data, the bomb bay, the stealth state and the guided bomb on its way. */
final class StealthHud {
	private StealthHud() {}

	static void draw(GuiGraphicsExtractor g, Minecraft mc, StealthBomberEntity jet, float partialTick) {
		if (mc.player == null) {
			return;
		}
		int w = g.guiWidth();
		int h = g.guiHeight();
		boolean airborne = !jet.onGround();
		boolean stall = jet.speed() < jet.stallSpeed() && airborne;
		Component flight = Component.translatable("hud.militarymod.stealth.flight", (int) Math.round(jet.speed() * 72.0), (int) jet.getY(),
			Math.round(jet.throttle() * 100), (int) jet.getHealth(), (int) jet.getMaxHealth());
		box(g, mc, flight, (w - mc.font.width(flight)) / 2, h - 96, stall ? 0xFFFF5050 : 0xFF70FFC0);
		Component bay = Component.translatable("hud.militarymod.stealth.bay", jet.nukes(), StealthBomberEntity.BAY_CAPACITY);
		box(g, mc, bay, (w - mc.font.width(bay)) / 2, h - 112, jet.nukes() > 0 ? 0xFFFFE040 : 0xFFFF5050);
		Component keys = Component.translatable("hud.militarymod.stealth.keys", MilitaryModClient.jetWeaponKey.getTranslatedKeyMessage());
		box(g, mc, keys, 6, 6, 0xFF90A0B0);
		box(g, mc, Component.translatable("hud.militarymod.stealth.cloak"), 6, 20, 0xFF70FFC0);
		if (StealthStrikeScreen.bombFlying()) {
			Component bomb = Component.translatable("hud.militarymod.stealth.bomb", StealthStrikeScreen.bombDistance());
			box(g, mc, bomb, (w - mc.font.width(bomb)) / 2, h - 128, mc.player.tickCount / 5 % 2 == 0 ? 0xFFFFE040 : 0xFFFF9020);
		}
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
