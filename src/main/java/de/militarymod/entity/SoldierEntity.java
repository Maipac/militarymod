package de.militarymod.entity;

import de.militarymod.Hits;
import de.militarymod.ModDamageTypes;
import de.militarymod.item.ModItems;
import de.militarymod.repair.Repairs;
import de.militarymod.team.Team;
import de.militarymod.team.Teams;
import de.militarymod.unit.Units;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * NPC soldier. Fights for one of the four teams: foes are every monster and every entity (soldier, player, manned
 * vehicle) of another team. The soldier carries out one order at a time: follow its owner, patrol a route, guard
 * a position or storm an objective. Weapons are simple hit-scan guns with a built-in magazine.
 *
 * <p>The special forces roles ({@link Role#elite}) are tougher, faster and carry their own tricks (see {@link SpecialOps}):
 * after storming an objective they clear it and then dig in and hold it on their own.
 */
public class SoldierEntity extends PathfinderMob {
	/** What the soldier is currently told to do. */
	public enum Order implements StringRepresentable {
		IDLE("idle"), FOLLOW("follow"), PATROL("patrol"), GUARD("guard"), ASSAULT("assault"), DEFEND("defend");

		private final String name;

		Order(String name) {
			this.name = name;
		}

		@Override
		public String getSerializedName() {
			return name;
		}

		public static Order byName(String name) {
			for (Order o : values()) {
				if (o.name.equals(name)) {
					return o;
				}
			}
			return IDLE;
		}

		public Component displayName() {
			return Component.translatable("order.militarymod." + name);
		}
	}

	/** Soldier specialities. Each carries its own weapon and fire pattern. */
	public enum Role implements StringRepresentable {
		/** Standard rifleman: three-round bursts. */
		RIFLEMAN("rifleman", 24.0, 3.5F, 3, 3, 14, 40.0, 2.2, () -> ModItems.ASSAULT_RIFLE, 1.4F),
		/** Machine gunner: long, inaccurate bursts, lots of suppression. */
		GUNNER("gunner", 28.0, 2.6F, 8, 2, 22, 32.0, 3.8, () -> ModItems.SMG, 1.6F),
		/** Sniper: one precise heavy shot at long range, slow to reload. */
		SNIPER("sniper", 18.0, 13.0F, 1, 1, 55, 72.0, 0.35, () -> ModItems.SNIPER_RIFLE, 0.7F),
		/** Medic: weak pistol, but patches up wounded team mates. */
		MEDIC("medic", 24.0, 2.8F, 1, 1, 16, 26.0, 2.5, () -> ModItems.PISTOL, 1.9F),
		// --- special forces: armour is the share of the damage that still gets through, speed the walking speed
		/** Elite rifleman: suppressed carbine, accurate at long range, grenade launcher under the barrel. */
		COMMANDO("commando", 31.0, 3.85F, 3, 2, 9, 56.0, 1.2, () -> ModItems.SPECIAL_CARBINE, 1.8F, 0.65F, 0.31, 1),
		/** Breacher: shield and shotgun, throws flashbangs and blows open whatever is in the way. */
		BREACHER("breacher", 42.0, 1.82F, 1, 1, 13, 22.0, 5.0, () -> ModItems.SHOTGUN, 0.8F, 0.6F, 0.30, 7),
		/** Heavy: armoured, slow, a minigun that pins everything down. */
		HEAVY("heavy", 63.0, 1.68F, 30, 1, 16, 44.0, 3.0, () -> ModItems.MINIGUN, 1.9F, 0.5F, 0.23, 1),
		/** Railgun gunner: one shot goes through a whole line of foes and cracks armour. */
		RAILGUNNER("railgunner", 28.0, 25.2F, 1, 1, 55, 80.0, 0.1, () -> ModItems.RAILGUN, 0.6F, 0.7F, 0.28, 1);

		private final String name;
		public final double health;
		public final float damage;
		/** Shots per burst, ticks between shots in a burst, ticks of pause after a burst. */
		public final int burst;
		public final int interval;
		public final int pause;
		public final double range;
		/** Spread of the shots in degrees. */
		public final double spread;
		private final Supplier<Item> weapon;
		public final float pitch;
		/** Member of the special forces. */
		public final boolean elite;
		public final float armor;
		public final double speed;
		/** Bullets per shot. */
		public final int pellets;

		Role(String name, double health, float damage, int burst, int interval, int pause, double range, double spread, Supplier<Item> weapon, float pitch) {
			this(name, health, damage, burst, interval, pause, range, spread, weapon, pitch, false, 1.0F, 0.27, 1);
		}

		Role(String name, double health, float damage, int burst, int interval, int pause, double range, double spread, Supplier<Item> weapon, float pitch,
				float armor, double speed, int pellets) {
			this(name, health, damage, burst, interval, pause, range, spread, weapon, pitch, true, armor, speed, pellets);
		}

		Role(String name, double health, float damage, int burst, int interval, int pause, double range, double spread, Supplier<Item> weapon, float pitch,
				boolean elite, float armor, double speed, int pellets) {
			this.elite = elite;
			this.armor = armor;
			this.speed = speed;
			this.pellets = pellets;
			this.name = name;
			this.health = health;
			this.damage = damage;
			this.burst = burst;
			this.interval = interval;
			this.pause = pause;
			this.range = range;
			this.spread = spread;
			this.weapon = weapon;
			this.pitch = pitch;
		}

		@Override
		public String getSerializedName() {
			return name;
		}

		public Item weapon() {
			return weapon.get();
		}

		public Item spawnItem() {
			return switch (this) {
				case RIFLEMAN -> ModItems.SOLDIER_RIFLEMAN;
				case GUNNER -> ModItems.SOLDIER_GUNNER;
				case SNIPER -> ModItems.SOLDIER_SNIPER;
				case MEDIC -> ModItems.SOLDIER_MEDIC;
				case COMMANDO -> ModItems.SOLDIER_COMMANDO;
				case BREACHER -> ModItems.SOLDIER_BREACHER;
				case HEAVY -> ModItems.SOLDIER_HEAVY;
				case RAILGUNNER -> ModItems.SOLDIER_RAILGUNNER;
			};
		}

		public static Role byName(String name) {
			for (Role r : values()) {
				if (r.name.equals(name)) {
					return r;
				}
			}
			return RIFLEMAN;
		}
	}

	public static final int MAX_ROUTE = 8;
	public static final int DEFAULT_GUARD_RADIUS = 12;
	/** Soldiers follow their owner at this distance and run to catch up beyond it. */
	private static final double FOLLOW_NEAR = 6.0;
	private static final double FOLLOW_TELEPORT = 48.0;
	private static final double ASSAULT_ARRIVED = 6.0;
	/** How far ahead a soldier on a long march plans his way. */
	private static final double MARCH_STRETCH = 24.0;
	/** A march plans its way again after this many ticks: finding a path is expensive. */
	private static final int MARCH_PLAN = 30;
	private static final int HEAL_COOLDOWN = 50;
	private static final int PATROL_STUCK_TICKS = 60;

	private static final EntityDataAccessor<Integer> DATA_TEAM = SynchedEntityData.defineId(SoldierEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_ROLE = SynchedEntityData.defineId(SoldierEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_AIMING = SynchedEntityData.defineId(SoldierEntity.class, EntityDataSerializers.BOOLEAN);

	private @Nullable UUID owner;
	private Order order = Order.IDLE;
	private final List<BlockPos> route = new ArrayList<>();
	private int routeIndex;
	private @Nullable BlockPos anchor;
	/** Following as the driver of a vehicle: the vehicle ahead in the column (null: straight behind the owner). */
	private @Nullable UUID convoyAhead;
	/** Following as the driver of an escort: stays with {@link #convoyAhead} even when nobody is aboard it. */
	private boolean escorting;
	/** The named unit this soldier belongs to (see {@link Units}), and its name for the name tag. */
	private @Nullable UUID unit;
	private String unitName = "";
	private int radius = DEFAULT_GUARD_RADIUS;
	/** Defending: the middle and the size of the area (the own post in it is {@link #anchor}). */
	private @Nullable BlockPos defendCenter;
	private int defendRadius;
	private @Nullable UUID focus;
	/** Garrison of a world-generated outpost: also fights players without a team (only its own team is spared). */
	private boolean garrison;
	/** Member of a roaming enemy patrol (see {@link PatrolSpawner}): the patrol shares one seed so that it waits and walks together. */
	private boolean patrol;
	private long squad;

	private int targetTimer;
	private int shootCooldown;
	private int burstLeft;
	private int healCooldown;
	private int patrolWait;
	/** Walking to a waypoint without getting anywhere (cliff, pit, tree): give up on that waypoint. */
	private int patrolStuckTimer = PATROL_STUCK_TICKS;
	private Vec3 patrolStuckPos = Vec3.ZERO;
	private int repathTimer;
	private int lookTimer;
	private int revengeId = -1;
	private long revengeUntil;
	private Vec3 lastGoal = Vec3.ZERO;
	/** Special forces: the spot of this soldier while holding a position (null: the post itself). */
	private @Nullable BlockPos post;
	/** Special forces on an assault: the objective has been reached, now the area is being cleared. */
	private boolean onSite;
	private int clearTimer;
	/** A march on foot: where to, and when the next stretch is due. */
	private Vec3 marchGoal = Vec3.ZERO;
	private int marchTimer;
	/** Finds the way around walls and buildings. */
	private final Walker walker = new Walker(this);
	/** Blinded by a flashbang: neither walks nor shoots. */
	private int stunTicks;
	private int hurtCooldown;
	final SpecialOps.State special = new SpecialOps.State();

	public SoldierEntity(EntityType<? extends SoldierEntity> type, Level level) {
		super(type, level);
		this.setPersistenceRequired();
		this.getNavigation().setCanOpenDoors(true);
		this.targetTimer = this.random.nextInt(10);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return PathfinderMob.createMobAttributes()
			.add(Attributes.MAX_HEALTH, 24.0)
			.add(Attributes.MOVEMENT_SPEED, 0.27)
			.add(Attributes.FOLLOW_RANGE, 48.0)
			.add(Attributes.STEP_HEIGHT, 1.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_TEAM, Team.RED.ordinal());
		builder.define(DATA_ROLE, Role.RIFLEMAN.ordinal());
		builder.define(DATA_AIMING, false);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(1, new OpenDoorGoal(this, true));
		this.goalSelector.addGoal(2, new BrainGoal());
	}

	// ------------------------------------------------------------------ accessors

	public @Nullable Team team() {
		return Team.byIndex(this.entityData.get(DATA_TEAM));
	}

	public Role role() {
		Role[] roles = Role.values();
		return roles[Mth.clamp(this.entityData.get(DATA_ROLE), 0, roles.length - 1)];
	}

	public boolean aiming() {
		return this.entityData.get(DATA_AIMING);
	}

	public Order order() {
		return order;
	}

	public @Nullable UUID owner() {
		return owner;
	}

	public void setOwner(@Nullable UUID owner) {
		this.owner = owner;
	}

	/** The owner, creative players, and (for soldiers without an owner) the soldier's own team may give orders. */
	public boolean canCommand(Player player) {
		if (player.isCreative()) {
			return true;
		}
		return owner != null ? owner.equals(player.getUUID()) : Teams.isFriend(team(), player);
	}

	public List<BlockPos> route() {
		return route;
	}

	public boolean isGarrison() {
		return garrison;
	}

	/** Where a guard or an assault is headed (null without such an order). */
	public @Nullable BlockPos anchor() {
		return anchor;
	}

	/** The creature an assault is aimed at, if one was picked. */
	public @Nullable UUID focus() {
		return focus;
	}

	/** The waypoint a patrol heads for now. */
	public @Nullable BlockPos currentWaypoint() {
		return route.isEmpty() ? null : route.get(routeIndex % route.size());
	}

	public void nextWaypoint() {
		if (!route.isEmpty()) {
			routeIndex = (routeIndex + 1) % route.size();
		}
	}

	/** The owner, if they are online in this world. */
	public @Nullable Player ownerPlayer() {
		return owner != null && this.level() instanceof ServerLevel level ? level.getPlayerByUUID(owner) : null;
	}

	/** True while the soldier sits at the controls of an aircraft: the aircraft's autopilot does the thinking (see AirPilot). */
	public boolean isPilot() {
		return this.getVehicle() instanceof FighterJetEntity jet && jet.aiPilot() == this;
	}

	public void setGarrison(boolean garrison) {
		this.garrison = garrison;
	}

	public boolean isPatrol() {
		return patrol;
	}

	/** Makes the soldier a member of a roaming patrol: it vanishes when no player is near. */
	public void setPatrol(long squad) {
		this.patrol = true;
		this.squad = squad;
	}

	/** Sets team and role, equips the weapon and renames the soldier after them. */
	public void setup(Team team, Role role) {
		this.entityData.set(DATA_TEAM, team.ordinal());
		this.entityData.set(DATA_ROLE, role.ordinal());
		this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(role.health);
		this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(role.speed);
		// special forces jump from anywhere, and the armoured ones are hard to shove around
		this.getAttribute(Attributes.FALL_DAMAGE_MULTIPLIER).setBaseValue(role.elite ? 0.0 : 1.0);
		this.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(role == Role.HEAVY ? 0.8 : role == Role.BREACHER ? 0.5 : 0.0);
		this.setHealth((float) role.health);
		this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(role.weapon()));
		this.setItemSlot(EquipmentSlot.OFFHAND, role == Role.BREACHER ? new ItemStack(ModItems.RIOT_SHIELD) : ItemStack.EMPTY);
		refreshName();
	}

	/** Changes the side of a soldier that is already in the field: keeps role, health and weapon, renames it in the new colour. */
	public void changeTeam(Team team) {
		this.entityData.set(DATA_TEAM, team.ordinal());
		refreshName();
		// whoever it was fighting is no longer a foe
		this.setTarget(null);
	}

	/** Named after the role in the team's colour, followed by the unit's name. */
	protected void refreshName() {
		MutableComponent name = Component.translatable("entity.militarymod.soldier." + role().getSerializedName());
		if (!unitName.isEmpty()) {
			name.append(Component.literal(" · " + unitName));
		}
		Team t = team();
		this.setCustomName(t == null ? name : name.withStyle(t.formatting()));
	}

	public @Nullable UUID unit() {
		return unit;
	}

	/** Makes the soldier a member of a unit ({@code null}: of none). */
	public void setUnit(@Nullable UUID unit, String name) {
		if (java.util.Objects.equals(this.unit, unit) && unitName.equals(name)) {
			return;
		}
		this.unit = unit;
		this.unitName = name;
		refreshName();
	}

	public boolean escorting() {
		return escorting && order == Order.FOLLOW;
	}

	@Override
	public void die(DamageSource source) {
		Units.fallen(this);
		super.die(source);
	}

	@Override
	public void remove(Entity.RemovalReason reason) {
		if (reason == Entity.RemovalReason.DISCARDED && !this.level().isClientSide()) {
			Units.gone(this);
		}
		super.remove(reason);
	}

	// ------------------------------------------------------------------ what the role allows; a general has his own

	/** How far this soldier shoots. */
	protected double fireRange() {
		return role().range;
	}

	/** What one bullet does. */
	protected float fireDamage() {
		return role().damage;
	}

	/** Ticks of pause after a burst. */
	protected int firePause() {
		return role().pause;
	}

	/** Whether a guard stays at its post instead of running after a foe. */
	protected boolean holdsPost() {
		return role().elite;
	}

	// ------------------------------------------------------------------ orders

	public void orderIdle() {
		this.order = Order.IDLE;
		this.post = null;
		this.getNavigation().stop();
	}

	public void orderFollow() {
		orderFollow(null);
	}

	/** Follow the owner; a driver keeps behind the vehicle {@code ahead} in the column instead. */
	public void orderFollow(@Nullable UUID ahead) {
		this.order = Order.FOLLOW;
		this.convoyAhead = ahead;
		this.escorting = false;
		this.post = null;
		this.focus = null;
	}

	/** Stay with the vehicle {@code escorted}, wherever it goes and whether or not anyone is aboard it. */
	public void orderEscort(UUID escorted) {
		orderFollow(escorted);
		this.escorting = true;
	}

	public @Nullable UUID convoyAhead() {
		return convoyAhead;
	}

	public void orderPatrol(List<BlockPos> points) {
		this.order = Order.PATROL;
		this.route.clear();
		this.route.addAll(points.subList(0, Math.min(points.size(), MAX_ROUTE)));
		this.routeIndex = 0;
		this.patrolWait = 0;
		this.focus = null;
	}

	public void orderGuard(BlockPos point, int radius) {
		this.order = Order.GUARD;
		this.anchor = point;
		this.radius = Mth.clamp(radius, 4, 32);
		this.focus = null;
		// special forces do not crowd the post: each one takes a spot of its own around it
		this.post = role().elite ? SpecialOps.holdingSpot(this, point) : null;
	}

	/** Hold {@code ownPost} and drive off whoever comes into the area of {@code area} blocks around {@code center}. */
	public void orderDefend(BlockPos ownPost, BlockPos center, int area) {
		this.order = Order.DEFEND;
		this.anchor = ownPost;
		this.defendCenter = center;
		this.defendRadius = area;
		this.radius = 6;
		this.focus = null;
		this.post = null;
		this.getNavigation().stop();
	}

	public @Nullable BlockPos defendCenter() {
		return defendCenter;
	}

	public int defendRadius() {
		return defendRadius;
	}

	/** Whether {@code e} has got into the area this soldier defends. */
	public boolean inDefendedArea(Entity e) {
		if (defendCenter == null) {
			return false;
		}
		double dx = e.getX() - (defendCenter.getX() + 0.5);
		double dz = e.getZ() - (defendCenter.getZ() + 0.5);
		return dx * dx + dz * dz <= (double) defendRadius * defendRadius;
	}

	/** Storm {@code objective}; with {@code focusTarget} the soldier goes after that creature first. */
	public void orderAssault(BlockPos objective, @Nullable Entity focusTarget) {
		this.order = Order.ASSAULT;
		this.anchor = objective;
		this.radius = 14;
		this.focus = focusTarget == null ? null : focusTarget.getUUID();
		this.post = null;
		this.onSite = false;
		this.clearTimer = 0;
	}

	/** Straight to a spot next to {@code foe} that is standable: up a tower or into a building on an assault. */
	public void stormTo(BlockPos foe) {
		for (Direction side : Direction.Plane.HORIZONTAL) {
			BlockPos spot = standableNear(foe.relative(side, 2), 1);
			if (spot != null) {
				this.teleportTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
				this.getNavigation().stop();
				this.level().playSound(null, spot, SoundEvents.LADDER_STEP, SoundSource.NEUTRAL, 1.0F, 1.0F);
				return;
			}
		}
	}

	/** Blinded and deafened for a while (a flashbang). Special forces shake it off quickly. */
	public void stun(int ticks) {
		this.stunTicks = Math.max(this.stunTicks, role().elite ? ticks / 4 : ticks);
		this.getNavigation().stop();
		this.entityData.set(DATA_AIMING, false);
		this.burstLeft = 0;
	}

	public boolean isStunned() {
		return stunTicks > 0;
	}

	// ------------------------------------------------------------------ friend or foe

	private boolean isFriend(@Nullable Entity e) {
		return e != null && (e == this || Teams.isFriend(team(), e));
	}

	/**
	 * For aircrew: is {@code e} somebody to shoot at from the air? Like the ground troops they fight every other team (and, on a
	 * garrison, every player without a team), but they leave ordinary monsters to the infantry.
	 */
	public boolean isAirFoe(LivingEntity e) {
		if (e == this || !e.isAlive() || e.isRemoved() || e.isSpectator() || e.isInvisible() || e instanceof Enemy) {
			return false;
		}
		if (e instanceof Player p && (p.isCreative() || p.isSpectator())) {
			return false;
		}
		if (isFriend(e)) {
			return false;
		}
		return Teams.isFoe(team(), e) || garrison && e instanceof Player;
	}

	/** Whether {@code e} is on the same side (for the pilot: do not shoot or bomb near them). */
	public boolean isFriendly(@Nullable Entity e) {
		return isFriend(e);
	}

	boolean validTarget(LivingEntity e) {
		if (e == this || !e.isAlive() || e.isRemoved() || e.isSpectator() || e.isInvisible()) {
			return false;
		}
		if (e instanceof Player p && (p.isCreative() || p.isSpectator())) {
			return false;
		}
		if (isFriend(e)) {
			return false;
		}
		if (!Teams.isFoe(team(), e) && !(garrison && e instanceof Player)
			&& !(e.getId() == revengeId && this.level().getGameTime() < revengeUntil)) {
			return false;
		}
		return withinLeash(e);
	}

	/** A guard stays near its post, a follower near its owner: foes further away are none of their business. */
	private boolean withinLeash(LivingEntity e) {
		return switch (order) {
			case GUARD -> anchor == null || e.distanceToSqr(Vec3.atCenterOf(anchor))
				<= Mth.square(role().elite ? Math.max(role().range, radius + 12.0) : radius + 12.0);
			case FOLLOW -> {
				Player o = ownerPlayer();
				yield o == null || e.distanceToSqr(o) <= Mth.square(32.0);
			}
			case DEFEND -> inDefendedArea(e) || e.distanceToSqr(this) <= Mth.square(16.0);
			default -> true;
		};
	}

	boolean canSee(ServerLevel level, LivingEntity target) {
		return level.clip(new ClipContext(this.getEyePosition(), aimPoint(target), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this))
			.getType() == HitResult.Type.MISS && !SmokeScreens.obscures(level, this.getEyePosition(), aimPoint(target));
	}

	private static Vec3 aimPoint(LivingEntity e) {
		return e.position().add(0, e.getBbHeight() * 0.6, 0);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		Entity attacker = source.getEntity();
		if (attacker != null && attacker != this && isFriend(attacker)) {
			return false; // no friendly fire
		}
		if (role().elite && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			damage = SpecialOps.armored(this, level, source, damage);
		}
		boolean hurt = super.hurtServer(level, source, damage);
		if (hurt) {
			hurtCooldown = 100;
		}
		if (hurt && attacker instanceof LivingEntity living) {
			provoke(level, living);
		}
		return hurt;
	}

	/** Someone hit the soldier (or the vehicle it rides in): answer with fire. */
	public void provoke(ServerLevel level, LivingEntity attacker) {
		if (attacker != this && !isFriend(attacker) && !(attacker instanceof Player p && (p.isCreative() || p.isSpectator()))) {
			revengeId = attacker.getId();
			revengeUntil = level.getGameTime() + 200;
			if (getTarget() == null) {
				setTarget(attacker);
			}
		}
	}

	// ------------------------------------------------------------------ brain

	private final class BrainGoal extends Goal {
		BrainGoal() {
			this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			// a pilot does not walk or shoot a rifle: the aircraft flies itself
			return !isPilot();
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			if (SoldierEntity.this.level() instanceof ServerLevel level) {
				think(level);
			}
		}
	}

	private void think(ServerLevel level) {
		if (patrol && this.tickCount % 100 == 0 && level.getNearestPlayer(this, PatrolSpawner.DESPAWN_DISTANCE) == null) {
			this.discard(); // nobody is around to see this patrol any more
			return;
		}
		if (unit != null && this.tickCount % 100 == 7) {
			Units.check(this); // the unit may have changed while this soldier was away
		}
		if (hurtCooldown > 0) {
			hurtCooldown--;
		} else if (role().elite && this.tickCount % 20 == 0 && this.getHealth() < this.getMaxHealth()) {
			this.heal(1.4F); // out of the firing line they patch themselves up
		}
		if (this.tickCount % 40 == 13) {
			walker.forgetIfUnused();
		}
		if (stunTicks > 0) {
			stunTicks--;
			return;
		}
		if (--targetTimer <= 0) {
			targetTimer = 8 + this.random.nextInt(5);
			acquireTarget(level);
		}
		if (shootCooldown > 0) {
			shootCooldown--;
		}
		if (healCooldown > 0) {
			healCooldown--;
		}
		if (repathTimer > 0) {
			repathTimer--;
		}
		LivingEntity target = getTarget();
		if (target != null && !validTarget(target)) {
			setTarget(null);
			target = null;
		}
		if (target != null) {
			patrolStuckTimer = PATROL_STUCK_TICKS;
			patrolStuckPos = this.position();
		}
		boolean seen = target != null && canSee(level, target);
		boolean aiming = target != null && seen;
		if (aiming != this.entityData.get(DATA_AIMING)) {
			this.entityData.set(DATA_AIMING, aiming);
		}
		if (target != null) {
			this.getLookControl().setLookAt(target, 40.0F, 40.0F);
		}

		if (this.isPassenger()) {
			// rides along: only shoots (the vehicle drives and turns towards the foe)
			if (target != null && seen) {
				tryShoot(level, target, false);
			}
			return;
		}

		if (role() == Role.MEDIC && (target == null || !seen) && medicTick(level)) {
			return;
		}

		if (role().elite) {
			SpecialOps.abilities(this, level, target, seen);
		}

		boolean moving = false;
		if (order == Order.ASSAULT && anchor != null && !onSite && !arrived(anchor)) {
			// storm ahead, shooting on the move
			march(Vec3.atBottomCenterOf(anchor), role().elite ? 1.35 : 1.25);
			if (role().elite) {
				SpecialOps.pushThrough(this, level, anchor);
			}
			moving = true;
		} else if (order == Order.ASSAULT && anchor != null && role().elite
				&& (target == null || !seen || this.distanceTo(target) > role().range * 0.85)) {
			// on the objective: clearing it comes before chasing someone who is out of range
			onSite = true;
			moving = clearSite(level);
		} else if (target != null) {
			moving = combatMove(target, seen);
		} else {
			moving = orderMove(level);
		}

		if (target != null && seen) {
			tryShoot(level, target, moving);
		}
	}

	/** Special forces count as there when they stand below or above an objective they cannot climb to (a roof, a ledge). */
	private boolean arrived(BlockPos objective) {
		Vec3 c = Vec3.atBottomCenterOf(objective);
		if (c.distanceTo(this.position()) <= ASSAULT_ARRIVED) {
			return true;
		}
		return role().elite && c.subtract(this.position()).horizontalDistance() <= ASSAULT_ARRIVED && this.getNavigation().isDone();
	}

	/**
	 * Special forces on the objective: hunt down whoever is still hiding around it; once nothing is left, dig in and hold
	 * it. Returns whether the soldier is walking.
	 */
	private boolean clearSite(ServerLevel level) {
		BlockPos objective = anchor;
		LivingEntity hidden = SpecialOps.nearestHidden(this, level, objective);
		if (hidden != null) {
			clearTimer = 0;
			goTo(hidden.position(), 1.2);
			SpecialOps.pushThrough(this, level, hidden.blockPosition());
			return true;
		}
		if (++clearTimer > 100) {
			orderGuard(objective, DEFAULT_GUARD_RADIUS);
			SpecialOps.reportSecured(this, level, objective);
		}
		return orderMove(level);
	}

	/** Moves according to the order when there is nothing to shoot at. Returns whether the soldier is walking. */
	private boolean orderMove(ServerLevel level) {
		switch (order) {
			case FOLLOW -> {
				Player o = ownerPlayer();
				if (o == null || o.level() != level || o.isSpectator()) {
					return false;
				}
				double d = this.distanceTo(o);
				if (d > FOLLOW_TELEPORT && o.onGround() && !o.isPassenger()) {
					this.teleportTo(o.getX() + this.random.nextInt(3) - 1, o.getY(), o.getZ() + this.random.nextInt(3) - 1);
					this.getNavigation().stop();
					return false;
				}
				if (d > FOLLOW_NEAR) {
					goTo(o.position(), d > 16 ? 1.3 : 1.1);
					return true;
				}
				this.getNavigation().stop();
				return false;
			}
			case PATROL -> {
				if (route.isEmpty()) {
					return false;
				}
				BlockPos wp = route.get(routeIndex % route.size());
				Vec3 c = Vec3.atBottomCenterOf(wp);
				double dx = c.x - this.getX();
				double dz = c.z - this.getZ();
				double reached = patrol ? 3.5 : 2.5;
				if (dx * dx + dz * dz < reached * reached && Math.abs(c.y - this.getY()) < 3.0) {
					this.getNavigation().stop();
					patrolStuckTimer = PATROL_STUCK_TICKS;
					patrolStuckPos = this.position();
					if (route.size() > 1) {
						if (patrolWait <= 0) {
							// a patrol stops for a moment, all of it for the same time
							patrolWait = patrol ? 20 + (int) Math.floorMod(squad + routeIndex * 31L, 25L) : 50 + this.random.nextInt(30);
						} else if (--patrolWait <= 0) {
							routeIndex = (routeIndex + 1) % route.size();
						}
					}
					lookAround(level);
					return false;
				}
				goTo(c, 0.9);
				if (--patrolStuckTimer <= 0) {
					patrolStuckTimer = PATROL_STUCK_TICKS;
					if (route.size() > 1 && this.position().distanceToSqr(patrolStuckPos) < 2.25) {
						routeIndex = (routeIndex + 1) % route.size(); // cannot get there: try the next waypoint
						this.getNavigation().stop();
					}
					patrolStuckPos = this.position();
				}
				return true;
			}
			case GUARD, ASSAULT -> {
				if (anchor == null) {
					return false;
				}
				boolean spot = post != null && order == Order.GUARD;
				Vec3 c = Vec3.atBottomCenterOf(spot ? post : anchor);
				double dx = c.x - this.getX();
				double dz = c.z - this.getZ();
				if (dx * dx + dz * dz > Mth.square(spot ? 1.5 : radius * 0.6)) {
					march(c, 1.0);
					return true;
				}
				this.getNavigation().stop();
				lookAround(level);
				return false;
			}
			case DEFEND -> {
				if (anchor == null) {
					return false;
				}
				LivingEntity intruder = Defence.intruder(level, this, true);
				if (intruder != null && this.distanceToSqr(intruder) > 36.0) {
					goTo(intruder.position(), 1.25);
					return true;
				}
				Vec3 c = Vec3.atBottomCenterOf(anchor);
				if (Mth.square(c.x - this.getX()) + Mth.square(c.z - this.getZ()) > 6.0) {
					march(c, 1.0);
					return true;
				}
				this.getNavigation().stop();
				lookAround(level);
				return false;
			}
			default -> {
				lookAround(level);
				return false;
			}
		}
	}

	/** Movement while there is a target. Returns whether the soldier is walking. */
	private boolean combatMove(LivingEntity target, boolean seen) {
		double dist = this.distanceTo(target);
		if (seen && dist <= fireRange() * 0.85) {
			this.getNavigation().stop();
			return false;
		}
		// special forces that hold a position do not let themselves be lured away from it
		if (order == Order.GUARD && holdsPost() && anchor != null
				&& target.distanceToSqr(Vec3.atCenterOf(anchor)) > Mth.square(radius + 4.0)) {
			return orderMove((ServerLevel) this.level());
		}
		if (order == Order.IDLE) {
			return false;
		}
		goTo(target.position(), 1.15);
		return true;
	}

	private void lookAround(ServerLevel level) {
		if (--lookTimer <= 0) {
			lookTimer = 50 + this.random.nextInt(60);
			double a = this.random.nextDouble() * Math.PI * 2.0;
			this.getLookControl().setLookAt(this.getX() + Math.cos(a) * 8, this.getEyeY(), this.getZ() + Math.sin(a) * 8);
		}
	}

	/**
	 * Walks towards a point that may lie much further away than a path can be planned to (vanilla finds none at all
	 * into a chunk that is not loaded): one stretch after the other, and around whatever is in the way. Where there is no
	 * way around (a closed compound), the player's soldiers climb over.
	 */
	private void march(Vec3 p, double speed) {
		if (walker.detour(p, speed)) {
			return;
		}
		double dx = p.x - this.getX();
		double dz = p.z - this.getZ();
		double distance = Math.sqrt(dx * dx + dz * dz);
		if (walker.noWay() && distance > 2.0 && !garrison && !patrol && climb(dx / distance, dz / distance)) {
			walker.reset();
			marchTimer = 5;
			return;
		}
		if (p.distanceToSqr(marchGoal) > 4.0) {
			marchGoal = p;
			marchTimer = 0;
		}
		if (--marchTimer > 0) {
			return;
		}
		marchTimer = MARCH_PLAN + this.random.nextInt(10);
		if (distance > MARCH_STRETCH * 1.5) {
			double x = this.getX() + dx / distance * MARCH_STRETCH;
			double z = this.getZ() + dz / distance * MARCH_STRETCH;
			p = new Vec3(x, ground(Mth.floor(x), Mth.floor(z)), z);
		}
		this.getNavigation().moveTo(p.x, p.y, p.z, speed);
		walker.checkDirect(p, speed);
	}

	/** The height to walk to in a column: under the trees, not on top of them. */
	private int ground(int x, int z) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x,
			this.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
		for (int i = 0; i < 24; i++) {
			BlockState below = this.level().getBlockState(pos.below());
			if (!below.isAir() && !below.is(BlockTags.LOGS) && !below.is(BlockTags.LEAVES)) {
				break;
			}
			pos.move(Direction.DOWN);
		}
		return pos.getY();
	}

	/** Gets over an obstacle: onto the first free spot behind it on the way. False if there is nothing to get over. */
	private boolean climb(double ux, double uz) {
		boolean obstacle = false;
		for (int d = 1; d <= 10; d++) {
			BlockPos column = BlockPos.containing(this.getX() + ux * d, this.getY(), this.getZ() + uz * d);
			BlockPos spot = standableNear(column, obstacle ? 2 : 1);
			if (spot == null) {
				obstacle = true;
			} else if (obstacle) {
				this.teleportTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
				this.getNavigation().stop();
				this.level().playSound(null, spot, SoundEvents.LADDER_STEP, SoundSource.NEUTRAL, 1.0F, 1.0F);
				return true;
			}
		}
		return false;
	}

	/** A spot to stand on at this column, at most {@code reach} blocks above or below, or null. */
	@Nullable BlockPos standableNear(BlockPos column, int reach) {
		Level level = this.level();
		if (!level.isLoaded(column)) {
			return null;
		}
		for (int i = 0; i <= reach * 2; i++) {
			BlockPos feet = column.above((i + 1) / 2 * (i % 2 == 1 ? 1 : -1));
			Vec3 at = Vec3.atBottomCenterOf(feet);
			if (!level.getBlockState(feet.below()).getCollisionShape(level, feet.below()).isEmpty() && level.getFluidState(feet).isEmpty()
					&& level.noCollision(this, this.getBoundingBox().move(at.subtract(this.position())))) {
				return feet;
			}
		}
		return null;
	}

	void goTo(Vec3 p, double speed) {
		if (walker.detour(p, speed)) {
			return;
		}
		// (a path that has run out is not planned anew every tick: in front of a wall it always has)
		if (repathTimer <= 0 || this.getNavigation().isDone() && repathTimer <= 5 || lastGoal.distanceToSqr(p) > 4.0) {
			this.getNavigation().moveTo(p.x, p.y, p.z, speed);
			walker.checkDirect(p, speed);
			lastGoal = p;
			repathTimer = 10 + this.random.nextInt(10);
		}
	}

	// ------------------------------------------------------------------ targeting

	private void acquireTarget(ServerLevel level) {
		if (focus != null) {
			Entity f = level.getEntity(focus);
			if (f instanceof LivingEntity living && living.isAlive() && !isFriend(living)) {
				setTarget(living);
				return;
			}
			focus = null;
		}
		LivingEntity current = getTarget();
		if (current != null && validTarget(current) && this.distanceTo(current) <= Math.max(fireRange(), 28.0) * 1.3) {
			return;
		}
		double detect = Math.max(fireRange(), role().elite ? 40.0 : 28.0);
		AABB box = this.getBoundingBox().inflate(detect, 14.0, detect);
		List<LivingEntity> foes = level.getEntitiesOfClass(LivingEntity.class, box,
			e -> this.distanceToSqr(e) <= detect * detect && validTarget(e));
		foes.sort(Comparator.comparingDouble(this::distanceToSqr));
		if (role() == Role.RAILGUNNER) {
			// the railgun is the answer to armour: vehicles first (the sort keeps the nearest first within each kind)
			foes.sort(Comparator.comparingInt(e -> SpecialOps.isVehicle(e) ? 0 : 1));
		}
		for (int i = 0; i < Math.min(foes.size(), 6); i++) {
			if (canSee(level, foes.get(i))) {
				setTarget(foes.get(i));
				return;
			}
		}
		setTarget(null);
	}

	// ------------------------------------------------------------------ medic

	/** Heals the nearest hurt team mate. Returns true while the medic is busy with a patient. */
	private boolean medicTick(ServerLevel level) {
		AABB box = this.getBoundingBox().inflate(20.0, 8.0, 20.0);
		LivingEntity patient = level.getEntitiesOfClass(LivingEntity.class, box,
			e -> e != this && e.isAlive() && isFriend(e) && (e instanceof Player || e instanceof SoldierEntity) && e.getHealth() < e.getMaxHealth() * 0.75F)
			.stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
		if (patient == null) {
			return false;
		}
		double d = this.distanceTo(patient);
		this.getLookControl().setLookAt(patient, 40.0F, 40.0F);
		if (d > 2.6) {
			goTo(patient.position(), 1.25);
			return true;
		}
		this.getNavigation().stop();
		if (healCooldown <= 0) {
			healCooldown = HEAL_COOLDOWN;
			patient.heal(6.0F);
			level.sendParticles(ParticleTypes.HEART, patient.getX(), patient.getY(0.8), patient.getZ(), 4, 0.3, 0.3, 0.3, 0.02);
			level.playSound(null, patient.getX(), patient.getY(), patient.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1.0F, 1.5F);
			this.swingForAttack(InteractionHand.MAIN_HAND);
		}
		return true;
	}

	// ------------------------------------------------------------------ shooting

	private void tryShoot(ServerLevel level, LivingEntity target, boolean moving) {
		Role role = role();
		double dist = this.distanceTo(target);
		if (shootCooldown > 0 || dist > fireRange()) {
			return;
		}
		Vec3 eye = this.getEyePosition();
		Vec3 aim = aimPoint(target).subtract(eye);
		float wantedYaw = (float) (Mth.atan2(-aim.x, aim.z) * Mth.RAD_TO_DEG);
		if (Math.abs(Mth.wrapDegrees(wantedYaw - this.getYHeadRot())) > 35.0F) {
			return;
		}
		if (burstLeft <= 0) {
			burstLeft = role.burst;
		}
		burstLeft--;
		shootCooldown = burstLeft > 0 ? role.interval : firePause() + this.random.nextInt(7);

		if (role == Role.RAILGUNNER) {
			SpecialOps.fireRailgun(this, level, aim.normalize(), role.damage);
			return;
		}
		double spread = Math.toRadians(role.spread * (moving ? 1.6 : 1.0));
		Vec3 dir = aim.normalize();
		Vec3 from = eye.add(dir.scale(0.7)).add(0, -0.25, 0);
		float hits = 0;
		for (int pellet = 0; pellet < role.pellets; pellet++) {
			dir = aim.normalize().add(
				this.random.nextGaussian() * spread * 0.5, this.random.nextGaussian() * spread * 0.5, this.random.nextGaussian() * spread * 0.5).normalize();
			from = eye.add(dir.scale(0.7)).add(0, -0.25, 0);
			Vec3 end = from.add(dir.scale(aim.length() + 1.0));
			if (target.getBoundingBox().inflate(0.15).clip(from, end).isPresent()) {
				hits += fireDamage();
			}
		}
		if (hits > 0) {
			Hits.clearPause(target);
			target.hurtServer(level, ModDamageTypes.bullet(level, this), hits);
			level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, target.getX(), target.getY(0.6), target.getZ(), 1, 0.1, 0.1, 0.1, 0.1);
			if (role == Role.HEAVY) {
				target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 1), this); // pinned down
			}
		}
		Repairs.fighting(level, from.x, from.z);
		this.swingForAttack(InteractionHand.MAIN_HAND);
		if (role == Role.COMMANDO) {
			// the suppressor: a dull cough and hardly any flash
			level.sendParticles(ParticleTypes.SMOKE, from.x, from.y, from.z, 1, 0.02, 0.02, 0.02, 0.01);
			level.playSound(null, from.x, from.y, from.z, SoundEvents.CROSSBOW_SHOOT, SoundSource.NEUTRAL, 0.7F, role.pitch + this.random.nextFloat() * 0.2F);
			return;
		}
		level.sendParticles(ParticleTypes.SMOKE, from.x, from.y, from.z, 1, 0.02, 0.02, 0.02, 0.01);
		level.sendParticles(ParticleTypes.FLAME, from.x, from.y, from.z, 1, 0, 0, 0, 0);
		int steps = (int) Math.min(aim.length() / 3.0, 14);
		for (int i = 1; i <= steps; i++) {
			Vec3 p = from.add(dir.scale(i * 3.0));
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 1, 0, 0, 0, 0);
		}
		level.playSound(null, from.x, from.y, from.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.NEUTRAL, 1.2F, role.pitch + this.random.nextFloat() * 0.2F);
		level.playSound(null, from.x, from.y, from.z, SoundEvents.GENERIC_EXPLODE, SoundSource.NEUTRAL, role == Role.SNIPER ? 0.5F : 0.2F, role == Role.SNIPER ? 1.4F : 2.0F);
	}

	// ------------------------------------------------------------------ interaction

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		ItemStack held = player.getItemInHand(hand);
		if (this.level() instanceof ServerLevel level && hand == InteractionHand.MAIN_HAND && !held.is(ModItems.COMMAND_TABLET)) {
			if (player.isSecondaryUseActive() && held.isEmpty()) {
				if (canCommand(player)) {
					ItemStack item = new ItemStack(role().spawnItem());
					if (!player.getInventory().add(item)) {
						player.spawnAtLocation(level, item);
					}
					this.discard();
				} else {
					player.sendOverlayMessage(Component.translatable("message.militarymod.soldier_not_yours").withStyle(ChatFormatting.RED));
				}
				return InteractionResult.SUCCESS;
			}
			if (held.isEmpty()) {
				sendStatus(player);
				return InteractionResult.SUCCESS;
			}
		}
		return super.mobInteract(player, hand);
	}

	public void sendStatus(Player player) {
		Team t = team();
		player.sendOverlayMessage(Component.translatable("message.militarymod.soldier_status",
			t == null ? Component.empty() : t.displayName(),
			Component.translatable("entity.militarymod.soldier." + role().getSerializedName()),
			order.displayName(), (int) this.getHealth(), (int) this.getMaxHealth()).withStyle(ChatFormatting.WHITE));
	}

	// ------------------------------------------------------------------ misc

	@Override
	protected void dropEquipment(ServerLevel level) {
		// soldiers keep their rifles
	}

	@Override
	public boolean removeWhenFarAway(double distSqr) {
		return false;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		Team t = team();
		if (t != null) {
			output.putString("Team", t.getSerializedName());
		}
		output.putString("Role", role().getSerializedName());
		output.putString("Order", order.getSerializedName());
		if (owner != null) {
			output.store("Owner", UUIDUtil.CODEC, owner);
		}
		if (focus != null) {
			output.store("Focus", UUIDUtil.CODEC, focus);
		}
		if (anchor != null) {
			output.store("Anchor", BlockPos.CODEC, anchor);
		}
		if (convoyAhead != null) {
			output.store("ConvoyAhead", UUIDUtil.CODEC, convoyAhead);
		}
		output.putBoolean("Escorting", escorting);
		if (unit != null) {
			output.store("Unit", UUIDUtil.CODEC, unit);
			output.putString("UnitName", unitName);
		}
		output.putInt("Radius", radius);
		if (defendCenter != null) {
			output.store("DefendCenter", BlockPos.CODEC, defendCenter);
			output.putInt("DefendRadius", defendRadius);
		}
		output.putBoolean("Garrison", garrison);
		output.putBoolean("Patrol", patrol);
		output.putLong("Squad", squad);
		output.store("Route", BlockPos.CODEC.listOf(), List.copyOf(route));
		output.putInt("RouteIndex", routeIndex);
		if (post != null) {
			output.store("Post", BlockPos.CODEC, post);
		}
		output.putBoolean("OnSite", onSite);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		Team t = Team.byName(input.getStringOr("Team", "red"));
		float health = this.getHealth();
		setup(t == null ? Team.RED : t, Role.byName(input.getStringOr("Role", "rifleman")));
		this.setHealth(Math.min(health, this.getMaxHealth()));
		order = Order.byName(input.getStringOr("Order", "idle"));
		owner = input.read("Owner", UUIDUtil.CODEC).orElse(null);
		focus = input.read("Focus", UUIDUtil.CODEC).orElse(null);
		anchor = input.read("Anchor", BlockPos.CODEC).orElse(null);
		convoyAhead = input.read("ConvoyAhead", UUIDUtil.CODEC).orElse(null);
		escorting = input.getBooleanOr("Escorting", false);
		setUnit(input.read("Unit", UUIDUtil.CODEC).orElse(null), input.getStringOr("UnitName", ""));
		radius = input.getIntOr("Radius", DEFAULT_GUARD_RADIUS);
		defendCenter = input.read("DefendCenter", BlockPos.CODEC).orElse(null);
		defendRadius = input.getIntOr("DefendRadius", 0);
		garrison = input.getBooleanOr("Garrison", false);
		patrol = input.getBooleanOr("Patrol", false);
		squad = input.getLongOr("Squad", 0L);
		route.clear();
		input.read("Route", BlockPos.CODEC.listOf()).ifPresent(route::addAll);
		routeIndex = input.getIntOr("RouteIndex", 0);
		post = input.read("Post", BlockPos.CODEC).orElse(null);
		onSite = input.getBooleanOr("OnSite", false);
	}
}
