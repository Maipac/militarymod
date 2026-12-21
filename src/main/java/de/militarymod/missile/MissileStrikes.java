package de.militarymod.missile;

import de.militarymod.block.LaunchPadBlock;
import de.militarymod.entity.LongRangeMissile;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Server-side scheduler for long-range missiles: delayed launches of a salvo, the simulated
 * flight between leaving the launch area and arriving over the target, the air-raid warning
 * and chain detonations of destroyed launch pads.
 */
public final class MissileStrikes {
	/** Ticks the descending missile needs from its spawn point to the ground. */
	private static final int DESCENT_TICKS = 70;
	private static final double DESCENT_SPEED = 3.0;
	private static final int WARNING_TICKS = 160;

	private record Launch(ResourceKey<Level> dimension, BlockPos pad, Vec3 target, int[] delay, int team, int satellite) {}

	private static final class Flight {
		final ResourceKey<Level> dimension;
		final MissileType type;
		final Vec3 from;
		final Vec3 target;
		int ticksLeft;
		boolean warned;

		Flight(ResourceKey<Level> dimension, MissileType type, Vec3 from, Vec3 target, int ticksLeft) {
			this.dimension = dimension;
			this.type = type;
			this.from = from;
			this.target = target;
			this.ticksLeft = ticksLeft;
		}
	}

	private record Blast(ResourceKey<Level> dimension, Vec3 pos, float power, int[] delay) {}

	private static final List<Launch> LAUNCHES = new ArrayList<>();
	private static final List<Flight> FLIGHTS = new ArrayList<>();
	private static final List<Blast> BLASTS = new ArrayList<>();

	private MissileStrikes() {}

	/** Approximate duration of the climb from the pad until the missile leaves the area. */
	private static final int ASCENT_TICKS = 60;

	/** Ticks from leaving the launch area until impact. */
	private static int inboundTicks(MissileType type, double distance) {
		return Math.max(WARNING_TICKS + DESCENT_TICKS + 20, (int) (distance / type.speed) + DESCENT_TICKS);
	}

	/** Ticks from launch to impact. */
	public static int flightTicks(MissileType type, double distance) {
		return (type.strategic() ? 130 : ASCENT_TICKS) + inboundTicks(type, distance);
	}

	public static void queueLaunch(ServerLevel level, BlockPos pad, Vec3 target, int delay) {
		queueLaunch(level, pad, target, delay, -1, -1);
	}

	/** Launch on behalf of a team ({@code -1}: none); {@code satellite} is the target of an anti-satellite rocket ({@code -1}: none). */
	public static void queueLaunch(ServerLevel level, BlockPos pad, Vec3 target, int delay, int team, int satellite) {
		LAUNCHES.add(new Launch(level.dimension(), pad, target, new int[] {delay}, team, satellite));
	}

	/** Called by the ascending missile once it has left the launch area. */
	public static void inbound(ServerLevel level, MissileType type, Vec3 from, Vec3 target) {
		double dist = Math.sqrt(Mth.square(target.x - from.x) + Mth.square(target.z - from.z));
		FLIGHTS.add(new Flight(level.dimension(), type, from, target, inboundTicks(type, dist)));
	}

	public static void scheduleBlast(ServerLevel level, Vec3 pos, float power, int delay) {
		BLASTS.add(new Blast(level.dimension(), pos, power, new int[] {delay}));
	}

	public static void tick(MinecraftServer server) {
		// Collect what is due first and act afterwards: launches, descents and blasts can schedule new
		// entries (an explosion setting off another missile), which must not touch the lists mid-iteration.
		List<Launch> dueLaunches = new ArrayList<>();
		Iterator<Launch> launches = LAUNCHES.iterator();
		while (launches.hasNext()) {
			Launch l = launches.next();
			if (--l.delay()[0] <= 0) {
				launches.remove();
				dueLaunches.add(l);
			}
		}
		for (Launch l : dueLaunches) {
			ServerLevel level = server.getLevel(l.dimension());
			if (level != null && level.isLoaded(l.pad())) {
				if (level.getBlockState(l.pad()).getBlock() instanceof de.militarymod.block.StrategicLauncherBlock) {
					de.militarymod.block.StrategicLauncherBlock.startCountdown(level, l.pad(), l.target(), l.team(), l.satellite());
				} else {
					LaunchPadBlock.launch(level, l.pad(), l.target());
				}
			}
		}

		List<Flight> descending = new ArrayList<>();
		Iterator<Flight> flights = FLIGHTS.iterator();
		while (flights.hasNext()) {
			Flight f = flights.next();
			ServerLevel level = server.getLevel(f.dimension);
			if (level == null) {
				flights.remove();
				continue;
			}
			f.ticksLeft--;
			if (!f.warned && f.ticksLeft <= WARNING_TICKS + DESCENT_TICKS) {
				f.warned = true;
				keepLoaded(level, f.target);
				warn(level, f.target, f.type);
			}
			if (f.ticksLeft <= DESCENT_TICKS) {
				flights.remove();
				descending.add(f);
			}
		}
		for (Flight f : descending) {
			ServerLevel level = server.getLevel(f.dimension);
			keepLoaded(level, f.target);
			spawnDescent(level, f);
		}

		List<Blast> dueBlasts = new ArrayList<>();
		Iterator<Blast> blasts = BLASTS.iterator();
		while (blasts.hasNext()) {
			Blast b = blasts.next();
			if (--b.delay()[0] <= 0) {
				blasts.remove();
				dueBlasts.add(b);
			}
		}
		for (Blast b : dueBlasts) {
			ServerLevel level = server.getLevel(b.dimension());
			if (level != null) {
				level.explode(null, b.pos().x, b.pos().y, b.pos().z, b.power(), false, Level.ExplosionInteraction.TNT);
			}
		}
	}

