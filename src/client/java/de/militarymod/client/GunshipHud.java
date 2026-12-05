package de.militarymod.client;

import de.militarymod.entity.GunshipEntity;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.HitResult;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;

/** Heads-up display of the gunship: flight data for the pilot, sensor view and gun status for the stations. */
final class GunshipHud {
	private static long reloadStart = Long.MIN_VALUE;
	private static int reloadSeat = -1;

	private GunshipHud() {}

	/** Called when the local crew member pulls the trigger, to animate the reload bar. */
	static void onFire(GunshipEntity ship, int seat, Minecraft mc) {
		if (mc.player == null || !ship.inFieldOfFire(seat, mc.player.getYRot(), mc.player.getXRot())) {
			return;
		}
		long now = ship.level().getGameTime();
		if (reloadSeat != seat || now - reloadStart >= GunshipEntity.cooldownTicks(seat)) {
			reloadSeat = seat;
			reloadStart = now;
		}
	}

	static void draw(GuiGraphicsExtractor g, Minecraft mc, GunshipEntity ship, int seat, float partialTick) {
		if (mc.player == null) {
			return;
		}
		int w = g.guiWidth();
		int h = g.guiHeight();
		boolean station = seat > GunshipEntity.SEAT_PILOT;
		int zoom = GunshipView.zoom();
		if (station && zoom > 1 && mc.options.getCameraType().isFirstPerson()) {
			sensorOverlay(g, w, h);
		}
		if (ship.autopilot()) {
			orbitMarker(g, mc, ship);
		}
		if (station) {
			reticle(g, w / 2, h / 2, zoom > 1 ? 22 : 12, ship.inFieldOfFire(seat, mc.player.getYRot(), mc.player.getXRot()) ? 0xFFE0FFE0 : 0xFFFF5050);
		}

		// status box, top left
		int x = 6;
		int y = 6;
		Component title = Component.translatable("gunship.militarymod.seat." + Math.max(0, seat)).copy()
			.append(" · ").append(Component.translatable("hud.militarymod.gunship.crew", ship.getPassengers().size(), GunshipEntity.SEATS));
		line(g, mc, title, x, y, 0xFF70E0FF);
		y += 11;
		if (ship.autopilot()) {
			Vec3 o = ship.orbitCenter();
			line(g, mc, Component.translatable("hud.militarymod.gunship.autopilot_on", (int) o.x, (int) o.z, (int) o.y), x, y, 0xFF60FF90);
		} else {
			line(g, mc, Component.translatable("hud.militarymod.gunship.autopilot_off"), x, y, 0xFFB0B0B0);
		}
		y += 11;
		if (station) {
			int ammo = ship.ammo(seat);
			boolean creative = mc.player.getAbilities().instabuild;
			Component ammoText = Component.translatable("hud.militarymod.gunship.ammo", creative ? "∞" : String.valueOf(ammo), GunshipEntity.maxAmmo(seat));
			line(g, mc, ammoText, x, y, ammo > 0 || creative ? 0xFFFFFFFF : 0xFFFF5050);
			y += 11;
			HitResult hit = mc.player.pick(400.0, partialTick, false);
			if (hit.getType() != HitResult.Type.MISS) {
				int range = (int) Math.round(hit.getLocation().distanceTo(mc.player.getEyePosition(partialTick)));
				line(g, mc, Component.translatable("hud.militarymod.gunship.range", range), x, y, 0xFFFFFFFF);
				y += 11;
			}
			Component sensor = Component.translatable("hud.militarymod.gunship.zoom", zoom);
			if (GunshipAim.stabilized()) {
				sensor = sensor.copy().append(" · ").append(Component.translatable("hud.militarymod.gunship.stabilized"));
			}
			line(g, mc, sensor, x, y, 0xFFB0FFB0);
			y += 11;
			// reload bar
			int cooldown = GunshipEntity.cooldownTicks(seat);
			long since = ship.level().getGameTime() - reloadStart;
			if (reloadSeat == seat && cooldown > 8 && since < cooldown) {
				int bw = 80;
				int filled = (int) (bw * Math.min(1.0, (since + partialTick) / cooldown));
				g.fill(x, y + 1, x + bw + 2, y + 8, 0xA0000000);
				g.fill(x + 1, y + 2, x + 1 + filled, y + 7, 0xFFE0C040);
				g.text(mc.font, Component.translatable("hud.militarymod.gunship.reload"), x + bw + 6, y, 0xFFE0C040, true);
				y += 11;
			}
			if (!ship.inFieldOfFire(seat, mc.player.getYRot(), mc.player.getXRot())) {
				Component warn = Component.translatable(seat == GunshipEntity.SEAT_COMMAND ? "hud.militarymod.gunship.out_of_arc_rockets" : "hud.militarymod.gunship.out_of_arc");
				g.centeredText(mc.font, warn, w / 2, h / 2 + 30, 0xFFFF5050);
			}
		} else {
			float speed = ship.shownSpeed();
			line(g, mc, Component.translatable("hud.militarymod.gunship.pilot", Math.round(speed * 72.0F), (int) ship.getY(),
				Math.round(ship.shownThrottle() * 100), (int) ship.getHealth(), (int) ship.getMaxHealth()), x, y,
				speed < GunshipEntity.STALL_SPEED && !ship.onGround() ? 0xFFFF5050 : 0xFFFFFFFF);
			y += 11;
			if (speed < GunshipEntity.STALL_SPEED && !ship.onGround() && mc.player.tickCount / 5 % 2 == 0) {
				g.centeredText(mc.font, Component.translatable("hud.militarymod.jet_stall"), w / 2, h / 2 + 20, 0xFFFF4040);
			}
		}
		String keys = switch (seat) {
			case GunshipEntity.SEAT_PILOT -> "hud.militarymod.gunship.keys_pilot";
			case GunshipEntity.SEAT_COMMAND -> "hud.militarymod.gunship.keys_command";
			default -> "hud.militarymod.gunship.keys_gunner";
		};
		Component keyHint = Component.translatable(keys,
			MilitaryModClient.gunshipSeatKey.getTranslatedKeyMessage(), MilitaryModClient.gunshipAutopilotKey.getTranslatedKeyMessage());
		line(g, mc, keyHint, x, y + 2, 0xFF90A0B0);
	}

