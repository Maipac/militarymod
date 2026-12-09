package de.militarymod.entity;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Shells of mortars and howitzers in flight. A shell does not need loaded terrain along its way: it climbs along a
 * parabola (a trail of smoke while it is up there) to a point high above the target, and from there it falls
 * as a real projectile. The scheduler is the authority on the impact, so a target far from every player (spotted
 * by a satellite or a spy plane) is hit all the same.
 */
public final class ArtilleryFire {
	/** The last stretch: the shell falls this many ticks from {@link #DROP_HEIGHT} blocks up. */
	private static final int DESCENT = 36;
	private static final double DROP_HEIGHT = 60.0;

	private static final class Flight {
		final ResourceKey<Level> dimension;
		final Vec3 from;
		final Vec3 apex;
		final Vec3 to;
		final long start;
		final int ticks;
		final double arc;
		final ArtilleryPieceEntity.Shell shell;
		final @Nullable UUID owner;
		@Nullable ExplosiveProjectile falling;
		boolean released;

		Flight(ResourceKey<Level> dimension, Vec3 from, Vec3 apex, Vec3 to, long start, int ticks, double arc, ArtilleryPieceEntity.Shell shell, @Nullable UUID owner) {
			this.dimension = dimension;
			this.from = from;
			this.apex = apex;
			this.to = to;
			this.start = start;
			this.ticks = ticks;
			this.arc = arc;
			this.shell = shell;
			this.owner = owner;
		}
	}

	private static final List<Flight> FLIGHTS = new ArrayList<>();

	private ArtilleryFire() {}

	/** Time from the shot to the impact. */
	public static int flightTicks(double range, ArtilleryPieceEntity.Type type) {
		return type == ArtilleryPieceEntity.Type.MORTAR ? (int) (50 + range * 0.5) : (int) (66 + range * 0.32);
	}

	/** Height of the arc above the straight line to the point over the target. */
	private static double arcHeight(double range, ArtilleryPieceEntity.Type type) {
		return Mth.clamp(range * (type == ArtilleryPieceEntity.Type.MORTAR ? 0.45 : 0.3), 12.0, 100.0);
	}

	/** Barrel elevation the gun needs for a shot at {@code impact}. */
	public static float elevationFor(Vec3 muzzle, Vec3 impact, ArtilleryPieceEntity.Type type) {
		double range = Math.max(1.0, Math.sqrt(impact.subtract(muzzle).multiply(1, 0, 1).lengthSqr()));
		double rise = impact.y + DROP_HEIGHT - muzzle.y + 4.0 * arcHeight(range, type);
		return (float) Mth.clamp(Math.atan2(rise, range) * Mth.RAD_TO_DEG, 20.0, 88.0);
	}

	public static void launch(ServerLevel level, Vec3 muzzle, Vec3 impact, ArtilleryPieceEntity.Shell shell, @Nullable UUID owner, ArtilleryPieceEntity.Type type) {
		double range = Math.sqrt(impact.subtract(muzzle).multiply(1, 0, 1).lengthSqr());
		// the gun is not perfect: the longer the shot, the wider the scatter
		double spread = type == ArtilleryPieceEntity.Type.MORTAR ? 1.5 + range * 0.03 : 1.0 + range * 0.012;
		double angle = level.getRandom().nextDouble() * Math.PI * 2.0;
		double r = Math.sqrt(level.getRandom().nextDouble()) * spread;
		Vec3 to = new Vec3(impact.x + Math.cos(angle) * r, impact.y, impact.z + Math.sin(angle) * r);
		double apexY = Math.min(to.y + DROP_HEIGHT, level.getMaxY() - 3);
		Vec3 apex = new Vec3(to.x, apexY, to.z);
		double arc = Math.max(4.0, Math.min(arcHeight(range, type), level.getMaxY() - 3 - Math.max(muzzle.y, apexY)));
		FLIGHTS.add(new Flight(level.dimension(), muzzle, apex, to, level.getGameTime(), flightTicks(range, type), arc, shell, owner));
	}

	public static void clear() {
		FLIGHTS.clear();
	}

	public static void tick(MinecraftServer server) {
		Iterator<Flight> it = FLIGHTS.iterator();
		while (it.hasNext()) {
			Flight f = it.next();
			ServerLevel level = server.getLevel(f.dimension);
			if (level == null) {
				it.remove();
				continue;
			}
			long age = level.getGameTime() - f.start;
			int climb = f.ticks - DESCENT;
			if (age < climb) {
				// climbing: a parabola from the muzzle to the point above the target
				double u = (double) age / climb;
				Vec3 p = f.from.lerp(f.apex, u).add(0, 4.0 * f.arc * u * (1.0 - u), 0);
				level.sendParticles(ParticleTypes.LARGE_SMOKE, true, false, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0.0);
				level.sendParticles(ParticleTypes.FIREWORK, true, false, p.x, p.y, p.z, 1, 0.0, 0.0, 0.0, 0.0);
			} else if (!f.released) {
				release(level, f);
			}
			if (age >= f.ticks) {
				if (f.falling == null || f.falling.getRemovalReason() != Entity.RemovalReason.DISCARDED) {
					// the falling shell did not make it (nobody near enough to tick it): the scheduler does the job
					if (f.falling != null && !f.falling.isRemoved()) {
						f.falling.discard();
					}
					Player owner = f.owner == null ? null : level.getPlayerByUUID(f.owner);
					detonate(level, f.shell, f.to, owner);
				}
				it.remove();
			}
		}
	}

	/** The shell tips over the target and falls: a whistle first, then the shell itself where somebody can see it. */
	private static void release(ServerLevel level, Flight f) {
		f.released = true;
		level.playSound(null, f.to.x, f.to.y + 25.0, f.to.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.HOSTILE, 8.0F, 0.5F);
		if (!level.isPositionEntityTicking(BlockPos.containing(f.apex))) {
			return;
		}
		Player owner = f.owner == null ? null : level.getPlayerByUUID(f.owner);
		ExplosiveProjectile shell = ExplosiveProjectile.create(f.shell.entity(), level, f.shell.kind(), owner, f.apex);
		double drop = f.apex.y - f.to.y;
		// h = v * t + g * t^2 / 2
		double speed = drop / DESCENT - 0.5 * f.shell.kind().gravity * DESCENT;
		shell.setDeltaMovement(0.0, -Math.max(0.5, speed), 0.0);
		level.addFreshEntity(shell);
		f.falling = shell;
	}

	public static void detonate(ServerLevel level, ArtilleryPieceEntity.Shell shell, Vec3 at, @Nullable Entity owner) {
		if (shell == ArtilleryPieceEntity.Shell.MORTAR_SMOKE) {
			smoke(level, at);
		} else {
			level.explode(owner, at.x, at.y, at.z, shell.kind().power, false, Level.ExplosionInteraction.MOB);
		}
	}

	/** A smoke shell makes a wide screen: three clouds side by side. */
	public static void smoke(ServerLevel level, Vec3 at) {
		SmokeScreens.create(level, at);
		for (int i = 0; i < 2; i++) {
			double a = level.getRandom().nextDouble() * Math.PI * 2.0;
			SmokeScreens.create(level, at.add(Math.cos(a) * 7.0, 0.0, Math.sin(a) * 7.0));
		}
	}
}
