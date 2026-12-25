package de.militarymod.missile;

import de.militarymod.ModDamageTypes;
import de.militarymod.ModGameRules;
import de.militarymod.entity.OrbitalBeamEntity;
import de.militarymod.item.TargetMemoryItem;
import de.militarymod.repair.Damage;
import de.militarymod.team.Team;
import de.militarymod.team.Teams;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The two weapons of a combat satellite, fired from a satellite terminal at the point stored on the target memory:
 * <ul>
 * <li>{@link Weapon#LASER}: after a short charge a beam of light stands on the target for eight seconds, burns
 * down into the ground and hurts everything in it;</li>
 * <li>{@link Weapon#ROD}: a tungsten rod (the "rod of god") falls from orbit and hits with the force of a very
 * big explosion.</li>
 * </ul>
 * Both give the people down there a warning. A satellite needs a long time before it can fire again.
 */
public final class OrbitalStrikes {
	public enum Weapon {
		LASER(0, 3600),
		ROD(1, 12000);

		public final int id;
		/** Ticks until the satellite may fire again. */
		public final int cooldown;

		Weapon(int id, int cooldown) {
			this.id = id;
			this.cooldown = cooldown;
		}

		public static @Nullable Weapon byId(int id) {
			for (Weapon w : values()) {
				if (w.id == id) {
					return w;
				}
			}
			return null;
		}
	}

	/** Laser: ticks of charging (thin guide beam and ring on the ground), then ticks of burning. */
	public static final int LASER_CHARGE = 100;
	public static final int LASER_BURN = 160;
	/** Rod: ticks of warning, then the visible fall, then the impact. */
	public static final int ROD_WARNING = 120;
	public static final int ROD_FALL = 40;
	/** The satellites are above all of this: how far the beam and the streak reach up. */
	private static final int SKY = 220;
	private static final double LASER_RADIUS = 4.5;
	private static final double BORE_RADIUS = 2.6;
	private static final int BORE_DEPTH = 28;
	private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
	/** A strike on a chunk that does not load within this many extra ticks is dropped. */
	private static final int LOAD_TIMEOUT = 400;

	private static final class Strike {
		final ResourceKey<Level> dimension;
		final Weapon weapon;
		final int x;
		final int z;
		final @Nullable UUID owner;
		final boolean breakBlocks;
		int age;
		int waiting;
		/** The picture of the strike (column of light, falling rod); null until the target chunk is there. */
		@Nullable OrbitalBeamEntity beam;

		Strike(ResourceKey<Level> dimension, Weapon weapon, int x, int z, @Nullable UUID owner, boolean breakBlocks) {
			this.dimension = dimension;
			this.weapon = weapon;
			this.x = x;
			this.z = z;
			this.owner = owner;
			this.breakBlocks = breakBlocks;
		}

		/** Tick at which the effect on the ground begins: the laser burns, the rod lands. */
		int effectStart() {
			return weapon == Weapon.LASER ? LASER_CHARGE : ROD_WARNING + ROD_FALL;
		}

		int length() {
			return weapon == Weapon.LASER ? LASER_CHARGE + LASER_BURN : ROD_WARNING + ROD_FALL + 1;
		}
	}

	private static final net.minecraft.core.particles.ColorParticleOption FLASH =
		net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFFFFF);
	private static final List<Strike> STRIKES = new ArrayList<>();

	private OrbitalStrikes() {}

	public static void clear() {
		STRIKES.clear();
	}

	public static int active() {
		return STRIKES.size();
	}

	/**
	 * A player fires a combat satellite from a satellite terminal. Returns an error message, or null when the strike
	 * has been launched. The target is the point on the player's target memory.
	 */
	public static @Nullable Component fire(ServerPlayer player, int satelliteId, Weapon weapon) {
		MinecraftServer server = player.level().getServer();
		SatelliteNetwork net = SatelliteNetwork.get(server);
		Team team = Teams.of(player);
		Satellite sat = net.find(satelliteId);
		if (sat == null || !sat.kind().canFire() || !sat.usableBy(team)) {
			return Component.translatable("message.militarymod.orbital_no_satellite");
		}
		long now = server.overworld().getGameTime();
		if (!sat.ready(now)) {
			return Component.translatable("message.militarymod.orbital_cooling", sat.name(), (int) ((sat.readyAt() - now) / 20));
		}
		// from the space station the strike also goes down onto the overworld
		ServerLevel level = de.militarymod.station.SpaceStation.surface(player);
		if (level.dimension() != Level.OVERWORLD) {
			return Component.translatable("message.militarymod.orbital_overworld");
		}
		BlockPos target = TargetMemoryItem.target(player);
		if (target == null) {
			return Component.translatable("message.militarymod.orbital_no_target");
		}
		if (Math.abs(target.getX()) > 29_999_000 || Math.abs(target.getZ()) > 29_999_000) {
			return Component.translatable("message.militarymod.orbital_no_target");
		}
		// a station with people aboard needs only half the time between two shots
		boolean crewed = sat.kind() == Satellite.Kind.STATION && de.militarymod.station.SpaceStation.crew(server, sat.id()) > 0;
		net.setReadyAt(sat.id(), now + (crewed ? weapon.cooldown / 2 : weapon.cooldown));
		start(level, weapon, target.getX(), target.getZ(), player.getUUID());
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0F, weapon == Weapon.LASER ? 1.8F : 0.6F);
		return null;
	}

	/** Starts a strike on a block column, without any satellite (the terminal and the admin command both end up here). */
	public static void start(ServerLevel level, Weapon weapon, int x, int z, @Nullable UUID owner) {
		STRIKES.add(new Strike(level.dimension(), weapon, x, z, owner, level.getGameRules().get(ModGameRules.ORBITAL_BLOCK_DAMAGE)));
		keepLoaded(level, x, z);
	}

	public static void tick(MinecraftServer server) {
		if (STRIKES.isEmpty()) {
			return;
		}
		List<Strike> snapshot = new ArrayList<>(STRIKES);
		for (Strike st : snapshot) {
			ServerLevel level = server.getLevel(st.dimension);
			if (level == null || !step(server, level, st)) {
				STRIKES.remove(st);
			}
		}
	}

	/** One tick of a strike; false when it is over. */
	private static boolean step(MinecraftServer server, ServerLevel level, Strike st) {
		if (st.age % 20 == 0) {
			keepLoaded(level, st.x, st.z);
		}
		boolean loaded = level.hasChunk(st.x >> 4, st.z >> 4);
		if (!loaded && st.age >= st.effectStart() - 1) {
			// the target area has to be there before anything happens on the ground
			if (++st.waiting > LOAD_TIMEOUT) {
				return false;
			}
			return true;
		}
		int ground = loaded ? level.getHeight(Heightmap.Types.MOTION_BLOCKING, st.x, st.z) : level.getSeaLevel();
		double cx = st.x + 0.5;
		double cz = st.z + 0.5;
		if (st.age == 0) {
			announce(level, st, cx, cz);
		}
		if (loaded) {
			showBeam(level, st, ground, cx, cz);
		}
		if (st.weapon == Weapon.LASER) {
			laser(server, level, st, ground, cx, cz);
		} else {
			rod(level, st, ground, cx, cz);
		}
		st.age++;
		if (st.age >= st.length()) {
			endBeam(st);
			return false;
		}
		return true;
	}

	/** Makes sure the picture of the strike stands (again) and shows the right phase of it. */
	private static void showBeam(ServerLevel level, Strike st, int ground, double cx, double cz) {
		OrbitalBeamEntity beam = st.beam;
		if (beam == null || beam.isRemoved()) {
			beam = OrbitalBeamEntity.create(level, st.weapon == Weapon.LASER ? OrbitalBeamEntity.LASER : OrbitalBeamEntity.ROD, cx, ground, cz);
			level.addFreshEntity(beam);
			st.beam = beam;
		}
		int phase;
		if (st.weapon == Weapon.LASER) {
			phase = st.age < LASER_CHARGE ? OrbitalBeamEntity.CHARGE : OrbitalBeamEntity.BURN;
		} else {
			phase = st.age < ROD_WARNING ? OrbitalBeamEntity.WARNING : OrbitalBeamEntity.FALL;
		}
		beam.setPhase(phase);
	}

	/** The laser dies out (the picture removes itself after a moment), the rod is gone with the impact. */
	private static void endBeam(Strike st) {
		OrbitalBeamEntity beam = st.beam;
		if (beam == null || beam.isRemoved()) {
			return;
		}
		if (st.weapon == Weapon.LASER) {
			beam.setPhase(OrbitalBeamEntity.FADE);
		} else {
			beam.discard();
		}
	}

	/** Everyone within reach hears the warning; the countdown is shown to those who can still run. */
	private static void announce(ServerLevel level, Strike st, double cx, double cz) {
		level.playSound(null, cx, level.getSeaLevel() + 20, cz, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 64.0F, 0.6F);
		for (ServerPlayer p : level.players()) {
			if (p.distanceToSqr(cx, p.getY(), cz) < 256.0 * 256.0) {
				p.sendSystemMessage(Component.translatable(st.weapon == Weapon.LASER ? "message.militarymod.orbital_alarm_laser" : "message.militarymod.orbital_alarm_rod").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
			}
		}
	}

	private static void countdown(ServerLevel level, double cx, double cz, int ticksLeft, String key) {
		if (ticksLeft % 20 != 0 || ticksLeft > 100 || ticksLeft <= 0) {
			return;
		}
		int seconds = ticksLeft / 20;
		for (ServerPlayer p : level.players()) {
			if (p.distanceToSqr(cx, p.getY(), cz) < 96.0 * 96.0) {
				p.sendOverlayMessage(Component.translatable(key, seconds).withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
			}
		}
		level.playSound(null, cx, level.getSeaLevel(), cz, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.HOSTILE, 8.0F, seconds <= 2 ? 1.6F : 1.0F);
	}

	private static void keepLoaded(ServerLevel level, int x, int z) {
		level.getChunkSource().addTicketWithRadius(TicketType.PORTAL, new ChunkPos(x >> 4, z >> 4), 4);
	}

	// ------------------------------------------------------------------ laser

	private static void laser(MinecraftServer server, ServerLevel level, Strike st, int ground, double cx, double cz) {
		int age = st.age;
		if (age < LASER_CHARGE) {
			countdown(level, cx, cz, LASER_CHARGE - age, "message.militarymod.orbital_laser_countdown");
			if (age % 3 == 0) {
				// sparks run up the guide beam
				double y = ground + 1 + level.getRandom().nextDouble() * 30.0;
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, true, true, cx, y, cz, 3, 0.4, 0.4, 0.4, 0.02);
			}
			return;
		}
		int k = age - LASER_CHARGE;
		if (k == 0) {
			level.playSound(null, cx, ground, cz, SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 64.0F, 0.5F);
			level.playSound(null, cx, ground, cz, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 64.0F, 1.4F);
		}
		// the beam itself is the picture (OrbitalBeamEntity); here only sparks, sizzling lava and smoke around its foot
		if (k == 0) {
			level.sendParticles(FLASH, true, true, cx, ground + 1.0, cz, 1, 0, 0, 0, 0);
		}
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, true, true, cx, ground + 1.5, cz, 6, 2.5, 1.5, 2.5, 0.15);
		level.sendParticles(ParticleTypes.LAVA, true, true, cx, ground + 0.5, cz, 4, 2.5, 0.3, 2.5, 0);
		level.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, true, cx, ground + 1.0, cz, 3, 1.5, 0.5, 1.5, 0.05);
		if (k % 6 == 0) {
			level.playSound(null, cx, ground, cz, SoundEvents.BEACON_AMBIENT, SoundSource.HOSTILE, 32.0F, 0.5F);
			level.playSound(null, cx, ground, cz, SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 16.0F, 0.6F);
		}

		if (k % 4 == 0) {
			burnEntities(server, level, st, ground, cx, cz);
		}
		if (st.breakBlocks) {
			Damage.run(() -> bore(level, st, ground, k));
		}
	}

	/** The beam hurts everything inside it, hard, and sets it on fire. */
	private static void burnEntities(MinecraftServer server, ServerLevel level, Strike st, int ground, double cx, double cz) {
		Entity owner = st.owner == null ? null : server.getPlayerList().getPlayer(st.owner);
		DamageSource source = ModDamageTypes.orbitalLaser(level, owner);
		AABB box = new AABB(cx - LASER_RADIUS, ground - BORE_DEPTH, cz - LASER_RADIUS, cx + LASER_RADIUS, ground + SKY, cz + LASER_RADIUS);
		for (Entity e : level.getEntities((Entity) null, box, Entity::isAlive)) {
			double dx = e.getX() - cx;
			double dz = e.getZ() - cz;
			if (dx * dx + dz * dz > LASER_RADIUS * LASER_RADIUS || e.isSpectator()) {
				continue;
			}
			e.hurtServer(level, source, 14.0F);
			e.igniteForSeconds(8.0F);
		}
	}

	/** Burns a round shaft into the ground, one layer every few ticks, and sets fire to what lies around it. */
	private static void bore(ServerLevel level, Strike st, int ground, int k) {
		int depth = k / 4;
		if (k % 4 == 0 && depth <= BORE_DEPTH) {
			int y = ground - 1 - depth;
			if (y > level.getMinY() + 1) {
				int r = (int) Math.ceil(BORE_RADIUS);
				BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
				for (int dx = -r; dx <= r; dx++) {
					for (int dz = -r; dz <= r; dz++) {
						// a little narrower further down, so it ends in a point
						double radius = BORE_RADIUS * (1.0 - depth / (double) (BORE_DEPTH * 2));
						if (dx * dx + dz * dz > radius * radius) {
							continue;
						}
						pos.set(st.x + dx, y, st.z + dz);
						BlockState s = level.getBlockState(pos);
						if (!s.isAir() && s.getDestroySpeed(level, pos) >= 0) {
							level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
						}
					}
				}
			}
		}
		// scorched surface around the hole: fire on a few random spots every tick
		for (int i = 0; i < 2; i++) {
			double a = level.getRandom().nextDouble() * Math.PI * 2;
			double d = 3.0 + level.getRandom().nextDouble() * 6.0;
			int bx = Mth.floor(st.x + 0.5 + Math.cos(a) * d);
			int bz = Mth.floor(st.z + 0.5 + Math.sin(a) * d);
			if (!level.hasChunk(bx >> 4, bz >> 4)) {
				continue;
			}
			int by = level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz);
			BlockPos above = new BlockPos(bx, by, bz);
			if (level.getBlockState(above).isAir() && level.getBlockState(above.below()).isSolid()) {
				level.setBlock(above, Blocks.FIRE.defaultBlockState(), Block.UPDATE_ALL);
			}
		}
	}

	// ------------------------------------------------------------------ rod of god

	private static void rod(ServerLevel level, Strike st, int ground, double cx, double cz) {
		int age = st.age;
		int toImpact = ROD_WARNING + ROD_FALL - age;
		if (age < ROD_WARNING) {
			countdown(level, cx, cz, toImpact, "message.militarymod.orbital_rod_countdown");
			return;
		}
		if (age < ROD_WARNING + ROD_FALL) {
			// the rod glows white-hot and draws a trail of fire down the sky
			double head = ground + (toImpact) * (SKY * 1.6 / ROD_FALL);
			if (age == ROD_WARNING) {
				level.playSound(null, cx, ground + 40, cz, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.HOSTILE, 64.0F, 0.3F);
			}
			if (age % 4 == 0) {
				level.playSound(null, cx, Math.min(head, ground + 60), cz, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 24.0F, 0.4F);
			}
			// (the rod and its glowing trail are the picture, OrbitalBeamEntity; these are the sparks and smoke it sheds)
			for (int i = 0; i < 12; i++) {
				double y = head + 4 + i * 4.0;
				level.sendParticles(ParticleTypes.FLAME, true, true, cx, y, cz, 1, 0.5, 0.5, 0.5, 0.02);
				level.sendParticles(ParticleTypes.LARGE_SMOKE, true, true, cx, y, cz, 1, 0.8, 0.8, 0.8, 0.01);
			}
			return;
		}
		// impact
		impact(level, st, ground, cx, cz);
	}

	private static void impact(ServerLevel level, Strike st, int ground, double cx, double cz) {
		Level.ExplosionInteraction interaction = st.breakBlocks ? Level.ExplosionInteraction.TNT : Level.ExplosionInteraction.NONE;
		level.explode(null, cx, ground, cz, 18.0F, false, interaction);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, true, true, cx, ground + 2, cz, 5, 6.0, 2.0, 6.0, 0);
		level.sendParticles(FLASH, true, true, cx, ground + 3, cz, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.LAVA, true, true, cx, ground + 2, cz, 120, 8.0, 3.0, 8.0, 0);
		level.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, true, cx, ground + 6, cz, 100, 8.0, 10.0, 8.0, 0.04);
		level.playSound(null, cx, ground, cz, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 64.0F, 0.35F);
		level.playSound(null, cx, ground, cz, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 64.0F, 0.5F);
		if (st.breakBlocks) {
			// ejecta: a ring of secondary blasts around the crater
			for (int i = 0; i < 6; i++) {
				double a = Math.PI * 2 * i / 6 + level.getRandom().nextDouble() * 0.5;
				double r = 11.0 + level.getRandom().nextDouble() * 4.0;
				MissileStrikes.scheduleBlast(level, new Vec3(cx + Math.cos(a) * r, ground + 0.5, cz + Math.sin(a) * r), 6.0F, 3 + i * 2);
			}
		}
	}
}
