package de.militarymod.missile;

import de.militarymod.ModGameRules;
import de.militarymod.repair.Damage;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Nuclear detonation of an ICBM: fireball, blast wave against entities, a crater carved over several
 * ticks (so the server does not freeze), a scorched ring with fires, a mushroom cloud and fallout.
 */
public final class NuclearBlast {
	/** Crater radius at ground level. */
	public static final int RADIUS = 30;
	/** Radius of the blast wave against entities. */
	public static final double KILL_RADIUS = 90.0;
	private static final double ABOVE_STRETCH = 1.4;
	private static final int MAX_HEIGHT = 70;
	private static final int SLICES_PER_TICK = 3;
	private static final int CLOUD_TICKS = 400;
	private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

	private static final class Job {
		final ResourceKey<Level> dimension;
		final Vec3 center;
		final long seed;
		/** Whether the blast tears up the ground (game rule {@code militarymod:nuke_block_damage}, read when it goes off). */
		final boolean breakBlocks;
		int age;
		int slice;

		Job(ResourceKey<Level> dimension, Vec3 center, long seed, boolean breakBlocks) {
			this.dimension = dimension;
			this.center = center;
			this.seed = seed;
			this.breakBlocks = breakBlocks;
		}
	}

	private static final List<Job> JOBS = new ArrayList<>();

	private NuclearBlast() {}

	public static void trigger(ServerLevel level, Vec3 pos) {
		BlockPos c = BlockPos.containing(pos);
		level.getChunkSource().addTicketWithRadius(TicketType.PORTAL, ChunkPos.containing(c), 4);
		JOBS.add(new Job(level.dimension(), pos, level.getRandom().nextLong(), level.getGameRules().get(ModGameRules.NUKE_BLOCK_DAMAGE)));
		flash(level, pos);
		blastWave(level, pos);
	}

	public static void tick(MinecraftServer server) {
		Iterator<Job> it = JOBS.iterator();
		while (it.hasNext()) {
			Job job = it.next();
			ServerLevel level = server.getLevel(job.dimension);
			if (level == null) {
				it.remove();
				continue;
			}
			int reach = (int) Math.ceil(RADIUS * ABOVE_STRETCH) + 2;
			int slices = 2 * reach + 1;
			if (job.slice < slices) {
				if (!job.breakBlocks) {
					// the world is spared: no crater, no scorched ring, only the fallout cloud
					job.slice = slices;
					fallout(level, job.center);
				}
				Damage.run(() -> {
					for (int i = 0; i < SLICES_PER_TICK && job.slice < slices; i++, job.slice++) {
						carveSlice(level, job, job.slice - reach, reach);
					}
					if (job.breakBlocks && job.slice >= slices) {
						scorch(level, job);
						fallout(level, job.center);
					}
				});
			}
			mushroomCloud(level, job.center, job.age);
			if (++job.age > CLOUD_TICKS && job.slice >= slices) {
				it.remove();
			}
		}
	}

