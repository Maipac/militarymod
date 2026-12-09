package de.militarymod.client;

import de.militarymod.block.RadarStationBlockEntity;
import de.militarymod.entity.FighterJetEntity;
import de.militarymod.entity.SpyPlaneEntity;
import de.militarymod.entity.StrikeJetEntity;
import de.militarymod.item.AmmoHelper;
import de.militarymod.ModComponents;
import de.militarymod.item.ModItems;
import de.militarymod.item.TargetDesignatorItem;
import de.militarymod.network.ModNetworking;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;

/** Heads-up display of the strike fighter: flight data, stores, a heading-up radar scope and the target marks. */
final class StrikeHud {
	private static final int SCOPE_R = 52;

	private StrikeHud() {}

	static void draw(GuiGraphicsExtractor g, Minecraft mc, FighterJetEntity jet, float partialTick) {
		if (mc.player == null || mc.level == null) {
			return;
		}
		int w = g.guiWidth();
		int h = g.guiHeight();
		marks3d(g, mc, jet, partialTick);
		scope(g, mc, jet, w - SCOPE_R - 8, h - SCOPE_R - 8);

		boolean spy = jet instanceof SpyPlaneEntity;
		Component text;
		if (jet instanceof StrikeJetEntity strike) {
			int rounds = mc.player.getAbilities().instabuild ? -1 : AmmoHelper.count(mc.player, ModItems.BULLET_50BMG);
			text = Component.translatable("hud.militarymod.strike", (int) Math.round(jet.speed() * 72.0), (int) jet.getY(),
				Math.round(jet.throttle() * 100), strike.missiles(), StrikeJetEntity.MAX_MISSILES, rounds < 0 ? "∞" : String.valueOf(rounds),
				(int) jet.getHealth(), (int) jet.getMaxHealth());
		} else {
			text = Component.translatable("hud.militarymod.spy", (int) Math.round(jet.speed() * 72.0), (int) jet.getY(),
				Math.round(jet.throttle() * 100), (int) jet.getHealth(), (int) jet.getMaxHealth());
		}
		boolean stall = jet.speed() < jet.stallSpeed() && !jet.onGround();
		box(g, mc, text, (w - mc.font.width(text)) / 2, h - 72, stall ? 0xFFFF5050 : 0xFF60E0FF);
		Component target;
		if (StrikeRadar.marks.isEmpty()) {
			target = Component.translatable(spy ? "hud.militarymod.spy.no_target" : "hud.militarymod.strike.no_target");
		} else {
			StrikeRadar.Mark m = StrikeRadar.marks.get(StrikeRadar.next);
			Vec3 p = StrikeRadar.position(m, mc.level, partialTick);
			int dist = (int) Math.sqrt(Mth.square(p.x - jet.getX()) + Mth.square(p.z - jet.getZ()));
			target = Component.translatable("hud.militarymod.strike.next", StrikeRadar.next + 1, StrikeRadar.marks.size(), m.label, dist);
		}
		box(g, mc, target, (w - mc.font.width(target)) / 2, h - 86, 0xFFFFE040);
		if (spy) {
			var designator = TargetDesignatorItem.find(mc.player);
			net.minecraft.core.BlockPos held = designator != null ? designator.get(ModComponents.TARGET) : null;
			Component line = designator == null ? Component.translatable("screen.militarymod.spy_radar.no_designator")
				: held == null ? Component.translatable("screen.militarymod.spy_radar.designator_empty")
				: Component.translatable("screen.militarymod.spy_radar.designator", held.getX(), held.getZ());
			box(g, mc, line, (w - mc.font.width(line)) / 2, h - 100, designator != null ? 0xFF60FF60 : 0xFFFF5050);
		}
		Component keys = spy
			? Component.translatable("hud.militarymod.spy.keys", MilitaryModClient.jetWeaponKey.getTranslatedKeyMessage())
			: Component.translatable("hud.militarymod.strike.keys", MilitaryModClient.jetWeaponKey.getTranslatedKeyMessage(),
				MilitaryModClient.flareKey.getTranslatedKeyMessage());
		box(g, mc, keys, 6, 6, 0xFF90A0B0);
		if (stall && mc.player.tickCount / 5 % 2 == 0) {
			g.centeredText(mc.font, Component.translatable("hud.militarymod.jet_stall"), w / 2, h / 2 + 20, 0xFFFF4040);
		}
	}

