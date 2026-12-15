package de.militarymod.client;

import de.militarymod.entity.RaptorEntity;
import de.militarymod.entity.SamMissile;
import de.militarymod.item.AmmoHelper;
import de.militarymod.item.ModItems;
import de.militarymod.network.ModNetworking;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * Heads-up display of the air superiority fighter: flight data, the missiles in the bays with the selected seeker
 * marked, the cone in which the seeker looks, a marker on every hostile aircraft the radar picks up and a bracket with
 * a progress bar around the one the seeker is locking. The lock tone (slow beeps while it builds up, a fast shrill tone
 * once it is solid) is played from {@link #tick}.
 */
final class RaptorHud {
	/** Hostile aircraft the radar sent (entity ids) and when. */
	private static final Set<Integer> contacts = new HashSet<>();
	private static long contactsTime = Long.MIN_VALUE;

	private RaptorHud() {}

	static void onRadar(ModNetworking.RaptorRadarPayload payload) {
		contacts.clear();
		contacts.addAll(payload.contacts());
		Minecraft mc = Minecraft.getInstance();
		contactsTime = mc.level != null ? mc.level.getGameTime() : Long.MIN_VALUE;
	}

	/** The lock tone: called every client tick. */
	static void tick(Minecraft mc) {
		if (mc.player == null || mc.level == null || !(mc.player.getVehicle() instanceof RaptorEntity jet) || mc.gui.screen() != null) {
			return;
		}
		if (jet.lockId() < 0) {
			return;
		}
		long now = mc.level.getGameTime();
		int pct = jet.lockPercent();
		boolean heat = jet.weapon() == RaptorEntity.WEAPON_HEAT;
		if (pct >= 100) {
			if (now % 3 == 0) {
				mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING.value(), 1.9F, 1.0F));
			}
		} else {
			// the closer to a lock, the faster the beeps
			int interval = Math.max(3, 12 - pct / 10);
			if (now % interval == 0) {
				mc.getSoundManager().play(SimpleSoundInstance.forUI(heat ? SoundEvents.NOTE_BLOCK_BASS.value() : SoundEvents.NOTE_BLOCK_BIT.value(),
					heat ? 0.8F : 1.2F + pct / 200.0F, 0.8F));
			}
		}
	}

	static void draw(GuiGraphicsExtractor g, Minecraft mc, RaptorEntity jet, float partialTick) {
		if (mc.player == null || mc.level == null) {
			return;
		}
		int w = g.guiWidth();
		int h = g.guiHeight();
		boolean stall = jet.speed() < jet.stallSpeed() && !jet.onGround();
		int weapon = jet.weapon();
		boolean heat = weapon == RaptorEntity.WEAPON_HEAT;

		// flight line
		Component flight = Component.translatable("hud.militarymod.raptor.flight", (int) Math.round(jet.speed() * 72.0), (int) jet.getY(),
			Math.round(jet.throttle() * 100), (int) jet.getHealth(), (int) jet.getMaxHealth());
		// above the action bar message ("FOX THREE!"), which sits right over the vanilla bars
		box(g, mc, flight, (w - mc.font.width(flight)) / 2, h - 96, stall ? 0xFFFF5050 : 0xFF60E0FF);

		// cannon and missiles
		int rounds = mc.player.getAbilities().instabuild ? -1 : AmmoHelper.count(mc.player, ModItems.BULLET_50BMG);
		int y = h / 2 - 24;
		box(g, mc, Component.translatable("hud.militarymod.raptor.gun", rounds < 0 ? "∞" : String.valueOf(rounds)), 6, y, 0xFFD0D0D0);
		box(g, mc, Component.translatable("hud.militarymod.raptor.radar", !heat ? "▶" : " ", jet.rockets(), RaptorEntity.RADAR_MISSILES,
			(int) SamMissile.Kind.AMRAAM.range() / 10 * 10), 6, y + 16, !heat ? 0xFFFFE040 : 0xFFA0A0A0);
		box(g, mc, Component.translatable("hud.militarymod.raptor.heat", heat ? "▶" : " ", jet.bombs(), RaptorEntity.HEAT_MISSILES,
			(int) SamMissile.Kind.SIDEWINDER.range() / 10 * 10), 6, y + 32, heat ? 0xFFFFE040 : 0xFFA0A0A0);
		Component keys = Component.translatable("hud.militarymod.raptor.keys", MilitaryModClient.jetWeaponKey.getTranslatedKeyMessage(),
			MilitaryModClient.flareKey.getTranslatedKeyMessage());
		box(g, mc, keys, 6, 6, 0xFF90A0B0);

		// the cone the seeker looks into
		double cone = RaptorEntity.seekerCone(weapon);
		double vfov = Math.toRadians(mc.options.fov().get());
		int radius = (int) Math.round(Math.tan(Math.toRadians(cone)) / Math.tan(vfov / 2.0) * h / 2.0);
		radius = Mth.clamp(radius, 24, h / 2 - 8);
		ring(g, w / 2, h / 2, radius, heat ? 0x80FFA040 : 0x8040E0FF);

		// the radar picture: a small diamond on every hostile aircraft, brackets and a bar on the one being locked
		boolean fresh = mc.level.getGameTime() - contactsTime < 40;
		int lockId = jet.lockId();
		if (fresh) {
			for (int id : contacts) {
				Entity e = mc.level.getEntity(id);
				if (e == null || id == lockId) {
					continue;
				}
				marker(g, mc, e.getBoundingBox().getCenter(), 0xFFFFD040, (int) Math.round(jet.distanceTo(e)) + " m", 4);
			}
		}
		Entity locked = lockId >= 0 ? mc.level.getEntity(lockId) : null;
		Component status;
		int color;
		if (locked != null) {
			int pct = jet.lockPercent();
			int dist = (int) Math.round(jet.distanceTo(locked));
			boolean solid = pct >= 100;
			color = solid ? 0xFFFF3030 : 0xFFFFC040;
			Vec3 center = locked.getBoundingBox().getCenter();
			marker(g, mc, center, color, null, 7);
			int[] at = project(g, mc, center);
			if (at != null) {
				bracket(g, at[0], at[1], solid ? 14 : 18 - pct / 25, color);
				// progress bar under the target
				int bw = 36;
				g.fill(at[0] - bw / 2 - 1, at[1] + 22, at[0] + bw / 2 + 1, at[1] + 27, 0xA0000000);
				g.fill(at[0] - bw / 2, at[1] + 23, at[0] - bw / 2 + bw * Math.min(100, pct) / 100, at[1] + 26, color);
			}
			status = solid
				? Component.translatable("hud.militarymod.raptor.lock", locked.getDisplayName(), dist)
				: Component.translatable("hud.militarymod.raptor.tracking", locked.getDisplayName(), dist, pct);
		} else if (lockId >= 0) {
			status = Component.translatable("hud.militarymod.raptor.tracking_far");
			color = 0xFFFFC040;
		} else {
			status = Component.translatable("hud.militarymod.raptor.search", (int) RaptorEntity.seekerRange(weapon));
			color = 0xFF60E0FF;
		}
		// above the flight line, so the survival bars at the bottom never cover it
		box(g, mc, status, (w - mc.font.width(status)) / 2, Math.min(h / 2 + radius + 8, h - 114), color);

		if (stall && mc.player.tickCount / 5 % 2 == 0) {
			g.centeredText(mc.font, Component.translatable("hud.militarymod.jet_stall"), w / 2, h / 2 + 20, 0xFFFF4040);
		}
	}

	private static void box(GuiGraphicsExtractor g, Minecraft mc, Component text, int x, int y, int color) {
		int tw = mc.font.width(text);
		g.fill(x - 4, y - 3, x + tw + 4, y + 11, 0x90000000);
		g.text(mc.font, text, x, y, color, true);
	}

	/** A dotted circle. */
	private static void ring(GuiGraphicsExtractor g, int cx, int cy, int r, int color) {
		int steps = Math.max(24, r);
		for (int i = 0; i < steps; i++) {
			if (i % 2 == 1) {
				continue;
			}
			double a = i * Math.PI * 2.0 / steps;
			int x = cx + (int) Math.round(Math.cos(a) * r);
			int y = cy + (int) Math.round(Math.sin(a) * r);
			g.fill(x, y, x + 1, y + 1, color);
		}
	}

	private static void bracket(GuiGraphicsExtractor g, int cx, int cy, int r, int color) {
		int len = 5;
		for (int sx = -1; sx <= 1; sx += 2) {
			for (int sy = -1; sy <= 1; sy += 2) {
				int x = cx + sx * r;
				int y = cy + sy * r;
				g.fill(Math.min(x, x - sx * len), y, Math.max(x, x - sx * len) + 1, y + 1, color);
				g.fill(x, Math.min(y, y - sy * len), x + 1, Math.max(y, y - sy * len) + 1, color);
			}
		}
	}

	/** Screen position of a point in front of the camera, or null when it is behind. */
	private static int @Nullable [] project(GuiGraphicsExtractor g, Minecraft mc, Vec3 point) {
		Camera camera = mc.gameRenderer.mainCamera();
		Vector3fc forward = camera.forwardVector();
		Vec3 to = point.subtract(camera.position());
		if (to.x * forward.x() + to.y * forward.y() + to.z * forward.z() <= 0.5) {
			return null;
		}
		Vec3 ndc = mc.gameRenderer.projectPointToScreen(point);
		return new int[] {(int) Math.round((ndc.x + 1.0) * 0.5 * g.guiWidth()), (int) Math.round((1.0 - ndc.y) * 0.5 * g.guiHeight())};
	}

	/** A diamond over a point in the 3D view, pinned to the screen edge (and dimmed) when the point is out of sight. */
	private static void marker(GuiGraphicsExtractor g, Minecraft mc, Vec3 point, int color, @Nullable String label, int size) {
		Camera camera = mc.gameRenderer.mainCamera();
		Vector3fc forward = camera.forwardVector();
		int w = g.guiWidth();
		int h = g.guiHeight();
		Vec3 to = point.subtract(camera.position());
		boolean behind = to.x * forward.x() + to.y * forward.y() + to.z * forward.z() <= 0.5;
		int x;
		int y;
		if (behind) {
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
		if (offscreen) {
			color = (color & 0x00FFFFFF) | 0xA0000000;
		}
		StrikeRadarScreen.diamond(g, x, y, size, color);
		if (label != null) {
			g.text(mc.font, label, x + size + 4, y - 4, color, true);
		}
	}
}
