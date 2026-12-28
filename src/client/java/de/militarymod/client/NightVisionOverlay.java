package de.militarymod.client;

import de.militarymod.MilitaryMod;
import de.militarymod.item.ProtectiveGear;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;

/** The green picture seen through switched-on goggles, drawn under the rest of the HUD. */
final class NightVisionOverlay {
	private static final Identifier TEXTURE = MilitaryMod.id("textures/misc/night_vision.png");

	private NightVisionOverlay() {}

	static void draw(GuiGraphicsExtractor graphics, Minecraft mc) {
		if (mc.player == null || !mc.options.getCameraType().isFirstPerson() || DroneClient.controlling()
			|| !ProtectiveGear.gogglesOn(mc.player.getItemBySlot(EquipmentSlot.HEAD))) {
			return;
		}
		int w = graphics.guiWidth();
		int h = graphics.guiHeight();
		graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, 0, 0, 0.0F, 0.0F, w, h, w, h);
		// faint scan lines that crawl slowly downwards
		for (int y = mc.player.tickCount / 2 % 4; y < h; y += 4) {
			graphics.fill(RenderPipelines.GUI, 0, y, w, y + 1, 0x16000000);
		}
	}
}
