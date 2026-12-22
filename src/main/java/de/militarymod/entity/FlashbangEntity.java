package de.militarymod.entity;

import de.militarymod.item.ModItems;
import de.militarymod.team.Team;
import de.militarymod.team.Teams;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Flashbang: no splinters, only light and noise. Whoever has it in sight is blinded and stops fighting for a moment; the
 * thrower and their team are spared.
 */
public class FlashbangEntity extends GrenadeEntity {
	private static final double RADIUS = 9.0;

	public FlashbangEntity(EntityType<? extends FlashbangEntity> type, Level level) {
		super(type, level);
	}

	public FlashbangEntity(Level level, LivingEntity owner) {
		super(ModEntities.FLASHBANG, owner, level, ModItems.FLASHBANG.getDefaultInstance());
	}

	@Override
	protected Item getDefaultItem() {
		return ModItems.FLASHBANG;
	}

	@Override
	protected int fuseTicks() {
		return 28;
	}

	@Override
	protected void detonate(ServerLevel level) {
		Vec3 at = this.position().add(0, 0.3, 0);
		Entity owner = this.getOwner();
		Team team = Teams.of(owner);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(at, RADIUS * 2, RADIUS * 2, RADIUS * 2),
				e -> e.isAlive() && !e.isSpectator() && e.position().distanceToSqr(at) <= RADIUS * RADIUS)) {
			if (e == owner || Teams.isFriend(team, e) || e instanceof Player p && p.isCreative()) {
				continue;
			}
			if (level.clip(new ClipContext(at, e.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType()
					!= HitResult.Type.MISS) {
				continue; // behind a wall
			}
			if (e instanceof SoldierEntity soldier) {
				soldier.stun(90);
			} else if (e instanceof Player) {
				e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80), this);
				e.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 100), this);
				e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1), this);
			} else if (e instanceof Mob mob) {
				mob.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 4), this);
				mob.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, 2), this);
				mob.setTarget(null);
			}
		}
		Alarm.noise(level, at, 32.0); // civilians run from the bang
		level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 60, 0.3, 0.3, 0.3, 0.6);
		level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 2, 0.2, 0.2, 0.2, 0.0);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.2F, 2.0F);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.PLAYERS, 2.0F, 1.8F);
	}
}
