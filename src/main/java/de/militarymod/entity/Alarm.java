package de.militarymod.entity;

import de.militarymod.repair.Repairs;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Gunshots and explosions of the last two seconds, so that civilians can run away from them. */
public final class Alarm {
	private static final int LASTS = 40;
	private static final int MAX = 64;

	private record Noise(ResourceKey<Level> dimension, Vec3 at, double radius, long until) {}

	private static final List<Noise> NOISES = new ArrayList<>();

	private Alarm() {}

	public static void noise(ServerLevel level, Vec3 at, double radius) {
		Repairs.fighting(level, at.x, at.z);
		long now = level.getGameTime();
		NOISES.removeIf(n -> n.until < now);
		if (NOISES.size() >= MAX) {
			NOISES.removeFirst();
		}
		NOISES.add(new Noise(level.dimension(), at, radius, now + LASTS));
	}

	/** Where the latest noise within earshot of {@code ear} came from, or null if all is quiet. */
	public static @Nullable Vec3 heard(ServerLevel level, Vec3 ear) {
		long now = level.getGameTime();
		for (int i = NOISES.size() - 1; i >= 0; i--) {
			Noise n = NOISES.get(i);
			if (n.until >= now && n.dimension == level.dimension() && n.at.distanceToSqr(ear) <= n.radius * n.radius) {
				return n.at;
			}
		}
		return null;
	}

	public static void clear() {
		NOISES.clear();
	}
}
