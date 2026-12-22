package de.militarymod.entity;

import de.militarymod.Hits;
import de.militarymod.ModDamageTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Hit-scan shot of a vehicle's machine gun: the bullet flies where the gunner looks, the tracer starts at the muzzle. */
final class VehicleGun {
	private VehicleGun() {}

	static void shoot(ServerLevel level, Player gunner, Vec3 muzzle, Vec3 eye, Vec3 look, float damage, double range, float spreadDeg) {
		Vec3 dir = look;
		if (spreadDeg > 0) {
			double s = Math.toRadians(spreadDeg) * 0.5;
			dir = look.add(new Vec3(level.getRandom().nextGaussian(), level.getRandom().nextGaussian(), level.getRandom().nextGaussian()).scale(s)).normalize();
		}
		Vec3 to = eye.add(dir.scale(range));
		BlockHitResult blockHit = level.clip(new ClipContext(eye, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, gunner));
		Vec3 end = blockHit.getType() == HitResult.Type.MISS ? to : blockHit.getLocation();
		Entity vehicle = gunner.getRootVehicle();
		AABB area = new AABB(eye, end).inflate(1.0);
		EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(gunner, eye, end, area,
			e -> e.isAlive() && e.isPickable() && !e.isSpectator() && e != gunner && e.getRootVehicle() != vehicle, eye.distanceToSqr(end));
		Vec3 impact = end;
		if (entityHit != null) {
			impact = entityHit.getLocation();
			Entity target = entityHit.getEntity();
			Hits.clearPause(target);
			target.hurtServer(level, ModDamageTypes.bullet(level, gunner), target instanceof LivingEntity || target instanceof ShipPart ? damage : damage * 0.5F);
			level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, impact.x, impact.y, impact.z, 2, 0.1, 0.1, 0.1, 0.1);
		} else if (blockHit.getType() == HitResult.Type.BLOCK) {
			BlockPos pos = blockHit.getBlockPos();
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(pos)), impact.x, impact.y, impact.z, 4, 0.05, 0.05, 0.05, 0.1);
		}
		// tracer from the muzzle to the impact point
		Vec3 line = impact.subtract(muzzle);
		double len = line.length();
		if (len > 1.0E-3) {
			Vec3 step = line.normalize();
			int steps = (int) Math.min(len / 2.0, 30);
			for (int i = 1; i <= steps; i++) {
				Vec3 p = muzzle.add(step.scale(i * 2.0));
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 1, 0, 0, 0, 0);
			}
		}
		level.sendParticles(ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, 1, 0.0, 0.0, 0.0, 0.0);
		level.sendParticles(ParticleTypes.SMOKE, muzzle.x, muzzle.y, muzzle.z, 2, 0.03, 0.03, 0.03, 0.01);
		level.playSound(null, muzzle.x, muzzle.y, muzzle.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 1.5F, 1.2F + level.getRandom().nextFloat() * 0.1F);
		level.playSound(null, muzzle.x, muzzle.y, muzzle.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.3F, 1.8F);
	}
}
