package de.militarymod.client;

import de.militarymod.client.controller.ControllerInput;
import de.militarymod.client.controller.DroneControl;
import de.militarymod.entity.DroneEntity;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** What the drone pilot sees: camera frame, crosshair, battery, signal and flight data - with static when the signal gets weak. */
final class DroneHud {
	private DroneHud() {}

	static void draw(GuiGraphicsExtractor g, Minecraft mc, DroneEntity drone) {
		int w = g.guiWidth();
		int h = g.guiHeight();
		double dist = drone.linkDistance(mc.player);
		double signal = Mth.clamp(1.0 - (dist / drone.range() - 0.6) / 0.4, 0.0, 1.0);
		int batteryPercent = Math.round(100.0F * drone.battery() / drone.maxBattery());
		boolean kamikaze = drone.armed();
		boolean falcon = drone.falcon();

		// camera vignette
		for (int i = 0; i < 10; i++) {
			int c = (0x60 - i * 9) << 24;
			int t = 6;
			int o = i * t;
			g.fill(o, o, w - o, o + t, c);
			g.fill(o, h - o - t, w - o, h - o, c);
			g.fill(o, o + t, o + t, h - o - t, c);
			g.fill(w - o - t, o + t, w - o, h - o - t, c);
		}

		// crosshair
		int cx = w / 2;
		int cy = h / 2;
		int col = kamikaze ? 0xFFFF4040 : 0xFFE0FFE0;
		g.fill(cx - 12, cy, cx - 4, cy + 1, col);
		g.fill(cx + 4, cy, cx + 12, cy + 1, col);
		g.fill(cx, cy - 12, cx + 1, cy - 4, col);
		g.fill(cx, cy + 4, cx + 1, cy + 12, col);
		if (kamikaze) {
			g.fill(cx - 20, cy - 20, cx - 12, cy - 19, col);
			g.fill(cx - 20, cy - 20, cx - 19, cy - 12, col);
			g.fill(cx + 12, cy - 20, cx + 20, cy - 19, col);
			g.fill(cx + 19, cy - 20, cx + 20, cy - 12, col);
			g.fill(cx - 20, cy + 19, cx - 12, cy + 20, col);
			g.fill(cx - 20, cy + 12, cx - 19, cy + 20, col);
			g.fill(cx + 12, cy + 19, cx + 20, cy + 20, col);
			g.fill(cx + 19, cy + 12, cx + 20, cy + 20, col);
		} else {
			Vec3 from = drone.getEyePosition();
			Vec3 to = from.add(Vec3.directionFromRotation(mc.player.getXRot(), mc.player.getYRot()).scale(DroneEntity.MARK_RANGE));
			BlockHitResult hit = mc.level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, drone));
			if (hit.getType() != HitResult.Type.MISS) {
				g.text(mc.font, Component.translatable("hud.militarymod.drone.range", (int) hit.getLocation().distanceTo(from)), cx + 16, cy + 6, col, true);
			}
		}

		// flight data
		int speed = (int) Math.round(drone.getDeltaMovement().length() * 72.0);
		int bcol = batteryPercent < 20 ? 0xFFFF5050 : batteryPercent < 50 ? 0xFFFFD040 : 0xFF60FF60;
		box(g, mc, Component.translatable(falcon ? "hud.militarymod.drone.fuel" : "hud.militarymod.drone.battery", batteryPercent), 8, 8, bcol);
		box(g, mc, Component.translatable("hud.militarymod.drone.signal", (int) Math.round(signal * 100)), 8, 24, signal < 0.35 ? 0xFFFF5050 : 0xFF60E0FF);
		box(g, mc, Component.translatable("hud.militarymod.drone.flight", (int) drone.getY(), speed, (int) dist), 8, 40, 0xFFE0E0E0);
		ControllerInput.Status radio = ControllerInput.status();
		if (radio == ControllerInput.Status.ACTIVE) {
			boolean locked = DroneControl.throttleLocked() && !ControllerInput.measuring();
			if (locked) {
				box(g, mc, Component.translatable(DroneControl.unlockHint(drone)), 8, 56, 0xFFFFD040);
			} else {
				box(g, mc, Component.translatable(ControllerInput.restMoved() ? "hud.militarymod.drone.radio_centered" : "hud.militarymod.drone.radio"), 8, 56, 0xFF80FF80);
			}
		} else if (radio == ControllerInput.Status.NOT_CALIBRATED) {
			box(g, mc, Component.translatable("hud.militarymod.drone.radio_calibrate", MilitaryModClient.controllerKey.getTranslatedKeyMessage()), 8, 56, 0xFFFFD040);
		}
		Component keys1 = Component.translatable(falcon ? "hud.militarymod.drone.keys_fly_falcon" : "hud.militarymod.drone.keys_fly");
		Component keys2 = Component.translatable(falcon ? "hud.militarymod.drone.keys_falcon" : kamikaze ? "hud.militarymod.drone.keys_kamikaze" : "hud.militarymod.drone.keys_recon",
			MilitaryModClient.reloadKey.getTranslatedKeyMessage());
		g.text(mc.font, keys1, (w - mc.font.width(keys1)) / 2, h - 26, 0xFFC0C0C0, true);
		g.text(mc.font, keys2, (w - mc.font.width(keys2)) / 2, h - 14, 0xFFC0C0C0, true);
		if (kamikaze) {
			Component arm = Component.translatable("hud.militarymod.drone.warhead");
			g.centeredText(mc.font, arm, w / 2, 30, 0xFFFF5050);
		}

		// static: the weaker the signal, the more
		if (signal < 0.7) {
			Random r = new Random(mc.level.getGameTime() * 31 + 7);
			int lines = (int) ((0.7 - signal) * 90);
			for (int i = 0; i < lines; i++) {
				int y = r.nextInt(h);
				int a = 0x18 + r.nextInt(0x30);
				g.fill(r.nextInt(w / 3), y, w - r.nextInt(w / 3), y + 1 + r.nextInt(3), a << 24 | 0xFFFFFF);
			}
		}
	}

	private static void box(GuiGraphicsExtractor g, Minecraft mc, Component text, int x, int y, int color) {
		int tw = mc.font.width(text);
		g.fill(x - 4, y - 3, x + tw + 4, y + 11, 0x90000000);
		g.text(mc.font, text, x, y, color, true);
	}
}
