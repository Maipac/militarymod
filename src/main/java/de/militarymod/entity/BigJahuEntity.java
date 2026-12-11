package de.militarymod.entity;

import de.militarymod.ireal.Ireal;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.illager.Vindicator;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Big Jahu, the end boss of the Ireal realm. A giant brute (three times player size) with a boss bar and three special
 * attacks: a ground slam (jumps up, crashes down and hurls nearby players away), a leap towards targets that keep their
 * distance, and a fan of fireballs. Below half health he becomes enraged: faster, and he calls three vindicators.
 */
public class BigJahuEntity extends Monster {
	public static final float SCALE = 3.0F;

	private final ServerBossEvent bossBar = new ServerBossEvent(getUUID(),
		Component.translatable("entity.militarymod.big_jahu").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD),
		BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);

	private boolean enraged;
	private int slamCooldown = 100;
	private int leapCooldown = 60;
	private int fireballCooldown = 80;
	/** Ticks since the slam jump started, or -1 when no slam is in progress. */
	private int slamTicks = -1;

	public BigJahuEntity(EntityType<? extends BigJahuEntity> type, Level level) {
		super(type, level);
		this.xpReward = 500;
		setPersistenceRequired();
		bossBar.setDarkenScreen(true).setPlayBossMusic(true);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
			.add(Attributes.MAX_HEALTH, 400.0)
			.add(Attributes.ATTACK_DAMAGE, 14.0)
			.add(Attributes.ATTACK_KNOCKBACK, 1.5)
			.add(Attributes.ARMOR, 10.0)
			.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
			.add(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 1.0)
			.add(Attributes.MOVEMENT_SPEED, 0.3)
			.add(Attributes.FOLLOW_RANGE, 64.0)
			.add(Attributes.SCALE, SCALE);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
		goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.8));
		goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 16.0F));
		goalSelector.addGoal(8, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		bossBar.setProgress(getHealth() / getMaxHealth());

		// Fell off the arena: back to the centre instead of dying in the void.
		if (Ireal.isIreal(level) && getY() < Ireal.CENTER.getY() - 30) {
			teleportTo(Ireal.CENTER.getX() + 0.5, Ireal.CENTER.getY() + 1, Ireal.CENTER.getZ() + 0.5);
			setDeltaMovement(Vec3.ZERO);
			resetFallDistance();
		}

		if (!enraged && getHealth() < getMaxHealth() * 0.5F) {
			enrage(level);
		}

		slamCooldown--;
		leapCooldown--;
		fireballCooldown--;

		if (slamTicks >= 0) {
			slamTicks++;
			if (slamTicks > 8 && onGround()) {
				slam(level);
				slamTicks = -1;
			} else if (slamTicks > 80) {
				slamTicks = -1;
			}
			return;
		}

		LivingEntity target = getTarget();
		if (target == null || !target.isAlive()) {
			return;
		}
		double dist = distanceTo(target);

		if (slamCooldown <= 0 && dist < 9.0 && onGround()) {
			// Wind up: jump high, the slam happens on landing.
			setDeltaMovement(getDeltaMovement().x * 0.2, 1.0, getDeltaMovement().z * 0.2);
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 3.0F, 0.6F);
			slamTicks = 0;
			slamCooldown = enraged ? 120 : 180;
		} else if (leapCooldown <= 0 && dist > 14.0 && dist < 40.0 && onGround()) {
			Vec3 dir = target.position().subtract(position()).normalize();
			setDeltaMovement(dir.x * 1.6, 0.9, dir.z * 1.6);
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 2.0F, 0.8F);
			leapCooldown = enraged ? 80 : 140;
		} else if (fireballCooldown <= 0 && dist > 6.0 && hasLineOfSight(target)) {
			shootFireballs(level, target);
			fireballCooldown = enraged ? 50 : 90;
		}
	}

	private void slam(ServerLevel level) {
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 3.0F, 0.6F);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY(), getZ(), 1, 0, 0, 0, 0);
		for (int i = 0; i < 24; i++) {
			double a = i * Math.PI * 2 / 24;
			level.sendParticles(ParticleTypes.CLOUD, getX() + Math.cos(a) * 4, getY() + 0.2, getZ() + Math.sin(a) * 4, 3, 0.3, 0.1, 0.3, 0.05);
		}
		float damage = enraged ? 14.0F : 10.0F;
		List<LivingEntity> victims = level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(8.0, 3.0, 8.0),
			e -> e != this && e.isAlive() && !(e instanceof Vindicator));
		for (LivingEntity victim : victims) {
			Vec3 away = victim.position().subtract(position()).multiply(1, 0, 1);
			double len = Math.max(away.length(), 0.5);
			double strength = Mth.clamp(1.0 - len / 9.0, 0.3, 1.0);
			victim.hurtServer(level, damageSources().mobAttack(this), damage * (float) strength);
			victim.push(away.x / len * 2.2 * strength, 0.9 * strength, away.z / len * 2.2 * strength);
			victim.needsSync = true;
		}
	}

	private void shootFireballs(ServerLevel level, LivingEntity target) {
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 2.0F, 0.7F);
		Vec3 eye = getEyePosition();
		Vec3 aim = target.getEyePosition().subtract(eye).normalize();
		int count = enraged ? 5 : 3;
		for (int i = 0; i < count; i++) {
			double spread = (i - (count - 1) / 2.0) * 0.12;
			Vec3 dir = aim.yRot((float) spread);
			SmallFireball fireball = new SmallFireball(level, this, dir.normalize());
			fireball.setPos(eye.x + dir.x * 2.0, eye.y + dir.y * 2.0, eye.z + dir.z * 2.0);
			level.addFreshEntity(fireball);
		}
	}

	private void enrage(ServerLevel level) {
		enraged = true;
		bossBar.setColor(BossEvent.BossBarColor.RED);
		getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.38);
		getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(18.0);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 3.0F, 0.8F);
		level.getServer().getPlayerList().broadcastSystemMessage(
			Component.translatable("message.militarymod.big_jahu_enraged").withStyle(ChatFormatting.RED, ChatFormatting.BOLD), false);
		for (int i = 0; i < 3; i++) {
			Vindicator guard = net.minecraft.world.entity.EntityTypes.VINDICATOR.create(level, EntitySpawnReason.MOB_SUMMONED);
			if (guard == null) {
				continue;
			}
			double a = i * Math.PI * 2 / 3;
			guard.snapTo(getX() + Math.cos(a) * 4, getY() + 0.5, getZ() + Math.sin(a) * 4, getYRot(), 0.0F);
			guard.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
			guard.setTarget(getTarget());
			guard.setPersistenceRequired();
			level.addFreshEntity(guard);
			level.sendParticles(ParticleTypes.PORTAL, guard.getX(), guard.getY() + 1, guard.getZ(), 40, 0.5, 1.0, 0.5, 0.5);
		}
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (level() instanceof ServerLevel level) {
			bossBar.removeAllPlayers();
			level.getServer().getPlayerList().broadcastSystemMessage(
				Component.translatable("message.militarymod.big_jahu_defeated").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), false);
		}
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
		super.dropCustomDeathLoot(level, source, killedByPlayer);
		spawnAtLocation(level, new ItemStack(Items.NETHER_STAR));
		spawnAtLocation(level, new ItemStack(Items.DIAMOND, 6 + random.nextInt(5)));
		spawnAtLocation(level, new ItemStack(Items.NETHERITE_SCRAP, 2 + random.nextInt(2)));
		spawnAtLocation(level, new ItemStack(Items.ENCHANTED_GOLDEN_APPLE));
	}

	@Override
	public boolean causeFallDamage(double fallDistance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public boolean canUsePortal(boolean allowPassengers) {
		return false;
	}

	@Override
	public void startSeenByPlayer(ServerPlayer player) {
		super.startSeenByPlayer(player);
		bossBar.addPlayer(player);
	}

	@Override
	public void stopSeenByPlayer(ServerPlayer player) {
		super.stopSeenByPlayer(player);
		bossBar.removePlayer(player);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("Enraged", enraged);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		enraged = input.getBooleanOr("Enraged", false);
		if (enraged) {
			bossBar.setColor(BossEvent.BossBarColor.RED);
		}
	}
}
