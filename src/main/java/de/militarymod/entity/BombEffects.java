package de.militarymod.entity;

import de.militarymod.repair.Damage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What the heavy bomber's three bombs do when they go off. */
public final class BombEffects {
	/** Radius of the sea of fire. */
	public static final int FIRE_RADIUS = 10;
	/** How much "hardness" a bunker buster can dig through before it goes off. */
	public static final int PENETRATION = 16;

	private BombEffects() {}

	/** Giant bomb: one huge explosion, a pillar of smoke and a long rumble. */
	public static void giant(ServerLevel level, ExplosiveProjectile bomb) {
		Vec3 p = bomb.position();
		level.explode(bomb, p.x, p.y, p.z, ExplosiveProjectile.Kind.GIANT_BOMB.power, false, Level.ExplosionInteraction.MOB);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, p.x, p.y + 1.0, p.z, 4, 3.0, 1.0, 3.0, 0.0);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, p.x, p.y + 3.0, p.z, 80, 3.5, 3.0, 3.5, 0.06);
		level.sendParticles(ParticleTypes.CLOUD, p.x, p.y + 6.0, p.z, 40, 2.0, 5.0, 2.0, 0.05);
		level.playSound(null, p.x, p.y, p.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 12.0F, 0.5F);
	}

	/** Incendiary bomb: a smaller blast that sets everything around it alight and covers the ground with fire. */
	public static void incendiary(ServerLevel level, ExplosiveProjectile bomb) {
		Vec3 p = bomb.position();
		level.explode(bomb, p.x, p.y, p.z, ExplosiveProjectile.Kind.INCENDIARY_BOMB.power, true, Level.ExplosionInteraction.MOB);
		boolean griefing = level.getGameRules().get(GameRules.MOB_GRIEFING);
		BlockPos centre = BlockPos.containing(p);
		if (griefing) {
			for (int dx = -FIRE_RADIUS; dx <= FIRE_RADIUS; dx++) {
				for (int dz = -FIRE_RADIUS; dz <= FIRE_RADIUS; dz++) {
					double d = Math.sqrt(dx * dx + dz * dz);
					if (d > FIRE_RADIUS || level.getRandom().nextDouble() > 0.9 - d / FIRE_RADIUS * 0.45) {
						continue;
					}
					placeFire(level, centre.offset(dx, 0, dz));
				}
			}
		}
		AABB burn = new AABB(p, p).inflate(FIRE_RADIUS + 2, 6, FIRE_RADIUS + 2);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, burn, LivingEntity::isAlive)) {
			e.igniteForSeconds(10.0F);
			e.hurtServer(level, level.damageSources().onFire(), 4.0F);
		}
		level.sendParticles(ParticleTypes.FLAME, p.x, p.y + 1.0, p.z, 160, 5.0, 1.5, 5.0, 0.12);
		level.sendParticles(ParticleTypes.LAVA, p.x, p.y + 1.0, p.z, 60, 4.0, 1.0, 4.0, 0.0);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, p.x, p.y + 2.0, p.z, 60, 4.0, 2.0, 4.0, 0.05);
		level.playSound(null, p.x, p.y, p.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 6.0F, 0.8F);
		level.playSound(null, p.x, p.y, p.z, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 6.0F, 0.6F);
	}

	/** Puts fire on the ground at (or just below / above) the given position, where there is a sturdy floor. */
	private static void placeFire(ServerLevel level, BlockPos start) {
		for (int dy = 3; dy >= -6; dy--) {
			BlockPos pos = start.above(dy);
			if (level.getBlockState(pos).isAir() && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) {
				BlockState fire = BaseFireBlock.getState(level, pos);
				if (fire.canSurvive(level, pos)) {
					Damage.run(() -> level.setBlock(pos, fire, Block.UPDATE_ALL));
				}
				return;
			}
		}
	}

	/**
	 * Bunker buster: after hitting the ground it digs in along its path through as much rock as its penetration
	 * allows and goes off down there, where bunkers and tunnels lie. It leaves a one-block shaft behind.
	 */
	public static void bunkerBuster(ServerLevel level, ExplosiveProjectile bomb, boolean hitBlock, Vec3 direction) {
		Vec3 p = bomb.position();
		float power = ExplosiveProjectile.Kind.BUNKER_BUSTER.power;
		if (!hitBlock) {
			level.explode(bomb, p.x, p.y, p.z, power, false, Level.ExplosionInteraction.MOB);
			return;
		}
		// dig along the direction of flight, mostly downwards
		Vec3 dir = direction.y < -0.6 ? direction : new Vec3(direction.x * 0.5, -1.0, direction.z * 0.5).normalize();
		boolean griefing = level.getGameRules().get(GameRules.MOB_GRIEFING);
		Vec3 pos = p;
		int cost = 0;
		BlockPos last = null;
		Vec3 end = p;
		for (int i = 0; i < 80 && cost < PENETRATION; i++) {
			Vec3 next = pos.add(dir.scale(0.5));
			BlockPos bp = BlockPos.containing(next);
			if (bp.equals(last)) {
				pos = next;
				continue;
			}
			last = bp;
			if (bp.getY() <= level.getMinY() + 1) {
				break;
			}
			BlockState state = level.getBlockState(bp);
			if (state.is(Blocks.BEDROCK) || state.is(Blocks.BARRIER)) {
				break;
			}
			if (!state.isAir() && state.getFluidState().isEmpty()) {
				float resistance = state.getBlock().getExplosionResistance();
				cost += resistance >= 1000.0F ? 4 : resistance >= 100.0F ? 3 : resistance >= 20.0F ? 2 : 1;
				if (griefing && resistance < 100.0F) {
					BlockPos broken = bp.immutable();
					Damage.run(() -> level.destroyBlock(broken, false));
				}
			}
			end = Vec3.atCenterOf(bp);
			pos = next;
		}
		level.sendParticles(ParticleTypes.EXPLOSION, p.x, p.y + 0.5, p.z, 6, 1.0, 0.3, 1.0, 0.0);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, p.x, p.y + 1.0, p.z, 30, 1.0, 2.0, 1.0, 0.05);
		level.playSound(null, p.x, p.y, p.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 3.0F, 1.2F);
		// a small blast where it went in, the real one deep down
		level.explode(bomb, p.x, p.y, p.z, 2.0F, false, Level.ExplosionInteraction.MOB);
		level.explode(bomb, end.x, end.y, end.z, power + Mth.clamp(cost / 4.0F, 0.0F, 3.0F), false, Level.ExplosionInteraction.MOB);
		level.playSound(null, end.x, end.y, end.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 8.0F, 0.5F);
	}
}
