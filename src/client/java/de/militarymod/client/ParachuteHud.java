package de.militarymod.client;

import de.militarymod.entity.ParachuteEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/** The line under a parachute: height above the ground, the descent rate and the controls. */
final class ParachuteHud {
	private ParachuteHud() {}

	static void draw(GuiGraphicsExtractor g, Minecraft mc, ParachuteEntity chute) {
		if (mc.level == null || mc.player == null) {
			return;
		}
		Vec3 from = chute.position();
		net.minecraft.world.phys.BlockHitResult hit = mc.level.clip(new net.minecraft.world.level.ClipContext(from, from.add(0, -400, 0),
			net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.ANY, chute));
		int height = hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? 400 : (int) (from.y - hit.getLocation().y);
		Vec3 v = chute.getDeltaMovement();
		Component line = Component.translatable("hud.militarymod.parachute", height >= 400 ? "400+" : String.valueOf(height),
			Math.round(-v.y * 20.0 * 10.0) / 10.0, Math.round(v.horizontalDistance() * 72.0));
		int w = g.guiWidth();
		int h = g.guiHeight();
		int x = (w - mc.font.width(line)) / 2;
		g.fill(x - 4, h - 99, x + mc.font.width(line) + 4, h - 85, 0x90000000);
		g.text(mc.font, line, x, h - 96, 0xFF60E0FF, true);
		Component keys = Component.translatable("hud.militarymod.parachute.keys");
		g.fill(2, 3, 10 + mc.font.width(keys), 17, 0x90000000);
		g.text(mc.font, keys, 6, 6, 0xFF90A0B0, true);
	}
}
