package de.militarymod.entity;

import de.militarymod.item.ModItems;
import de.militarymod.team.Team;
import de.militarymod.team.Teams;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The general of an enemy stronghold, the boss of the Militärwelt. He is a soldier with far more endurance who never leaves
 * his war room, and fights with three tricks, each announced: grenade volleys, a strike on a marked spot (get out of the
 * ring) and two waves of reinforcements. Below a third of his health he gets quicker and hits harder.
 */
public class GeneralEntity extends SoldierEntity {
	/** How far he moves from the middle of his war room. */
	public static final int POST_RADIUS = 14;
	private static final double HEALTH = 400.0;
	/** No single hit does more, so that no nuke or railgun ends the fight at once. */
	private static final float MOST_PER_HIT = 30.0F;
	private static final double BAR_RANGE = 40.0;
	/** Left alone for this long, he recovers. */
	private static final int REST_TICKS = 600;

	private String general = "";
	private String stronghold = "";
	/** 0 at the start, 1 once the first reinforcements were called, 2 once the second were and he fights in earnest. */
	private int phase;
	private int volleyCooldown = 80;
	private int strikeCooldown = 160;
	private int strikeTimer;
	private Vec3 strikeAt = Vec3.ZERO;
	private int lastHurt;
	private boolean fallen;
	private @Nullable ServerBossEvent bar;