	private static void box(GuiGraphicsExtractor g, Minecraft mc, Component text, int x, int y, int color) {
		int tw = mc.font.width(text);
		g.fill(x - 4, y - 3, x + tw + 4, y + 11, 0x90000000);
		g.text(mc.font, text, x, y, color, true);
	}

	/** Diamonds over the marked targets in the 3D view, pinned to the screen edge when out of sight. */
	private static void marks3d(GuiGraphicsExtractor g, Minecraft mc, FighterJetEntity jet, float partialTick) {
		Camera camera = mc.gameRenderer.mainCamera();
		Vector3fc forward = camera.forwardVector();
		int w = g.guiWidth();
		int h = g.guiHeight();
		for (int i = 0; i < StrikeRadar.marks.size(); i++) {
			StrikeRadar.Mark m = StrikeRadar.marks.get(i);
			Vec3 point = StrikeRadar.position(m, mc.level, partialTick);
			Vec3 to = point.subtract(camera.position());
			boolean behind = to.x * forward.x() + to.y * forward.y() + to.z * forward.z() <= 0.5;
			int x;
			int y;
			if (behind) {
				// put it on the edge in the direction it lies
				Vec3 flat = new Vec3(to.x, 0, to.z);
				float yaw = mc.player.getYRot() * Mth.DEG_TO_RAD;
				double right = -flat.x * Mth.cos(yaw) - flat.z * Mth.sin(yaw);
				x = right > 0 ? w - 9 : 8;
				y = h / 2;
			} else {
				Vec3 ndc = mc.gameRenderer.projectPointToScreen(point);
				x = (int) Math.round((ndc.x + 1.0) * 0.5 * w);
				y = (int) Math.round((1.0 - ndc.y) * 0.5 * h);
			}
			boolean offscreen = behind || x < 0 || x >= w || y < 0 || y >= h;
			x = Mth.clamp(x, 8, w - 9);
			y = Mth.clamp(y, 8, h - 9);
			int color = i == StrikeRadar.next ? 0xFFFFE040 : 0xFF40E0FF;
			if (offscreen) {
				color = (color & 0x00FFFFFF) | 0xA0000000;
			}
			StrikeRadarScreen.diamond(g, x, y, 6, color);
			StrikeRadarScreen.diamond(g, x, y, 5, color);
			int dist = (int) Math.round(to.length());
			g.text(mc.font, (i + 1) + "  " + dist + " m", x + 9, y - 4, color, true);
		}
	}

