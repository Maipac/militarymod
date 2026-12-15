package de.militarymod.entity;

import de.militarymod.block.SamSiteBlockEntity;
import de.militarymod.item.AmmoHelper;
import de.militarymod.item.ModItems;
import de.militarymod.team.Team;
import de.militarymod.team.Teams;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.Nullable;

/**
 * Air superiority fighter in the spirit of the F-22 Raptor: fast, agile and hard to see on radar. It carries no bombs and
 * no rockets: its weapons are the nose cannon and eight guided air-to-air missiles in internal bays, six radar-guided
 * long-range missiles (AIM-120 AMRAAM style) and two heat-seeking short-range ones (AIM-9 Sidewinder style).
 *
 * <p>The missiles need a lock first. The pilot points the nose at an enemy aircraft; the fighter's radar (or, for the
 * heat seeker, the seeker head) then tracks it, shown on the display, until the lock is solid. A fainter radar signature
 * ({@link Stealth}) shortens the distance at which the enemy can be locked, and enemy radars see the Raptor only from a
 * third of their range. In code the radar missile uses the slot of the rockets and the heat seeker the slot of the bombs,
 * so the carrier hangar and the loadout of a landed aircraft work as for the other jets.
 */
public class RaptorEntity extends FighterJetEntity {
	/** Weapon slot of the long-range radar missile (the fighter's "rockets"). */
	public static final int WEAPON_RADAR = WEAPON_ROCKETS;
	/** Weapon slot of the short-range heat seeker (the fighter's "bombs"). */
	public static final int WEAPON_HEAT = WEAPON_BOMBS;
	public static final int RADAR_MISSILES = 6;
	public static final int HEAT_MISSILES = 2;
	/** Point the renderer pitches and rolls the model around. */
	public static final Vec3 RAPTOR_PIVOT = new Vec3(0.0, 1.1, 0.0);
	/** Pilot's eye just above the bubble canopy at level flight. */
	private static final Vec3 PILOT_EYE = new Vec3(0.0, 2.0, 2.1);

	/** Seeker data per weapon: how far, how wide a cone around the nose, and how long a lock takes (for a normal aircraft). */
	public static final double RADAR_RANGE = 320.0;
	public static final double RADAR_CONE = 22.0;
	public static final int RADAR_LOCK_TICKS = 30;
	public static final double HEAT_RANGE = 170.0;
	public static final double HEAT_CONE = 36.0;
	public static final int HEAT_LOCK_TICKS = 14;
	private static final double MIN_RANGE = 24.0;
	/** A lock that is already on holds until the target leaves this multiple of the cone. */
	private static final double HOLD_FACTOR = 1.6;
	private static final int LAUNCH_COOLDOWN = 14;

	private static final EntityDataAccessor<Integer> DATA_LOCK_ID = SynchedEntityData.defineId(RaptorEntity.class, EntityDataSerializers.INT);
	/** 0 to 100: how far the lock has come; 100 is a solid lock the missile can be fired on. */
	private static final EntityDataAccessor<Integer> DATA_LOCK_PCT = SynchedEntityData.defineId(RaptorEntity.class, EntityDataSerializers.INT);

	private int launchCooldown;
	private int lockTicks;
	private int lockWeapon = -1;
	private boolean leftBay;
	/** AI pilot: the target it has been tracking and since when. */
	private int aiLockId = -1;
	private int aiLockTicks;
	private int aiLockSeen;
	/** Server: the player's picture of hostile contacts is sent every few ticks. */
	private final List<Integer> contacts = new ArrayList<>();

	public RaptorEntity(EntityType<? extends RaptorEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return FighterJetEntity.createAttributes()
			.add(Attributes.MAX_HEALTH, 110.0)
			.add(Attributes.ARMOR, 6.0)
			.add(Attributes.CAMERA_DISTANCE, 15.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_LOCK_ID, -1);
		builder.define(DATA_LOCK_PCT, 0);
	}

	/** Entity the seeker is tracking (-1 for none); the display draws its brackets around it. */
	public int lockId() {
		return this.entityData.get(DATA_LOCK_ID);
	}

	/** How far the lock has come, 0 to 100. */
	public int lockPercent() {
		return this.entityData.get(DATA_LOCK_PCT);
	}

	public boolean hasSolidLock() {
		return lockId() >= 0 && lockPercent() >= 100;
	}

	public static double seekerRange(int weapon) {
		return weapon == WEAPON_HEAT ? HEAT_RANGE : RADAR_RANGE;
	}

