package de.militarymod.entity;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Smoke clouds from smoke grenades. Besides hiding things from the player's eyes they block the line of sight of
 * soldiers and sentry turrets: nobody shoots what he cannot see.
 */
public final class SmokeScreens {
	public static final double RADIUS = 5.5;
	public static final int LIFETIME = 600;
	private static final int MAX_CLOUDS = 48;

	private record Cloud(ResourceKey<Level> dimension, Vec3 centre, long end) {}

	private static final List<Cloud> CLOUDS = new ArrayList<>();

	private SmokeScreens() {}

	public static void create(ServerLevel level, Vec3 centre) {
		if (CLOUDS.size() >= MAX_CLOUDS) {
			CLOUDS.removeFirst();
		}
		CLOUDS.add(new Cloud(level.dimension(), centre, level.getGameTime() + LIFETIME));
		level.playSound(null, centre.x, centre.y, centre.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 2.0F, 0.6F);
	}

	public static void clear() {
		CLOUDS.clear();
	}

	/** Puffs of smoke, every tick: the cloud swells for the first second and then hangs around. */
	public static void tick(MinecraftServer server) {
		Iterator<Cloud> it = CLOUDS.iterator();
		while (it.hasNext()) {
			Cloud c = it.next();
			ServerLevel level = server.getLevel(c.dimension());
			if (level == null || level.getGameTime() >= c.end()) {
				it.remove();
				continue;
			}
			long age = LIFETIME - (c.end() - level.getGameTime());
			if (age % 2 != 0 && age > 40) {
				continue;
			}
			double r = RADIUS * (age < 20 ? 0.4 + 0.6 * age / 20.0 : 1.0);
			level.sendParticles(ParticleTypes.CLOUD, c.centre().x, c.centre().y + 1.2, c.centre().z, 18, r * 0.45, 1.5, r * 0.45, 0.002);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, c.centre().x, c.centre().y + 1.0, c.centre().z, 8, r * 0.4, 1.2, r * 0.4, 0.002);
			level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, c.centre().x, c.centre().y + 0.5, c.centre().z, 2, r * 0.4, 0.4, r * 0.4, 0.004);
		}
	}

	/** Does the line from {@code from} to {@code to} run through a cloud? Two points close together always see each other. */
	public static boolean obscures(ServerLevel level, Vec3 from, Vec3 to) {
		if (CLOUDS.isEmpty() || from.distanceToSqr(to) < 9.0) {
			return false;
		}
		Vec3 d = to.subtract(from);
		double len2 = d.lengthSqr();
		long now = level.getGameTime();
		for (Cloud c : CLOUDS) {
			if (!c.dimension().equals(level.dimension()) || now >= c.end()) {
				continue;
			}
			double t = Math.max(0.0, Math.min(1.0, c.centre().add(0, 1.0, 0).subtract(from).dot(d) / len2));
			if (from.add(d.scale(t)).distanceToSqr(c.centre().add(0, 1.0, 0)) < RADIUS * RADIUS * 0.7) {
				return true;
			}
		}
		return false;
	}
}