	/**
	 * Keeps the target area loaded and ticking until the missile has hit (the ticket expires by itself).
	 * Radius 5: entities tick within 3 chunks and blocks (air defense batteries) within 4 chunks of the target.
	 */
	private static void keepLoaded(ServerLevel level, Vec3 pos) {
		level.getChunkSource().addTicketWithRadius(TicketType.PORTAL, ChunkPos.containing(BlockPos.containing(pos)), 5);
	}

	/** Makes every chunk along the descent path entity-ticking, so the missile keeps flying with no player around. */
	private static void keepPathLoaded(ServerLevel level, Vec3 from, Vec3 to) {
		Vec3 d = new Vec3(to.x - from.x, 0, to.z - from.z);
		int steps = Math.max(1, (int) Math.ceil(d.length() / 12.0));
		for (int i = 0; i <= steps; i++) {
			Vec3 p = from.add(d.scale(i / (double) steps));
			level.getChunkSource().addTicketWithRadius(TicketType.PORTAL, ChunkPos.containing(BlockPos.containing(p)), 3);
		}
	}

	private static void warn(ServerLevel level, Vec3 target, MissileType type) {
		level.playSound(null, target.x, target.y + 10, target.z, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 64.0F, 0.8F);
		int radius = type.nuclear() ? 400 : 128;
		for (ServerPlayer p : level.players()) {
			if (p.distanceToSqr(target.x, p.getY(), target.z) < (double) radius * radius) {
				p.sendOverlayMessage(Component.translatable(type.nuclear() ? "message.militarymod.nuclear_alarm" : "message.militarymod.air_raid").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
				level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 1.5F, 0.8F);
			}
		}
	}

	private static void spawnDescent(ServerLevel level, Flight f) {
		int x = Mth.floor(f.target.x);
		int z = Mth.floor(f.target.z);
		double groundY = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
		Vec3 impact = new Vec3(f.target.x, groundY, f.target.z);
		Vec3 back = new Vec3(f.from.x - impact.x, 0, f.from.z - impact.z);
		back = back.lengthSqr() > 1.0E-4 ? back.normalize() : new Vec3(1, 0, 0);
		double length = DESCENT_SPEED * DESCENT_TICKS;
		// steep dive: about 70 degrees
		Vec3 start = impact.add(back.scale(length * 0.34)).add(0, length * 0.94, 0);
		if (start.y > level.getMaxY() + 60) {
			start = new Vec3(start.x, level.getMaxY() + 60, start.z);
		}
		keepPathLoaded(level, start, impact);
		level.addFreshEntity(LongRangeMissile.descent(level, f.type, start, impact, DESCENT_SPEED));
		level.playSound(null, impact.x, impact.y + 30, impact.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.HOSTILE, 16.0F, 0.3F);
	}

	/** Warhead detonation: main blast, optional secondary blasts and fire. */
	public static void detonate(ServerLevel level, MissileType type, Vec3 pos, @Nullable Entity source) {
		if (type.nuclear()) {
			NuclearBlast.trigger(level, pos);
			return;
		}
		level.explode(source, pos.x, pos.y, pos.z, type.power, type.incendiary, Level.ExplosionInteraction.TNT);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, pos.x, pos.y, pos.z, 3, 2.0, 1.0, 2.0, 0);
		level.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, pos.x, pos.y + 2, pos.z, 40, 4.0, 2.0, 4.0, 0.02);
		for (int i = 0; i < type.secondaryBlasts; i++) {
			double a = (Math.PI * 2 * i) / type.secondaryBlasts + level.getRandom().nextDouble() * 0.6;
			double r = 5.0 + level.getRandom().nextDouble() * 2.0;
			scheduleBlast(level, pos.add(Math.cos(a) * r, 0.5, Math.sin(a) * r), 4.0F, 3 + i * 3);
		}
	}
}