	public static double seekerCone(int weapon) {
		return weapon == WEAPON_HEAT ? HEAT_CONE : RADAR_CONE;
	}

	public static int baseLockTicks(int weapon) {
		return weapon == WEAPON_HEAT ? HEAT_LOCK_TICKS : RADAR_LOCK_TICKS;
	}

	// ------------------------------------------------------------------ flight characteristics

	/** Supercruise: faster than the fighter jet. */
	@Override
	protected double maxSpeed() {
		return 2.7;
	}

	@Override
	protected double takeoffSpeed() {
		return 0.85;
	}

	@Override
	public double stallSpeed() {
		return 0.48;
	}

	/** Thrust vectoring: it turns tighter than any other jet. */
	@Override
	protected float agility() {
		return 1.35F;
	}

	@Override
	protected float maxPitch() {
		return 78.0F;
	}

	@Override
	protected boolean leavesContrails() {
		return false;
	}

	@Override
	protected Vec3 pilotEye() {
		return PILOT_EYE;
	}

	@Override
	protected Vec3 modelPivot() {
		return RAPTOR_PIVOT;
	}

	@Override
	public float engineLoudness() {
		return 0.85F;
	}

	// ------------------------------------------------------------------ stores

	@Override
	public int maxRockets() {
		return RADAR_MISSILES;
	}

	@Override
	public int maxBombs() {
		return HEAT_MISSILES;
	}

	@Override
	protected boolean loadStores(Player player, ItemStack held) {
		if (held.is(ModItems.ROCKET) || held.is(ModItems.AIRCRAFT_BOMB)) {
			if (!this.level().isClientSide()) {
				player.sendOverlayMessage(Component.translatable("message.militarymod.raptor_only_missiles").withStyle(ChatFormatting.RED));
			}
			return true;
		}
		boolean radar = held.is(ModItems.AIM_120);
		if (!radar && !held.is(ModItems.AIM_9)) {
			return false;
		}
		if (!this.level().isClientSide()) {
			int cap = radar ? RADAR_MISSILES : HEAT_MISSILES;
			int have = radar ? rockets() : bombs();
			int taken = Math.min(held.getCount(), cap - have);
			if (taken > 0) {
				setStores(rockets() + (radar ? taken : 0), bombs() + (radar ? 0 : taken));
				if (!player.getAbilities().instabuild) {
					held.shrink(taken);
				}
				this.playSound(SoundEvents.IRON_DOOR_CLOSE, 1.0F, 1.2F);
			}
			player.sendOverlayMessage(Component.translatable("message.militarymod.raptor_stores", rockets(), RADAR_MISSILES, bombs(), HEAT_MISSILES)
				.withStyle(ChatFormatting.GREEN));
		}
		return true;
	}

	@Override
	protected void packUp(Player player, ServerLevel level) {
		give(player, level, new ItemStack(ModItems.RAPTOR));
		give(player, level, new ItemStack(ModItems.AIM_120, rockets()));
		give(player, level, new ItemStack(ModItems.AIM_9, bombs()));
	}

	// ------------------------------------------------------------------ target selection

	/**
	 * Whether {@code e} is something an air-to-air missile may be fired at on behalf of {@code shooter}: an aircraft, a
	 * drone or a flying monster that is really in the air, that is not on the shooter's side and not invisible to radar.
	 */
	public static boolean isHostileAir(ServerLevel level, @Nullable Entity shooterRoot, @Nullable UUID owner, @Nullable Team team, Entity e) {
		if (!e.isAlive() || e.isRemoved() || e.isSpectator() || e == shooterRoot || Stealth.invisible(e)) {
			return false;
		}
		if (shooterRoot != null && e.getRootVehicle() == shooterRoot) {
			return false;
		}
		if (e instanceof DroneEntity drone) {
			return heightAboveGround(level, e) >= 2.0 && !AirTargeting.friendlyDrone(level, owner, team, List.of(), drone);
		}
		if (SamSiteBlockEntity.isAircraft(e)) {
			return !e.onGround() && heightAboveGround(level, e) >= 3.0 && !AirTargeting.friendly(level, owner, team, e);
		}
		return SamSiteBlockEntity.isFlyingMonster(e) && heightAboveGround(level, e) >= 4.0;
	}

