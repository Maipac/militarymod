package de.militarymod.client;

import de.militarymod.entity.AttackHelicopterEntity;
import de.militarymod.entity.FighterJetEntity;
import de.militarymod.entity.Flares;
import de.militarymod.entity.GunshipEntity;
import de.militarymod.entity.SamMissile;
import de.militarymod.network.ModNetworking;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Radar warning receiver for everyone in an aircraft (or flying with elytra): a tone and a bearing when a SAM site
 * locks on, a fast tone and "MISSILE" when a SAM is homing on them, and the state of the flares.
 */
final class ThreatWarning {
	private static final double MISSILE_RANGE = 320.0;
	private static long lockUntil = Long.MIN_VALUE;
	private static @Nullable BlockPos lockSite;
	/** The lock is a fighter's radar and not a SAM site. */
	private static boolean lockAir;
	// far in the past, but not so far that "now - lastFlares" overflows
	private static long lastFlares = Long.MIN_VALUE / 2;
	private static @Nullable SamMissile incoming;

	private ThreatWarning() {}

	static void onLock(ModNetworking.SamLockPayload payload) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) {
			return;
		}
		if (lockUntil < mc.level.getGameTime()) {
			mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BIT.value(), 0.7F, 1.0F));
		}
		lockUntil = mc.level.getGameTime() + 30;
		lockSite = payload.site();
		lockAir = payload.air();
	}

	/** Called when the local player releases flares, for the cooldown display. */
	static void onFlares(Minecraft mc) {
		if (mc.level != null && mc.level.getGameTime() - lastFlares >= Flares.COOLDOWN) {
			lastFlares = mc.level.getGameTime();
		}
	}

	/** The aircraft the player sits in, the player when flying with elytra, else null. */
	static @Nullable Entity protectedEntity(LocalPlayer p) {
		Entity root = p.getRootVehicle();
		if (root instanceof FighterJetEntity || root instanceof GunshipEntity || root instanceof AttackHelicopterEntity) {
			return root;
		}
		return p.isFallFlying() ? p : null;
	}

	static boolean canFlare(LocalPlayer p) {
		Entity root = p.getRootVehicle();
		if (root instanceof FighterJetEntity) {
			// the spy plane relies on its small radar signature, the stealth bomber on having none
			return !(root instanceof de.militarymod.entity.SpyPlaneEntity) && !(root instanceof de.militarymod.entity.StealthBomberEntity);
		}
		if (root instanceof GunshipEntity ship) {
			int seat = ship.seatOf(p);
			return seat == GunshipEntity.SEAT_PILOT || seat == GunshipEntity.SEAT_COMMAND;
		}
		return root instanceof AttackHelicopterEntity; // both seats can pop flares
	}

	static void tick(Minecraft mc) {
		incoming = null;
		if (mc.player == null || mc.level == null) {
			return;
		}
		Entity self = protectedEntity(mc.player);
		if (self == null) {
			lockUntil = Long.MIN_VALUE;
			return;
		}
		List<SamMissile> missiles = mc.level.getEntitiesOfClass(SamMissile.class, self.getBoundingBox().inflate(MISSILE_RANGE),
			m -> m.trackedTarget() == self.getId());
		double best = Double.MAX_VALUE;
		for (SamMissile m : missiles) {
			double d = m.distanceToSqr(self);
			if (d < best) {
				best = d;
				incoming = m;
			}
		}
		long now = mc.level.getGameTime();
		if (incoming != null) {
			if (now % 3 == 0) {
				mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING.value(), 2.0F, 0.6F));
			}
		} else if (now < lockUntil && now % 10 == 0) {
			mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BIT.value(), 0.6F, 0.7F));
		}
	}

	static void draw(GuiGraphicsExtractor g, Minecraft mc) {
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null || protectedEntity(p) == null) {
			return;
		}
		int w = g.guiWidth();
		int h = g.guiHeight();
		long now = mc.level.getGameTime();
		boolean blink = now / 4 % 2 == 0;
		int y = h / 2 - 46;
		if (incoming != null) {
			int dist = (int) Math.round(incoming.distanceTo(protectedEntity(p)));
			Component text = Component.translatable("hud.militarymod.threat.missile", dist);
			g.centeredText(mc.font, text, w / 2, y, blink ? 0xFFFF2020 : 0xFFFFFFFF);
			if (canFlare(p)) {
				g.centeredText(mc.font, Component.translatable("hud.militarymod.threat.flares_hint", MilitaryModClient.flareKey.getTranslatedKeyMessage()),
					w / 2, y + 11, 0xFFFFC040);
			}
			chevron(g, p, incoming.position(), w / 2, h / 2, 0xFFFF2020);
		} else if (now < lockUntil && lockSite != null) {
			Vec3 site = Vec3.atCenterOf(lockSite);
			int dist = (int) Math.round(Math.sqrt(Mth.square(site.x - p.getX()) + Mth.square(site.z - p.getZ())));
			g.centeredText(mc.font, Component.translatable(lockAir ? "hud.militarymod.threat.air_lock" : "hud.militarymod.threat.lock", dist, ContactStyle.compass(site.x - p.getX(), site.z - p.getZ())),
				w / 2, y, 0xFFFF9020);
			chevron(g, p, site, w / 2, h / 2, 0xFFFF9020);
		}
		if (canFlare(p)) {
			long left = Flares.COOLDOWN - (now - lastFlares);
			Component flares = left > 0
				? Component.translatable("hud.militarymod.threat.flares_reloading", (left + 19) / 20)
				: Component.translatable("hud.militarymod.threat.flares_ready", MilitaryModClient.flareKey.getTranslatedKeyMessage());
			int tw = mc.font.width(flares);
			int x = w - tw - 8;
			int fy = h - 2 * 52 - 30;
			g.fill(x - 3, fy - 2, x + tw + 3, fy + 9, 0x90000000);
			g.text(mc.font, flares, x, fy, left > 0 ? 0xFFB0B0B0 : 0xFFFFC040, true);
		}
	}

	/** A small triangle on a circle around the crosshair pointing to where the threat is (seen from above). */
	private static void chevron(GuiGraphicsExtractor g, LocalPlayer p, Vec3 from, int cx, int cy, int color) {
		double bearing = Math.atan2(from.z - p.getZ(), from.x - p.getX());
		double view = (p.getYRot() + 90.0F) * Mth.DEG_TO_RAD;
		double rel = bearing - view; // 0 = straight ahead
		int r = 34;
		int x = cx + (int) Math.round(Math.sin(rel) * r);
		int y = cy - (int) Math.round(Math.cos(rel) * r);
		for (int i = 0; i < 4; i++) {
			g.fill(x - 3 + i, y - i, x + 4 - i, y - i + 1, color);
			g.fill(x - 3 + i, y + i, x + 4 - i, y + i + 1, color);
		}
	}
}