	private static void flash(ServerLevel level, Vec3 pos) {
		level.sendParticles(net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFFFFF), true, true, pos.x, pos.y + 8, pos.z, 6, 6, 6, 6, 0);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, true, true, pos.x, pos.y + 4, pos.z, 30, 14, 8, 14, 0);
		for (ServerPlayer p : level.players()) {
			double d = p.position().distanceTo(pos);
			if (d < 600) {
				// the sound reaches everybody, loud and deep
				level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 4.0F, 0.2F);
				level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 4.0F, 0.4F);
			}
			if (d < 250) {
				p.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 200, 0));
				if (d < 160) {
					p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0));
				}
			}
		}
	}

	private static void blastWave(ServerLevel level, Vec3 pos) {
		AABB box = new AABB(pos, pos).inflate(KILL_RADIUS);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box)) {
			double d = e.position().distanceTo(pos);
			if (d > KILL_RADIUS) {
				continue;
			}
			double f = 1.0 - d / KILL_RADIUS;
			float damage = (float) (300.0 * f * f + 6.0);
			e.hurtServer(level, level.damageSources().explosion(null, null), damage);
			if (d < KILL_RADIUS * 0.7) {
				e.igniteForSeconds(12.0F);
			}
			Vec3 push = e.position().subtract(pos).add(0, 2, 0);
			if (push.lengthSqr() > 1.0E-4) {
				e.push(push.normalize().scale(4.0 * f));
				e.needsSync = true;
			}
		}
	}

	/** Removes everything inside the crater shape for one x-slice. */
	private static void carveSlice(ServerLevel level, Job job, int dx, int reach) {
		int cx = Mth.floor(job.center.x);
		int cy = Mth.floor(job.center.y);
		int cz = Mth.floor(job.center.z);
		RandomSource rnd = RandomSource.create(job.seed + dx * 341873128712L);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int minY = level.getMinY() + 1;
		int maxY = Math.min(level.getMaxY(), cy + MAX_HEIGHT);
		for (int dz = -reach; dz <= reach; dz++) {
			double h2 = dx * dx + dz * dz;
			double noise = 1.0 + (rnd.nextDouble() - 0.5) * 0.16;
			double r = RADIUS * noise;
			double rAbove = r * ABOVE_STRETCH;
			if (h2 > rAbove * rAbove) {
				continue;
			}
			// bowl below ground: depth 0.55 * radius
			double depth = 0.55 * r * Math.sqrt(Math.max(0, 1 - h2 / (r * r)));
			int bottom = Math.max(minY, cy - (int) depth);
			// above ground: everything in a flattened dome is torn away
			double top = rAbove * Math.sqrt(Math.max(0, 1 - h2 / (rAbove * rAbove))) * 2.2;
			int ceiling = Math.min(maxY, cy + (int) top);
			for (int y = bottom; y <= ceiling; y++) {
				pos.set(cx + dx, y, cz + dz);
				BlockState state = level.getBlockState(pos);
				if (state.isAir() || state.getDestroySpeed(level, pos) < 0) {
					continue;
				}
				level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
			}
			// melted glassy floor in the middle of the crater
			if (h2 < (r * 0.6) * (r * 0.6) && bottom > minY && rnd.nextFloat() < 0.35F) {
				pos.set(cx + dx, bottom - 1, cz + dz);
				if (!level.getBlockState(pos).isAir() && level.getBlockState(pos).getDestroySpeed(level, pos) >= 0) {
					level.setBlock(pos, rnd.nextFloat() < 0.3F ? Blocks.MAGMA_BLOCK.defaultBlockState() : Blocks.BLACKSTONE.defaultBlockState(), FLAGS);
				}
			}
		}
	}

	/** Burnt ground and fires in a ring around the crater. */
	private static void scorch(ServerLevel level, Job job) {
		RandomSource rnd = RandomSource.create(job.seed ^ 0x5DEECE66DL);
		int cx = Mth.floor(job.center.x);
		int cz = Mth.floor(job.center.z);
		int outer = (int) (RADIUS * 2.4);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int dx = -outer; dx <= outer; dx++) {
			for (int dz = -outer; dz <= outer; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d < RADIUS * 0.8 || d > outer) {
					continue;
				}
				double chance = 1.0 - (d - RADIUS * 0.8) / (outer - RADIUS * 0.8);
				if (rnd.nextDouble() > chance) {
					continue;
				}
				int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, cx + dx, cz + dz);
				pos.set(cx + dx, y - 1, cz + dz);
				BlockState ground = level.getBlockState(pos);
				if (ground.is(BlockTags.LEAVES) || ground.is(Blocks.SNOW) || ground.is(BlockTags.REPLACEABLE)) {
					level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
					pos.move(0, -1, 0);
					ground = level.getBlockState(pos);
				}
				if (ground.is(Blocks.GRASS_BLOCK) || ground.is(Blocks.PODZOL) || ground.is(Blocks.MYCELIUM) || ground.is(Blocks.DIRT)) {
					level.setBlock(pos, rnd.nextFloat() < 0.5F ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.DIRT.defaultBlockState(), FLAGS);
				} else if (ground.is(BlockTags.SAND)) {
					level.setBlock(pos, Blocks.GLASS.defaultBlockState(), FLAGS);
				}
				if (rnd.nextDouble() < 0.18 * chance) {
					BlockPos above = pos.above();
					if (level.getBlockState(above).isAir() && Blocks.FIRE.defaultBlockState().canSurvive(level, above)) {
						level.setBlock(above, Blocks.FIRE.defaultBlockState(), Block.UPDATE_ALL);
					}
				}
			}
		}
	}

	/** Radioactive fallout: a lingering cloud that poisons and withers everything in the crater. */
	private static void fallout(ServerLevel level, Vec3 center) {
		int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(center.x), Mth.floor(center.z));
		AreaEffectCloud cloud = new AreaEffectCloud(level, center.x, y, center.z);
		cloud.setRadius(RADIUS * 1.2F);
		cloud.setDuration(20 * 90);
		cloud.setWaitTime(0);
		cloud.setRadiusPerTick(-RADIUS * 0.6F / (20 * 90));
		cloud.setCustomParticle(ParticleTypes.WHITE_ASH);
		cloud.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 1));
		cloud.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 0));
		cloud.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 160, 0));
		level.addFreshEntity(cloud);
	}

	/** Fireball, rising stem and spreading cap made of long-lived smoke particles. */
	private static void mushroomCloud(ServerLevel level, Vec3 c, int age) {
		if (age < 60 && age % 3 == 0) {
			double rise = age * 0.6;
			level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, true, true, c.x, c.y + rise, c.z, 3, 6, 4, 6, 0);
			level.sendParticles(ParticleTypes.FLAME, true, true, c.x, c.y + rise, c.z, 60, 8, 6, 8, 0.05);
			level.sendParticles(ParticleTypes.LAVA, true, true, c.x, c.y + rise, c.z, 20, 6, 4, 6, 0);
		}
		if (age % 2 != 0 || age > CLOUD_TICKS - 100) {
			return;
		}
		double grow = Math.min(1.0, age / 120.0);
		double stemTop = 25 + 45 * grow;
		// stem
		for (int i = 0; i < 6; i++) {
			double y = c.y + level.getRandom().nextDouble() * stemTop;
			level.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, true, c.x, y, c.z, 2, 3.0 + grow * 2, 1.0, 3.0 + grow * 2, 0.01);
		}
		// cap: a ring that spreads out at the top of the stem
		double capRadius = 8 + 22 * grow;
		for (int i = 0; i < 10; i++) {
			double a = level.getRandom().nextDouble() * Math.PI * 2;
			double r = capRadius * Math.sqrt(level.getRandom().nextDouble());
			double y = c.y + stemTop + (level.getRandom().nextDouble() - 0.3) * 10;
			level.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, true, c.x + Math.cos(a) * r, y, c.z + Math.sin(a) * r, 2, 2, 2, 2, 0.01);
			if (age < 120) {
				level.sendParticles(ParticleTypes.FLAME, true, true, c.x + Math.cos(a) * r * 0.6, y, c.z + Math.sin(a) * r * 0.6, 4, 2, 2, 2, 0.02);
			}
		}
		// dust ring rolling outwards on the ground
		if (age < 100) {
			double ring = RADIUS * 0.8 + age * 0.9;
			for (int i = 0; i < 16; i++) {
				double a = level.getRandom().nextDouble() * Math.PI * 2;
				level.sendParticles(ParticleTypes.LARGE_SMOKE, true, true, c.x + Math.cos(a) * ring, c.y + 1, c.z + Math.sin(a) * ring, 2, 1.5, 0.5, 1.5, 0.05);
			}
		}
	}
}
