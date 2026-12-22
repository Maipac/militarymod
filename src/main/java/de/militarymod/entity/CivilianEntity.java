package de.militarymod.entity;

import de.militarymod.world.CivilianTalk;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A civilian of the Militärwelt: strolls along the pavements near where it appeared, talks when asked, and runs from
 * gunfire, explosions, soldiers taking aim and monsters. Nobody's soldiers, tanks or turrets target civilians, because
 * they belong to no team. They are not saved; {@code CivilianSpawner} puts new ones around the players.
 */
public class CivilianEntity extends PathfinderMob {
	/** Skins {@code civilian_0} to {@code civilian_15} (see tools/gen_civilians.py); the last two are farmers. */
	public static final int SKINS = 16;
	public static final int FARMER_SKINS = 2;
	private static final double LEASH = 48.0;
	private static final String[] NAMES = {"Anna", "Ben", "Clara", "David", "Emma", "Felix", "Greta", "Hannah", "Jakob",
		"Laura", "Lukas", "Maria", "Noah", "Olivia", "Paula", "Simon", "Sophie", "Tom", "Vera", "Yusuf", "Mila", "Elias",
		"Nora", "Karim", "James", "Sarah", "Kevin", "Linda"};

	private static final EntityDataAccessor<Integer> DATA_SKIN = SynchedEntityData.defineId(CivilianEntity.class, EntityDataSerializers.INT);

	private @Nullable BlockPos home;
	private @Nullable Vec3 threat;
	private int panicTicks;
	private int cheerTicks;
	private long nextTalk;

	public CivilianEntity(EntityType<? extends CivilianEntity> type, Level level) {
		super(type, level);
		this.getNavigation().setCanOpenDoors(true);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return PathfinderMob.createMobAttributes()
			.add(Attributes.MAX_HEALTH, 20.0)
			.add(Attributes.MOVEMENT_SPEED, 0.25)
			.add(Attributes.FOLLOW_RANGE, 24.0);
	}