	/** Marks the point on the ground the autopilot circles around; pinned to the screen edge when out of view. */
	private static void orbitMarker(GuiGraphicsExtractor g, Minecraft mc, GunshipEntity ship) {
		Vec3 o = ship.orbitCenter();
		int bx = Mth.floor(o.x);
		int bz = Mth.floor(o.z);
		if (mc.level == null || !mc.level.hasChunk(bx >> 4, bz >> 4)) {
			return;
		}
		Vec3 point = new Vec3(o.x, mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz), o.z);
		Camera camera = mc.gameRenderer.mainCamera();
		Vec3 to = point.subtract(camera.position());
		Vector3fc forward = camera.forwardVector();
		if (to.x * forward.x() + to.y * forward.y() + to.z * forward.z() <= 0.5) {
			return; // behind the camera
		}
		Vec3 ndc = mc.gameRenderer.projectPointToScreen(point);
		int w = g.guiWidth();
		int h = g.guiHeight();
		int x = (int) Math.round((ndc.x + 1.0) * 0.5 * w);
		int y = (int) Math.round((1.0 - ndc.y) * 0.5 * h);
		int color = 0xFF60FF90;
		if (x < 0 || x >= w || y < 0 || y >= h) {
			x = Math.max(8, Math.min(w - 9, x));
			y = Math.max(8, Math.min(h - 9, y));
			color = 0xFFFFC040;
		}
		// open square with a centre dot
		int r = 6;
		g.fill(x - r, y - r, x + r + 1, y - r + 1, color);
		g.fill(x - r, y + r, x + r + 1, y + r + 1, color);
		g.fill(x - r, y - r, x - r + 1, y + r + 1, color);
		g.fill(x + r, y - r, x + r + 1, y + r + 1, color);
		g.fill(x - 1, y - 1, x + 2, y + 2, color);
		g.text(mc.font, Component.translatable("hud.militarymod.gunship.orbit_marker", (int) Math.round(to.length())), x + r + 4, y - 4, color, true);
	}

	private static void line(GuiGraphicsExtractor g, Minecraft mc, Component text, int x, int y, int color) {
		int tw = mc.font.width(text);
		g.fill(x - 3, y - 2, x + tw + 3, y + 9, 0x90000000);
		g.text(mc.font, text, x, y, color, true);
	}

	/** Monochrome-green sensor look: tint, darkened edges, scan lines. */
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

	/** Corner brackets and a centre cross with a gap. */
	private static void reticle(GuiGraphicsExtractor g, int cx, int cy, int r, int color) {
		int l = Math.max(4, r / 2);
		// corners
		g.fill(cx - r, cy - r, cx - r + l, cy - r + 1, color);
		g.fill(cx - r, cy - r, cx - r + 1, cy - r + l, color);
		g.fill(cx + r - l + 1, cy - r, cx + r + 1, cy - r + 1, color);
		g.fill(cx + r, cy - r, cx + r + 1, cy - r + l, color);
		g.fill(cx - r, cy + r, cx - r + l, cy + r + 1, color);
		g.fill(cx - r, cy + r - l + 1, cx - r + 1, cy + r + 1, color);
		g.fill(cx + r - l + 1, cy + r, cx + r + 1, cy + r + 1, color);
		g.fill(cx + r, cy + r - l + 1, cx + r + 1, cy + r + 1, color);
		// cross
		int gap = 3;
		g.fill(cx - r / 2, cy, cx - gap, cy + 1, color);
		g.fill(cx + gap + 1, cy, cx + r / 2 + 1, cy + 1, color);
		g.fill(cx, cy - r / 2, cx + 1, cy - gap, color);
		g.fill(cx, cy + gap + 1, cx + 1, cy + r / 2 + 1, color);
	}
}
