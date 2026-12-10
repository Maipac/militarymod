package de.militarymod.client;

import de.militarymod.entity.AttackHelicopterEntity;
import de.militarymod.item.AmmoHelper;
import de.militarymod.item.ModItems;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.HitResult;

/** Heads-up display of the attack helicopter: flight data, weapons, the range under the crosshair and the key hints. */
final class HelicopterHud {
	private static int lastHeli = -1;
	private static int lastSeat = -1;

	private HelicopterHud() {}

	/** Forget the last station when the player leaves the helicopter. */
	static void reset() {
		lastHeli = -1;
		lastSeat = -1;
	}

	/** Moving to the gunner's seat puts the camera into first person: aiming and the sensor zoom need it. */
	static void stationChanged(Minecraft mc, AttackHelicopterEntity heli, int seat) {
		if (heli.getId() == lastHeli && seat == lastSeat) {
			return;
		}
		lastHeli = heli.getId();
		lastSeat = seat;
		GunshipView.index = 0;
		if (seat == AttackHelicopterEntity.SEAT_GUNNER && !mc.options.getCameraType().isFirstPerson()) {
			mc.options.setCameraType(CameraType.FIRST_PERSON);
		}
	}

	static void draw(GuiGraphicsExtractor g, Minecraft mc, AttackHelicopterEntity heli, int seat, float partialTick) {
		if (mc.player == null) {
			return;
		}
		int w = g.guiWidth();
		int h = g.guiHeight();
		boolean gunner = seat == AttackHelicopterEntity.SEAT_GUNNER;
		int zoom = GunshipView.zoom();
		boolean sensor = gunner && zoom > 1 && mc.options.getCameraType().isFirstPerson();
		if (sensor) {
			sensorOverlay(g, w, h);
		}

		int x = 6;
		int y = 6;
		Component title = Component.translatable("helicopter.militarymod.seat." + Math.max(0, seat)).copy()
			.append(" · ").append(Component.translatable("hud.militarymod.heli.crew", heli.getPassengers().size(), AttackHelicopterEntity.SEATS));
		line(g, mc, title, x, y, 0xFF70E0FF);
		y += 11;
		float rotor = heli.rotor();
		boolean spinningUp = rotor < AttackHelicopterEntity.LIFT_ROTOR;
		line(g, mc, Component.translatable("hud.militarymod.heli.flight", Math.round(heli.shownSpeed() * 72.0F), (int) heli.getY(), Math.round(rotor * 100)),
			x, y, spinningUp ? 0xFFFFC040 : 0xFFFFFFFF);
		y += 11;
		line(g, mc, Component.translatable("hud.militarymod.heli.hull", (int) heli.getHealth(), (int) heli.getMaxHealth()), x, y, 0xFFFFFFFF);
		y += 11;
		boolean creative = mc.player.getAbilities().instabuild;
		int rounds = creative ? -1 : AmmoHelper.count(mc.player, ModItems.BULLET_50BMG);
		line(g, mc, Component.translatable("hud.militarymod.heli.gun", rounds < 0 ? "∞" : String.valueOf(rounds)), x, y,
			rounds == 0 ? 0xFFFF5050 : 0xFFFFFFFF);
		y += 11;
		boolean missiles = heli.weapon() == AttackHelicopterEntity.WEAPON_MISSILES;
		line(g, mc, Component.translatable("hud.militarymod.heli.rockets", missiles ? "  " : "▶ ", heli.rockets(), AttackHelicopterEntity.MAX_ROCKETS), x, y,
			missiles ? 0xFFB0B0B0 : (heli.rockets() > 0 || creative ? 0xFFFFE040 : 0xFFFF5050));
		y += 11;
		line(g, mc, Component.translatable("hud.militarymod.heli.missiles", missiles ? "▶ " : "  ", heli.missiles(), AttackHelicopterEntity.MAX_MISSILES), x, y,
			!missiles ? 0xFFB0B0B0 : (heli.missiles() > 0 || creative ? 0xFFFFE040 : 0xFFFF5050));
		y += 11;
		HitResult hit = mc.player.pick(HelicopterAim.RANGE, partialTick, false);
		if (hit.getType() != HitResult.Type.MISS) {
			int range = (int) Math.round(hit.getLocation().distanceTo(mc.player.getEyePosition(partialTick)));
			line(g, mc, Component.translatable("hud.militarymod.heli.range", range), x, y, 0xFFFFFFFF);
			y += 11;
		}
		if (gunner) {
			line(g, mc, Component.translatable("hud.militarymod.gunship.zoom", zoom), x, y, 0xFFB0FFB0);
			y += 11;
		}
		Component keys = gunner
			? Component.translatable("hud.militarymod.heli.keys_gunner", MilitaryModClient.jetWeaponKey.getTranslatedKeyMessage(),
				MilitaryModClient.gunshipSeatKey.getTranslatedKeyMessage(), MilitaryModClient.flareKey.getTranslatedKeyMessage())
			: Component.translatable("hud.militarymod.heli.keys_pilot", mc.options.keyJump.getTranslatedKeyMessage(),
				mc.options.keySprint.getTranslatedKeyMessage(), MilitaryModClient.jetWeaponKey.getTranslatedKeyMessage(),
				MilitaryModClient.gunshipSeatKey.getTranslatedKeyMessage(), MilitaryModClient.flareKey.getTranslatedKeyMessage());
		line(g, mc, keys, x, y + 2, 0xFF90A0B0);

		if (spinningUp && heli.getPassengers().size() > 0 && mc.player.tickCount / 5 % 2 == 0) {
			g.centeredText(mc.font, Component.translatable("hud.militarymod.heli.spooling"), w / 2, h / 2 + 24, 0xFFFFC040);
		}
	}

	private static void line(GuiGraphicsExtractor g, Minecraft mc, Component text, int x, int y, int color) {
		int tw = mc.font.width(text);
		g.fill(x - 3, y - 2, x + tw + 3, y + 9, 0x90000000);
		g.text(mc.font, text, x, y, color, true);
	}

	/** Monochrome-green sensor look of the gunner's zoom: tint, darkened edges, scan lines. */
	private static void sensorOverlay(GuiGraphicsExtractor g, int w, int h) {
		g.fill(0, 0, w, h, 0x2A20FF50);
		int edge = Math.max(10, Math.min(w, h) / 10);
		g.fill(0, 0, w, edge, 0x80000000);
		g.fill(0, h - edge, w, h, 0x80000000);
		g.fill(0, edge, edge, h - edge, 0x80000000);
		g.fill(w - edge, edge, w, h - edge, 0x80000000);
		for (int y = edge; y < h - edge; y += 3) {
			g.fill(edge, y, w - edge, y + 1, 0x10000000);
		}
	}
}