	/** Ground a civilian likes to walk on: pavements, squares and lawns, not the asphalt. */
	public static boolean pavement(BlockState state) {
		return state.is(Blocks.SMOOTH_STONE) || state.is(Blocks.STONE_BRICKS) || state.is(Blocks.POLISHED_ANDESITE)
			|| state.is(Blocks.ANDESITE) || state.is(Blocks.COBBLESTONE) || state.is(Blocks.GRASS_BLOCK)
			|| state.is(Blocks.DIRT_PATH) || state.is(Blocks.GRAVEL) || state.is(Blocks.POLISHED_DIORITE);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_SKIN, 0);
	}

	public int skin() {
		return Math.floorMod(entityData.get(DATA_SKIN), SKINS);
	}

	/** Called once by the spawner. */
	public void settle(int skin, BlockPos at) {
		entityData.set(DATA_SKIN, skin);
		home = at.immutable();
	}

	public boolean panicking() {
		return panicTicks > 0;
	}

	/** Something dangerous happened at {@code from}: run the other way. */
	public void panic(Vec3 from) {
		threat = from;
		panicTicks = 100 + random.nextInt(60);
		cheerTicks = 0;
	}

	/** The city has just been liberated. */
	public void cheer() {
		if (panicTicks == 0) {
			cheerTicks = 120 + random.nextInt(60);
		}
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(1, new OpenDoorGoal(this, true));
		this.goalSelector.addGoal(2, new FleeGoal());
		this.goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 5.0F));
		this.goalSelector.addGoal(4, new StrollGoal());
		this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, CivilianEntity.class, 6.0F));
		this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (panicTicks > 0) {
			panicTicks--;
		}
		if (cheerTicks > 0 && --cheerTicks % 20 == 0) {
			getJumpControl().jump();
			level.sendParticles(ParticleTypes.HEART, getX(), getY() + 2.2, getZ(), 2, 0.3, 0.1, 0.3, 0.0);
		}
		if ((tickCount + getId()) % 10 == 0) {
			Vec3 danger = danger(level);
			if (danger != null) {
				panic(danger);
			}
		}
	}

	private @Nullable Vec3 danger(ServerLevel level) {
		Vec3 noise = Alarm.heard(level, position());
		if (noise != null) {
			return noise;
		}
		AABB near = getBoundingBox().inflate(20.0, 8.0, 20.0);
		for (SoldierEntity soldier : level.getEntitiesOfClass(SoldierEntity.class, near, s -> s.isAlive() && s.aiming())) {
			return soldier.position();
		}
		for (ExplosiveProjectile shell : level.getEntitiesOfClass(ExplosiveProjectile.class, near)) {
			return shell.position();
		}
		for (Monster monster : level.getEntitiesOfClass(Monster.class, getBoundingBox().inflate(9.0, 4.0, 9.0), Entity::isAlive)) {
			return monster.position();
		}
		return null;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		boolean hurt = super.hurtServer(level, source, damage);
		if (hurt) {
			Entity attacker = source.getEntity();
			Vec3 from = source.getSourcePosition();
			panic(attacker != null ? attacker.position() : from != null ? from : position());
		}
		return hurt;
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND || !player.getItemInHand(hand).isEmpty()) {
			return super.mobInteract(player, hand);
		}
		if (level() instanceof ServerLevel level && player instanceof ServerPlayer listener && level.getGameTime() >= nextTalk) {
			nextTalk = level.getGameTime() + 30;
			getLookControl().setLookAt(player, 30.0F, 30.0F);
			getNavigation().stop();
			String name = NAMES[Math.floorMod(getUUID().hashCode(), NAMES.length)];
			Component line = panicking() ? Component.translatable("civilian.militarymod.scared")
				: CivilianTalk.line(level, blockPosition(), random);
			listener.sendSystemMessage(Component.translatable("civilian.militarymod.says", name, line));
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public boolean removeWhenFarAway(double distanceSquared) {
		return false; // the spawner decides when a civilian goes home
	}

	/** Runs away from the last threat, again and again until calm. */
	private final class FleeGoal extends Goal {
		FleeGoal() {
			setFlags(EnumSet.of(Flag.MOVE));
		}

		@Override
		public boolean canUse() {
			return panicTicks > 0 && threat != null;
		}

		@Override
		public void start() {
			run();
		}

		@Override
		public void tick() {
			if (getNavigation().isDone()) {
				run();
			}
		}

		@Override
		public void stop() {
			getNavigation().stop();
		}

		private void run() {
			Vec3 to = DefaultRandomPos.getPosAway(CivilianEntity.this, 16, 6, threat);
			if (to != null) {
				getNavigation().moveTo(to.x, to.y, to.z, 1.5);
			}
		}
	}

	/** A walk to somewhere nearby, preferably along the pavement and never too far from home. */
	private final class StrollGoal extends Goal {
		private @Nullable Vec3 to;

		StrollGoal() {
			setFlags(EnumSet.of(Flag.MOVE));
		}

		@Override
		public boolean canUse() {
			if (panicTicks > 0 || cheerTicks > 0 || random.nextInt(reducedTickDelay(60)) != 0) {
				return false;
			}
			to = null;
			if (home != null && !home.closerToCenterThan(position(), LEASH)) {
				to = DefaultRandomPos.getPosTowards(CivilianEntity.this, 16, 4, Vec3.atBottomCenterOf(home), Math.PI / 2.0);
			}
			for (int i = 0; to == null && i < 8; i++) {
				Vec3 spot = DefaultRandomPos.getPos(CivilianEntity.this, 18, 3);
				if (spot != null && pavement(level().getBlockState(BlockPos.containing(spot).below()))) {
					to = spot;
				}
			}
			return to != null;
		}

		@Override
		public boolean canContinueToUse() {
			return panicTicks == 0 && !getNavigation().isDone();
		}

		@Override
		public void start() {
			getNavigation().moveTo(to.x, to.y, to.z, 0.85);
		}

		@Override
		public void stop() {
			getNavigation().stop();
		}
	}
}