	/** Heading-up radar scope: nose at the top. */
	private static void scope(GuiGraphicsExtractor g, Minecraft mc, FighterJetEntity jet, int cx, int cy) {
		int r = SCOPE_R;
		for (int y = -r; y <= r; y++) {
			int half = (int) Math.sqrt(r * r - y * y);
			g.fill(cx - half, cy + y, cx + half + 1, cy + y + 1, 0xB0041A08);
		}
		ring(g, cx, cy, r, 0xFF1F8A2A);
		ring(g, cx, cy, r / 2, 0x801F8A2A);
		g.fill(cx, cy - r, cx + 1, cy + r, 0x4040FF60);
		g.fill(cx - r, cy, cx + r, cy + 1, 0x4040FF60);
		double range = StrikeRadar.range(jet);
		float yaw = jet.getYRot() * Mth.DEG_TO_RAD;
		double fx = -Mth.sin(yaw);
		double fz = Mth.cos(yaw);
		ModNetworking.StrikeRadarPayload data = StrikeRadar.data;
		if (data != null) {
			for (ModNetworking.RadarEmitter e : data.emitters()) {
				int[] p = toScope(e.pos().getX() + 0.5 - jet.getX(), e.pos().getZ() + 0.5 - jet.getZ(), fx, fz, range, r, cx, cy);
				int color = StrikeRadar.emitterColor(e);
				int rr = (int) Math.round(e.radius() / range * r);
				for (int i = 0; i < 48; i += 2) {
					double t = i * Math.PI * 2 / 48;
					int x = p[0] + (int) Math.round(Math.cos(t) * rr);
					int y = p[1] + (int) Math.round(Math.sin(t) * rr);
					if (Mth.square(x - cx) + Mth.square(y - cy) <= r * r) {
						g.fill(x, y, x + 1, y + 1, (color & 0x00FFFFFF) | 0x90000000);
					}
				}
				if (Mth.square(p[0] - cx) + Mth.square(p[1] - cy) <= r * r) {
					g.fill(p[0] - 2, p[1] - 2, p[0] + 3, p[1] + 3, color);
				}
			}
			for (ModNetworking.TrackContact t : data.contacts()) {
				ModNetworking.RadarContact c = t.contact();
				if (t.id() == jet.getId()) {
					continue;
				}
				Vec3 a = StrikeRadar.absolute(data, c);
				int[] p = toScope(a.x - jet.getX(), a.z - jet.getZ(), fx, fz, range, r, cx, cy);
				if (Mth.square(p[0] - cx) + Mth.square(p[1] - cy) > r * r) {
					continue;
				}
				int s = c.type() == RadarStationBlockEntity.TYPE_HOSTILE ? 0 : 1;
				g.fill(p[0] - s, p[1] - s, p[0] + s + 1, p[1] + s + 1, ContactStyle.color(c.type()));
			}
		}
		for (int i = 0; i < StrikeRadar.marks.size(); i++) {
			StrikeRadar.Mark m = StrikeRadar.marks.get(i);
			int[] p = toScope(m.pos.x - jet.getX(), m.pos.z - jet.getZ(), fx, fz, range, r, cx, cy);
			double d = Math.sqrt(Mth.square(p[0] - cx) + Mth.square(p[1] - cy));
			if (d > r) {
				p[0] = cx + (int) Math.round((p[0] - cx) * r / d);
				p[1] = cy + (int) Math.round((p[1] - cy) * r / d);
			}
			int color = i == StrikeRadar.next ? 0xFFFFE040 : 0xFF40E0FF;
			StrikeRadarScreen.diamond(g, p[0], p[1], 3, color);
			g.text(mc.font, String.valueOf(i + 1), p[0] + 4, p[1] - 4, color, true);
		}
		// own jet
		g.fill(cx - 1, cy - 3, cx + 2, cy + 3, 0xFFFFFFFF);
		g.fill(cx - 3, cy, cx + 4, cy + 1, 0xFFFFFFFF);
		g.text(mc.font, String.valueOf((int) range), cx + r - 18, cy + r - 8, 0xFF60FF60, true);
	}

	/** World offset to scope pixels, nose up. */
	private static int[] toScope(double dx, double dz, double fx, double fz, double range, int r, int cx, int cy) {
		double ahead = dx * fx + dz * fz;
		// the jet's right hand side: forward turned clockwise seen from above
		double right = -dx * fz + dz * fx;
		return new int[] {cx + (int) Math.round(right / range * r), cy - (int) Math.round(ahead / range * r)};
	}

	private static void ring(GuiGraphicsExtractor g, int cx, int cy, int r, int color) {
		int steps = Math.max(24, r * 3);
		for (int i = 0; i < steps; i++) {
			double t = i * Math.PI * 2 / steps;
			int x = cx + (int) Math.round(Math.cos(t) * r);
			int y = cy + (int) Math.round(Math.sin(t) * r);
			g.fill(x, y, x + 1, y + 1, color);
		}
	}
}