	public GeneralEntity(EntityType<? extends GeneralEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createGeneralAttributes() {
		return createAttributes().add(Attributes.MAX_HEALTH, HEALTH);
	}

	/** Puts the general in command of a stronghold. */
	public void appoint(Team team, String general, String stronghold) {
		this.general = general;
		this.stronghold = stronghold;
		setup(team, Role.RIFLEMAN);
		outfit();
		this.setHealth((float) HEALTH);
	}

	/** What sets him apart from the rifleman he is underneath. */
	private void outfit() {
		this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEALTH);
		this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(phase >= 2 ? 0.32 : 0.25);
		this.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
		this.getAttribute(Attributes.FALL_DAMAGE_MULTIPLIER).setBaseValue(0.0);
		this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.SPECIAL_CARBINE));
	}

	public String general() {
		return general;
	}

	@Override
	protected void refreshName() {
		MutableComponent name = Component.translatable("entity.militarymod.general.named", general == null ? "" : general);
		Team team = team();
		this.setCustomName((team == null ? name : name.withStyle(team.formatting())).withStyle(ChatFormatting.BOLD));
	}

	@Override
	protected double fireRange() {
		return 40.0;
	}

	@Override
	protected float fireDamage() {
		return phase >= 2 ? 3.0F : 2.5F;
	}

	@Override
	protected int firePause() {
		return phase >= 2 ? 8 : 15;
	}

	@Override
	protected boolean holdsPost() {
		return true;
	}

	@Override
	public boolean canCommand(Player player) {
		return false;
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		return InteractionResult.PASS;
	}

	@Override
	public void stun(int ticks) {
		super.stun(ticks / 5);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			if (source.is(DamageTypeTags.IS_EXPLOSION)) {
				damage *= 0.35F;
			}
			damage = Math.min(damage * 0.8F, MOST_PER_HIT);
		}
		boolean hurt = super.hurtServer(level, source, damage);
		if (hurt) {
			lastHurt = this.tickCount;
		}
		return hurt;
	}

	// ------------------------------------------------------------------ the fight

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (!this.isAlive()) {
			return;
		}
		if (this.tickCount % 10 == 0) {
			updateBar(level);
		}
		float share = this.getHealth() / this.getMaxHealth();
		if (phase == 0 && share < 0.66F) {
			phase = 1;
			reinforce(level, Role.RIFLEMAN, Role.RIFLEMAN, Role.MEDIC);
		} else if (phase == 1 && share < 0.33F) {
			phase = 2;
			this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.32);
			reinforce(level, Role.COMMANDO, Role.GUNNER, Role.GUNNER);
		}
		if (this.tickCount - lastHurt > REST_TICKS && this.tickCount % 20 == 0 && this.getHealth() < this.getMaxHealth()) {
			this.heal(5.0F);
		}
		if (strikeTimer > 0) {
			strikeTick(level);
		}
		if (volleyCooldown > 0) {
			volleyCooldown--;
		}
		if (strikeCooldown > 0) {
			strikeCooldown--;
		}
		LivingEntity target = getTarget();
		if (target == null || isStunned() || !canSee(level, target)) {
			return;
		}
		double distance = this.distanceTo(target);
		if (phase >= 1 && strikeCooldown <= 0 && strikeTimer <= 0 && distance <= 40.0) {
			callStrike(level, target);
		} else if (volleyCooldown <= 0 && distance >= 6.0 && distance <= 30.0) {
			volley(level, target);
		}
	}

	private void updateBar(ServerLevel level) {
		if (bar == null) {
			bar = new ServerBossEvent(UUID.randomUUID(), Component.empty(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_6);
		}
		bar.setName(Component.translatable("message.militarymod.general_bar", general, stronghold));
		bar.setProgress(Math.clamp(this.getHealth() / this.getMaxHealth(), 0.0F, 1.0F));
		List<ServerPlayer> near = level.getPlayers(p -> p.isAlive() && !p.isSpectator() && p.distanceToSqr(this) <= BAR_RANGE * BAR_RANGE);
		for (ServerPlayer player : new ArrayList<>(bar.getPlayers())) {
			if (!near.contains(player)) {
				bar.removePlayer(player);
			}
		}
		near.forEach(bar::addPlayer);
	}

	/** Everybody around hears what the general shouts. */
	private void shout(ServerLevel level, String key) {
		Component message = Component.translatable(key, general).withStyle(ChatFormatting.RED);
		for (ServerPlayer player : level.getPlayers(p -> p.distanceToSqr(this) <= 48.0 * 48.0)) {
			player.sendOverlayMessage(message);
		}
	}

	private void volley(ServerLevel level, LivingEntity target) {
		volleyCooldown = phase >= 2 ? 140 : 220;
		shout(level, "message.militarymod.general_volley");
		level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.TRIPWIRE_CLICK_ON, SoundSource.HOSTILE, 2.0F, 0.8F);
		Vec3 from = this.getEyePosition();
		for (int i = 0; i < 3; i++) {
			Vec3 to = target.position().add((i - 1) * 2.5, 0.3, (this.random.nextDouble() - 0.5) * 3.0);
			GrenadeEntity grenade = new GrenadeEntity(level, this) {
				@Override
				protected void detonate(ServerLevel where) {
					blast(where, this.position().add(0, 0.2, 0), 3.5, 11.0F);
				}
			};
			grenade.setPos(from.x, from.y - 0.1, from.z);
			Vec3 way = to.subtract(from);
			double time = Math.max(8.0, way.horizontalDistance() / 0.8);
			grenade.setDeltaMovement(way.x / time, way.y / time + grenade.getGravity() * time * 0.5, way.z / time);
			level.addFreshEntity(grenade);
		}
	}

	private void callStrike(ServerLevel level, LivingEntity target) {
		strikeCooldown = phase >= 2 ? 200 : 300;
		strikeTimer = 50;
		strikeAt = target.position();
		shout(level, "message.militarymod.general_strike");
		level.playSound(null, strikeAt.x, strikeAt.y, strikeAt.z, SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.HOSTILE, 2.0F, 0.6F);
	}

	/** The ring warns for two and a half seconds, then it blows up. */
	private void strikeTick(ServerLevel level) {
		if (--strikeTimer > 0) {
			if (strikeTimer % 5 == 0) {
				for (int i = 0; i < 24; i++) {
					double a = Math.PI * 2.0 * i / 24;
					level.sendParticles(ParticleTypes.FLAME, strikeAt.x + Math.cos(a) * 4.0, strikeAt.y + 0.15,
						strikeAt.z + Math.sin(a) * 4.0, 1, 0.0, 0.0, 0.0, 0.0);
				}
				level.playSound(null, strikeAt.x, strikeAt.y, strikeAt.z, SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.HOSTILE,
					1.0F, 1.2F);
			}
			return;
		}
		blast(level, strikeAt.add(0, 0.4, 0), 4.5, 16.0F);
		for (int i = 0; i < 2; i++) {
			level.sendParticles(ParticleTypes.EXPLOSION, strikeAt.x + this.random.nextGaussian() * 2.0, strikeAt.y + 0.5,
				strikeAt.z + this.random.nextGaussian() * 2.0, 1, 0.0, 0.0, 0.0, 0.0);
		}
	}

	/**
	 * An explosion that breaks nothing and only hurts foes; walls and sandbags give cover from it. {@code damage} is what
	 * it does in the middle.
	 */
	private void blast(ServerLevel level, Vec3 at, double radius, float damage) {
		level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
		level.sendParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 20, 0.8, 0.4, 0.8, 0.04);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2.0F, 1.0F);
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(at, radius * 2, radius * 2, radius * 2),
			e -> isAirFoe(e) && !(e instanceof CivilianEntity))) {
			Vec3 middle = victim.position().add(0, victim.getBbHeight() * 0.5, 0);
			double distance = victim.position().distanceTo(at);
			if (distance > radius || level.clip(new ClipContext(at, middle, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this))
				.getType() != HitResult.Type.MISS) {
				continue;
			}
			victim.hurtServer(level, level.damageSources().explosion(this, this), damage * (float) (1.0 - distance / (radius + 1.5)));
		}
	}

	private void reinforce(ServerLevel level, Role... roles) {
		Team team = team();
		if (team == null) {
			return;
		}
		BlockPos home = anchor() != null ? anchor() : this.blockPosition();
		int[][] around = {{-7, 3}, {7, 3}, {0, 8}, {-7, -3}, {7, -3}};
		int spot = 0;
		for (Role role : roles) {
			BlockPos at = null;
			while (at == null && spot < around.length) {
				at = standableNear(home.offset(around[spot][0], 0, around[spot][1]), 1);
				spot++;
			}
			SoldierEntity soldier = ModEntities.SOLDIER.create(level, net.minecraft.world.entity.EntitySpawnReason.REINFORCEMENT);
			if (soldier == null) {
				continue;
			}
			BlockPos pos = at != null ? at : this.blockPosition();
			soldier.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, this.getYRot(), 0.0F);
			soldier.setup(team, role);
			soldier.setGarrison(true);
			soldier.orderGuard(home, POST_RADIUS);
			level.addFreshEntity(soldier);
			level.sendParticles(ParticleTypes.POOF, soldier.getX(), soldier.getY() + 1.0, soldier.getZ(), 12, 0.3, 0.6, 0.3, 0.02);
		}
		shout(level, "message.militarymod.general_reinforce");
		level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 3.0F, 1.0F);
	}

	// ------------------------------------------------------------------ the end

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (fallen || !(this.level() instanceof ServerLevel level)) {
			return;
		}
		fallen = true;
		if (bar != null) {
			bar.removeAllPlayers();
		}
		Entity killer = source.getEntity();
		Component by = killer != null ? killer.getDisplayName() : Component.translatable("message.militarymod.general_unknown");
		for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
			player.sendSystemMessage(Component.translatable("message.militarymod.general_fallen", general, stronghold, by)
				.withStyle(ChatFormatting.GOLD));
			if (player.level() == level && player.distanceToSqr(this) <= 128.0 * 128.0) {
				player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 60, 20));
				player.connection.send(new ClientboundSetSubtitleTextPacket(
					Component.translatable("message.militarymod.general_take_post").withStyle(ChatFormatting.GRAY)));
				player.connection.send(new ClientboundSetTitleTextPacket(
					Component.translatable("message.militarymod.general_defeated", general).withStyle(ChatFormatting.GOLD)));
				player.giveExperiencePoints(500);
			}
		}
		level.playSound(null, this.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.MASTER, 2.0F, 0.8F);
		spoils(level);
	}

	/** What he leaves behind: his medal and the best of his armoury. */
	private void spoils(ServerLevel level) {
		ItemStack medal = new ItemStack(ModItems.GENERAL_MEDAL);
		medal.set(DataComponents.LORE, new ItemLore(List.of(
			Component.translatable("item.militarymod.general_medal.lore", general, stronghold).withStyle(ChatFormatting.GOLD))));
		leave(level, medal);
		leave(level, new ItemStack(ModItems.RAILGUN));
		leave(level, new ItemStack(ModItems.RAILGUN_SLUG, 12));
		leave(level, new ItemStack(Items.DIAMOND, 10));
		leave(level, new ItemStack(Items.NETHERITE_SCRAP, 2));
		leave(level, new ItemStack(Items.GOLDEN_APPLE, 4));
		leave(level, new ItemStack(ModItems.STRIKE_TEAM_CALL));
		ItemStack[] elite = {new ItemStack(ModItems.SOLDIER_COMMANDO), new ItemStack(ModItems.SOLDIER_BREACHER),
			new ItemStack(ModItems.SOLDIER_HEAVY), new ItemStack(ModItems.SOLDIER_RAILGUNNER)};
		leave(level, elite[this.random.nextInt(elite.length)]);
	}

	/** Dropped so that it outlives the fight: no explosion and no timer takes it away. */
	private void leave(ServerLevel level, ItemStack stack) {
		ItemEntity item = this.spawnAtLocation(level, stack);
		if (item != null) {
			item.setPermanentlyInvulnerable(true);
			item.setUnlimitedLifetime();
		}
	}

	@Override
	public void remove(Entity.RemovalReason reason) {
		if (bar != null) {
			bar.removeAllPlayers();
		}
		super.remove(reason);
	}

	// ------------------------------------------------------------------ saving

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putString("General", general);
		output.putString("Stronghold", stronghold);
		output.putInt("Phase", phase);
		output.putFloat("GeneralHealth", this.getHealth());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		// the name and the phase first: setting up the soldier underneath asks for them
		general = input.getStringOr("General", "");
		stronghold = input.getStringOr("Stronghold", "");
		phase = input.getIntOr("Phase", 0);
		super.readAdditionalSaveData(input);
		outfit();
		this.setHealth(input.getFloatOr("GeneralHealth", (float) HEALTH));
	}
}
