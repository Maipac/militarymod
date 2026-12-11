package de.militarymod.client;

import de.militarymod.entity.WarthogEntity;
import de.militarymod.item.AmmoHelper;
import de.militarymod.item.ModItems;
import de.militarymod.item.TargetMemoryItem;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * Heads-up display of the ground attacker: flight data, the cannon's spin-up and ammunition, the three kinds of stores
 * with the selected one marked, the bomb sight, the Maverick lock and the target stored on the target memory.
 */
final class WarthogHud {
	private static final double LOCK_RANGE = 240.0;
	private static final double LOCK_MIN_RANGE = 24.0;
	private static final double LOCK_CONE = 5.0;

	private static int lockTick = -1;
	private static @Nullable Entity lock;

	private WarthogHud() {}

	static void draw(GuiGraphicsExtractor g, Minecraft mc, WarthogEntity jet, float partialTick) {
		if (mc.player == null || mc.level == null) {
			return;
		}
		int w = g.guiWidth();
		int h = g.guiHeight();
		boolean stall = jet.speed() < jet.stallSpeed() && !jet.onGround();

		// flight line
		Component flight = Component.translatable("hud.militarymod.warthog.flight", (int) Math.round(jet.speed() * 72.0), (int) jet.getY(),
			Math.round(jet.throttle() * 100), (int) jet.getHealth(), (int) jet.getMaxHealth());
		box(g, mc, flight, (w - mc.font.width(flight)) / 2, h - 72, stall ? 0xFFFF5050 : 0xFF60E0FF);

		// the stored target: a diamond in the 3D view and a line with the distance
		BlockPos stored = TargetMemoryItem.target(mc.player);
		if (stored != null) {
			Vec3 point = Vec3.atCenterOf(stored);
			int dist = (int) Math.sqrt(Mth.square(point.x - jet.getX()) + Mth.square(point.z - jet.getZ()));
			Component line = Component.translatable("hud.militarymod.warthog.target", stored.getX(), stored.getZ(), dist);
			box(g, mc, line, (w - mc.font.width(line)) / 2, h - 86, 0xFF60FF60);
			marker(g, mc, point, 0xFF60FF60, dist + " m");
		}

		// cannon and stores
		int rounds = mc.player.getAbilities().instabuild ? -1 : AmmoHelper.count(mc.player, ModItems.BULLET_50BMG);
		String ammo = rounds < 0 ? "∞" : String.valueOf(rounds);
		int spin = jet.spin();
		Component gun;
		int gunColor;
		if (spin >= WarthogEntity.SPIN_UP) {
			gun = Component.translatable("hud.militarymod.warthog.gun.ready", ammo);
			gunColor = 0xFFFF5050;
		} else if (spin > 0) {
			gun = Component.translatable("hud.militarymod.warthog.gun.spin", spin * 100 / WarthogEntity.SPIN_UP, ammo);
			gunColor = 0xFFFFC040;
		} else {
			gun = Component.translatable("hud.militarymod.warthog.gun.idle", ammo);
			gunColor = 0xFFD0D0D0;
		}
		int weapon = jet.weapon();
		int y = h / 2 - 24;
		box(g, mc, gun, 6, y, gunColor);
		box(g, mc, Component.translatable("hud.militarymod.warthog.rockets", weapon == 0 ? "▶" : " ", jet.rockets(), WarthogEntity.ROCKET_CAPACITY), 6, y + 16,
			weapon == 0 ? 0xFFFFE040 : 0xFFA0A0A0);
		box(g, mc, Component.translatable("hud.militarymod.warthog.bombs", weapon == 1 ? "▶" : " ", jet.bombs(), WarthogEntity.BOMB_CAPACITY), 6, y + 32,
			weapon == 1 ? 0xFFFFE040 : 0xFFA0A0A0);
		box(g, mc, Component.translatable("hud.militarymod.warthog.mavericks", weapon == 2 ? "▶" : " ", jet.missiles(), WarthogEntity.MAVERICK_CAPACITY), 6, y + 48,
			weapon == 2 ? 0xFFFFE040 : 0xFFA0A0A0);

		Component keys = Component.translatable("hud.militarymod.warthog.keys", MilitaryModClient.jetWeaponKey.getTranslatedKeyMessage(),
			MilitaryModClient.flareKey.getTranslatedKeyMessage());
		box(g, mc, keys, 6, 6, 0xFF90A0B0);

		if (weapon == WarthogEntity.WEAPON_MAVERICK) {
			maverickLock(g, mc, jet, partialTick, stored != null);
		} else if (weapon == WarthogEntity.WEAPON_BOMBS && jet.bombs() > 0 && !jet.onGround()) {
			BombSight.draw(g, mc, jet, partialTick);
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

	/** The creature or vehicle a Maverick would lock onto right now (same cone and range as the server uses), or null. */
	private static @Nullable Entity findLock(Minecraft mc, WarthogEntity jet) {
		if (mc.player.tickCount == lockTick) {
			return lock;
		}
		lockTick = mc.player.tickCount;
		lock = null;
		Vec3 from = jet.position().add(0.0, 1.0, 0.0);
		Vec3 dir = jet.getLookAngle();
		AABB box = new AABB(from, from.add(dir.scale(LOCK_RANGE))).inflate(LOCK_RANGE * Math.tan(Math.toRadians(LOCK_CONE)) + 4.0);
		double bestCos = Math.cos(Math.toRadians(LOCK_CONE));
		List<Entity> candidates = mc.level.getEntities(jet, box, e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator()
			&& e.getRootVehicle() != jet && e != mc.player);
		for (Entity e : candidates) {
			Vec3 to = e.getBoundingBox().getCenter().subtract(from);
			double dist = to.length();
			if (dist > LOCK_RANGE || dist < LOCK_MIN_RANGE) {
				continue;
			}
			double cos = to.normalize().dot(dir);
			if (cos > bestCos && mc.player.hasLineOfSight(e)) {
				bestCos = cos;
				lock = e;
			}
		}
		return lock;
	}

	private static void maverickLock(GuiGraphicsExtractor g, Minecraft mc, WarthogEntity jet, float partialTick, boolean hasStored) {
		int w = g.guiWidth();
		int h = g.guiHeight();
		Entity target = findLock(mc, jet);
		Component text;
		int color;
		if (target != null) {
			int dist = (int) Math.round(jet.distanceTo(target));
			text = Component.translatable("hud.militarymod.warthog.lock", target.getDisplayName(), dist);
			color = 0xFFFF4040;
			Vec3 center = target.getBoundingBox().getCenter();
			marker(g, mc, center, color, null);
			// brackets around the locked contact
			Vec3 ndc = mc.gameRenderer.projectPointToScreen(center);
			Vec3 to = center.subtract(mc.gameRenderer.mainCamera().position());
			Vector3fc forward = mc.gameRenderer.mainCamera().forwardVector();
			if (to.x * forward.x() + to.y * forward.y() + to.z * forward.z() > 0.5) {
				int x = (int) Math.round((ndc.x + 1.0) * 0.5 * w);
				int y = (int) Math.round((1.0 - ndc.y) * 0.5 * h);
				bracket(g, x, y, 11, color);
			}
		} else if (hasStored) {
			text = Component.translatable("hud.militarymod.warthog.no_lock_memory");
			color = 0xFF60FF60;
		} else {
			text = Component.translatable("hud.militarymod.warthog.no_lock");
			color = 0xFFFFC040;
		}
		box(g, mc, text, (w - mc.font.width(text)) / 2, h / 2 + 36, color);
	}

	private static void bracket(GuiGraphicsExtractor g, int cx, int cy, int r, int color) {
		int len = 4;
		for (int sx = -1; sx <= 1; sx += 2) {
			for (int sy = -1; sy <= 1; sy += 2) {
				int x = cx + sx * r;
				int y = cy + sy * r;
				g.fill(Math.min(x, x - sx * len), y, Math.max(x, x - sx * len) + 1, y + 1, color);
				g.fill(x, Math.min(y, y - sy * len), x + 1, Math.max(y, y - sy * len) + 1, color);
			}
		}
	}

	/** A diamond over a point in the 3D view, pinned to the screen edge (and dimmed) when the point is out of sight. */
	private static void marker(GuiGraphicsExtractor g, Minecraft mc, Vec3 point, int color, @Nullable String label) {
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
		StrikeRadarScreen.diamond(g, x, y, 6, color);
		StrikeRadarScreen.diamond(g, x, y, 5, color);
		if (label != null) {
			g.text(mc.font, label, x + 9, y - 4, color, true);
		}
	}
}