	private static double heightAboveGround(ServerLevel level, Entity e) {
		return e.getY() - level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(e.getX()), Mth.floor(e.getZ()));
	}

	/** Angle in degrees between the look direction and the direction to a point. */
	private static double angleTo(Vec3 from, Vec3 look, Vec3 point) {
		Vec3 to = point.subtract(from);
		double len = to.length();
		if (len < 1.0E-6) {
			return 0.0;
		}
		return Math.toDegrees(Math.acos(Mth.clamp(to.dot(look) / len, -1.0, 1.0)));
	}

	/** Whether the seeker of {@code weapon} can see {@code e} from here, within {@code coneFactor} times its cone. */
	private boolean seen(ServerLevel level, Entity e, int weapon, double coneFactor) {
		Vec3 from = this.position().add(0.0, 0.8, 0.0);
		Vec3 center = Guidance.center(e);
		double dist = from.distanceTo(center);
		// a small signature shortens the distance, no signature hides the aircraft altogether
		if (dist < MIN_RANGE || dist > Stealth.detectionRange(e, seekerRange(weapon))) {
			return false;
		}
		if (angleTo(from, this.getLookAngle(), center) > seekerCone(weapon) * coneFactor) {
			return false;
		}
		if (weapon == WEAPON_HEAT) {
			// a heat seeker needs to see the exhaust: no rock between
			return level.clip(new ClipContext(from, center, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty())).getType() == HitResult.Type.MISS;
		}
		return true;
	}

	/** The hostile aircraft closest to the nose inside the cone of the seeker, or null. */
	private @Nullable Entity bestTarget(ServerLevel level, @Nullable UUID owner, @Nullable Team team, int weapon) {
		Vec3 from = this.position().add(0.0, 0.8, 0.0);
		double range = seekerRange(weapon);
		AABB box = new AABB(from, from).inflate(range);
		Entity best = null;
		double bestAngle = Double.MAX_VALUE;
		for (Entity e : level.getEntities(this, box, x -> isHostileAir(level, this, owner, team, x))) {
			if (!seen(level, e, weapon, 1.0)) {
				continue;
			}
			double angle = angleTo(from, this.getLookAngle(), Guidance.center(e));
			if (angle < bestAngle) {
				bestAngle = angle;
				best = e;
			}
		}
		return best;
	}

	/** Every hostile aircraft the radar could pick up around the aircraft, nearest first (not just those in the cone). */
	private List<Entity> radarPicture(ServerLevel level, @Nullable UUID owner, @Nullable Team team) {
		Vec3 from = this.position();
		List<Entity> found = new ArrayList<>(level.getEntities(this, new AABB(from, from).inflate(RADAR_RANGE),
			x -> isHostileAir(level, this, owner, team, x) && x.distanceTo(this) <= Stealth.detectionRange(x, RADAR_RANGE)));
		found.sort((a, b) -> Double.compare(a.distanceToSqr(this), b.distanceToSqr(this)));
		return found;
	}

	private void setLock(int id, int pct) {
		if (lockId() != id) {
			this.entityData.set(DATA_LOCK_ID, id);
		}
		if (lockPercent() != pct) {
			this.entityData.set(DATA_LOCK_PCT, pct);
		}
	}

	/** Server: one tick of the seeker for a human pilot: keep, build up or drop the lock. */
	private void updateLock(ServerLevel level, ServerPlayer pilot) {
		int weapon = weapon();
		UUID owner = pilot.getUUID();
		Team team = Teams.of(pilot);
		if (lockWeapon != weapon) {
			// the other seeker starts over on the same target
			lockWeapon = weapon;
			lockTicks = 0;
		}
		Entity current = lockId() >= 0 ? level.getEntity(lockId()) : null;
		if (current != null && (!isHostileAir(level, this, owner, team, current) || !seen(level, current, weapon, HOLD_FACTOR))) {
			current = null;
			lockTicks = 0;
		}
		if (current == null && this.tickCount % 3 == 0) {
			current = bestTarget(level, owner, team, weapon);
			lockTicks = 0;
		}
		if (current == null) {
			setLock(-1, 0);
			return;
		}
		int needed = Stealth.lockTicks(current, baseLockTicks(weapon));
		if (lockTicks < needed) {
			lockTicks++;
		}
		setLock(current.getId(), Math.min(100, lockTicks * 100 / needed));
		if (weapon == WEAPON_RADAR && lockTicks * 100 / needed >= 40 && this.tickCount % 10 == 0) {
			warnCrew(current);
		}
	}

	/** Radar warning for whoever sits in (or is) the aircraft the radar is locking: an enemy fighter has you. */
	private void warnCrew(Entity target) {
		List<ServerPlayer> crew = new ArrayList<>();
		if (target instanceof ServerPlayer p) {
			crew.add(p);
		}
		for (Entity e : target.getIndirectPassengers()) {
			if (e instanceof ServerPlayer p) {
				crew.add(p);
			}
		}
		for (ServerPlayer p : crew) {
			net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p, new de.militarymod.network.ModNetworking.SamLockPayload(this.blockPosition(), true));
		}
	}

	// ------------------------------------------------------------------ missiles

	/** V switches between the radar missile and the heat seeker (the fighter's own message talks about rockets and bombs). */
	@Override
	public void control(Player pilot, int action) {
		if (action == de.militarymod.network.ModNetworking.JET_SWITCH && this.level() instanceof ServerLevel && pilot == this.getControllingPassenger()) {
			int w = nextWeapon(weapon());
			setWeapon(w);
			pilot.sendOverlayMessage(Component.translatable("message.militarymod.raptor_weapon." + w).withStyle(ChatFormatting.YELLOW));
			this.playSound(SoundEvents.LEVER_CLICK, 0.8F, 1.4F);
			return;
		}
		super.control(pilot, action);
	}

	/** Right click: fires the selected missile at the solid lock. */
	@Override
	protected void fireSecondary(ServerLevel level, Player pilot) {
		if (launchCooldown > 0 || !(pilot instanceof ServerPlayer shooter)) {
			return;
		}
		launchCooldown = LAUNCH_COOLDOWN;
		int weapon = weapon();
		if (selectedStores() <= 0 && !pilot.getAbilities().instabuild) {
			pilot.sendOverlayMessage(Component.translatable("message.militarymod.raptor_empty." + weapon).withStyle(ChatFormatting.RED));
			launchCooldown = 10;
			return;
		}
		Entity target = lockId() >= 0 ? level.getEntity(lockId()) : null;
		if (target == null || lockPercent() < 100) {
			pilot.sendOverlayMessage(Component.translatable(target == null ? "message.militarymod.raptor_no_lock" : "message.militarymod.raptor_lock_building")
				.withStyle(ChatFormatting.YELLOW));
			launchCooldown = 8;
			return;
		}
		if (this.onGround()) {
			pilot.sendOverlayMessage(Component.translatable("message.militarymod.raptor_ground").withStyle(ChatFormatting.RED));
			return;
		}
		launch(level, shooter, shooter.getUUID(), target, weapon);
		if (!pilot.getAbilities().instabuild) {
			setStores(rockets() - (weapon == WEAPON_RADAR ? 1 : 0), bombs() - (weapon == WEAPON_HEAT ? 1 : 0));
		}
		pilot.sendOverlayMessage(Component.translatable("message.militarymod.raptor_away." + weapon, target.getDisplayName(), selectedStores())
			.withStyle(ChatFormatting.RED));
		// the lock is spent: the next shot needs a new one
		lockTicks = 0;
		setLock(target.getId(), 0);
	}

	/** Puts a missile on its way from the internal bay on one side of the belly. */
	private void launch(ServerLevel level, @Nullable LivingEntity shooter, @Nullable UUID owner, Entity target, int weapon) {
		leftBay = !leftBay;
		Vec3 look = this.getLookAngle();
		Vec3 side = new Vec3(leftBay ? 0.7 : -0.7, -0.7, 2.2).yRot(-this.getYRot() * Mth.DEG_TO_RAD);
		Vec3 pos = this.position().add(0.0, 0.8, 0.0).add(side).add(look.scale(0.6));
		SamMissile.Kind kind = weapon == WEAPON_HEAT ? SamMissile.Kind.SIDEWINDER : SamMissile.Kind.AMRAAM;
		// leaves the bay pitched down a little, then the seeker turns it onto the target
		Vec3 dir = look.add(0.0, -0.06, 0.0).normalize();
		SamMissile missile = SamMissile.launchAir(level, pos, dir, target, owner, kind, serverVelocity().length());
		level.addFreshEntity(missile);
		level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 3.0F, weapon == WEAPON_HEAT ? 0.9F : 0.6F);
		level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.PISTON_EXTEND, SoundSource.PLAYERS, 1.2F, 1.8F);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.x, pos.y, pos.z, 6, 0.2, 0.2, 0.2, 0.03);
		level.sendParticles(ParticleTypes.FLAME, pos.x, pos.y, pos.z, 3, 0.1, 0.1, 0.1, 0.02);
	}

	// ------------------------------------------------------------------ the AI pilot

	/** A soldier at the controls has no use for rockets and bombs: it only has air-to-air missiles. */
	@Override
	public int aiOrdnance() {
		return 0;
	}

	@Override
	public boolean aiRocket(ServerLevel level, SoldierEntity pilot) {
		return false;
	}

	@Override
	public boolean aiBomb(ServerLevel level, SoldierEntity pilot) {
		return false;
	}

	@Override
	public int aiBombsLeft() {
		return 0;
	}

	/** Missiles left for an AI pilot (the radar and the heat seeker). */
	@Override
	public int aiAirMissilesLeft() {
		return rockets() + bombs();
	}

	/**
	 * AI pilot: tracks {@code target} like a player's seeker would and fires once the lock is solid. Picks the radar
	 * missile at a distance and the heat seeker close in. Call it every tick while the target is in front of the nose.
	 */
	@Override
	public boolean aiAirMissile(ServerLevel level, SoldierEntity pilot, LivingEntity target) {
		if (aiLockId != target.getId() || this.tickCount - aiLockSeen > 3) {
			aiLockId = target.getId();
			aiLockTicks = 0;
		}
		aiLockSeen = this.tickCount;
		if (this.onGround() || !isHostileAirForPilot(target)) {
			return false;
		}
		double dist = this.position().distanceTo(target.position());
		int weapon = rockets() > 0 && (dist > 110.0 || bombs() <= 0) ? WEAPON_RADAR : bombs() > 0 ? WEAPON_HEAT : -1;
		if (weapon < 0 || !seen(level, target, weapon, 1.0)) {
			aiLockTicks = 0;
			return false;
		}
		if (++aiLockTicks < Stealth.lockTicks(target, baseLockTicks(weapon)) + 10 || launchCooldown > 0) {
			return false;
		}
		launchCooldown = LAUNCH_COOLDOWN + 40;
		launch(level, pilot, pilot.owner(), target, weapon);
		setStores(rockets() - (weapon == WEAPON_RADAR ? 1 : 0), bombs() - (weapon == WEAPON_HEAT ? 1 : 0));
		aiLockTicks = 0;
		return true;
	}

	/** The AI pilot's own friend-or-foe check happens in the autopilot; here only what a missile cannot hit is ruled out. */
	private boolean isHostileAirForPilot(Entity e) {
		return e.isAlive() && !Stealth.invisible(e) && e.getRootVehicle() != this && !e.onGround();
	}

	// ------------------------------------------------------------------ ticking, damage

	@Override
	public void tick() {
		super.tick();
		if (!(this.level() instanceof ServerLevel level)) {
			return;
		}
		if (launchCooldown > 0) {
			launchCooldown--;
		}
		if (this.getControllingPassenger() instanceof ServerPlayer pilot) {
			updateLock(level, pilot);
			if (this.tickCount % 10 == 0) {
				sendContacts(level, pilot);
			}
		} else if (lockId() >= 0) {
			setLock(-1, 0);
		}
	}

	/** The ids of the hostile aircraft the radar sees, for the contact markers on the pilot's display. */
	private void sendContacts(ServerLevel level, ServerPlayer pilot) {
		contacts.clear();
		for (Entity e : radarPicture(level, pilot.getUUID(), Teams.of(pilot))) {
			contacts.add(e.getId());
			if (contacts.size() >= 24) {
				break;
			}
		}
		net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(pilot, new de.militarymod.network.ModNetworking.RaptorRadarPayload(this.getId(), List.copyOf(contacts)));
	}

	/** The missiles in the bays go off with the aircraft. */
	private float cargoBlast() {
		return Math.min(4.0F, rockets() * 0.3F + bombs() * 0.3F);
	}

	@Override
	public void crash(ServerLevel level) {
		if (this.isRemoved()) {
			return;
		}
		float extra = cargoBlast();
		Vec3 p = this.position();
		super.crash(level);
		if (extra > 0.0F) {
			level.explode(null, p.x, p.y + 1.0, p.z, extra, false, Level.ExplosionInteraction.TNT);
		}
	}

	@Override
	public void die(DamageSource source) {
		float extra = cargoBlast();
		super.die(source);
		if (extra > 0.0F && this.level() instanceof ServerLevel level) {
			level.explode(null, this.getX(), this.getY() + 1.0, this.getZ(), extra, false, Level.ExplosionInteraction.NONE);
		}
	}
}
