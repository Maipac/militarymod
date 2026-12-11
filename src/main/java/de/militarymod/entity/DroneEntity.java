package de.militarymod.entity;

import de.militarymod.ModComponents;
import de.militarymod.item.ModItems;
import de.militarymod.item.TargetDesignatorItem;
import de.militarymod.network.ModNetworking;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Small quadcopter that its owner flies through its camera. Two kinds share this class:
 * <ul>
 * <li>the <b>reconnaissance drone</b> is slow and quiet and flies for minutes; the pilot marks what the camera looks
 * at, which also goes onto the target designator;</li>
 * <li>the <b>kamikaze drone</b> is fast and carries a warhead that goes off when it hits something, when the pilot
 * fires, or when the battery runs out;</li>
 * <li>the <b>falcon</b> is a small fixed-wing loitering munition that the missile truck fires off its rail. It never
 * hovers: it flies at a speed of 2.8 to 3.8 blocks per tick along the pilot's view, turns at a limited rate and goes
 * off on impact, on fire or when the fuel runs out. Without a pilot it flies a circle.</li>
 * </ul>
 * The server flies the drone from the pilot's key presses and view direction ({@link ModNetworking.DroneInputPayload});
 * the pilot's own body stands still and is defenceless meanwhile: whoever hurts it breaks the link.
 */
public class DroneEntity extends Mob {
	public static final int KEY_FORWARD = 1;
	public static final int KEY_BACK = 2;
	public static final int KEY_LEFT = 4;
	public static final int KEY_RIGHT = 8;
	public static final int KEY_UP = 16;
	public static final int KEY_DOWN = 32;
	public static final int KEY_BOOST = 64;
	public static final int KEY_FIRE = 128;
	public static final int KEY_EXIT = 256;

	public static final int RECON_BATTERY = 20 * 300;
	public static final int KAMIKAZE_BATTERY = 20 * 100;
	public static final double RECON_RANGE = 300.0;
	public static final double KAMIKAZE_RANGE = 220.0;
	public static final double MARK_RANGE = 200.0;
	public static final float WARHEAD_POWER = 3.5F;

	public static final int FALCON_FUEL = 20 * 45;
	/** Radio range in blocks, measured from where the pilot started (the pilot's body follows the drone, see {@link RemoteView}). */
	public static final double FALCON_RANGE = 450.0;
	public static final float FALCON_WARHEAD_POWER = 5.0F;
	public static final double FALCON_CRUISE = 2.8;
	public static final double FALCON_BOOST = 3.8;
	public static final double FALCON_BRAKE = 1.6;
	private static final double FALCON_LOITER = 1.0;
	/** The rocket booster burns this long after launch: the pilot cannot steer yet and the flight path is clear of the truck. */
	public static final int FALCON_LAUNCH_TICKS = 16;
	private static final int FALCON_ARMING_TICKS = 24;
	/** The warhead is safe for this many ticks after launch, so that it does not go off in the pilot's face. */
	private static final int ARMING_TICKS = 12;
	private static final int INPUT_TIMEOUT = 40;

	private static final EntityDataAccessor<Integer> DATA_BATTERY = SynchedEntityData.defineId(DroneEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_PILOTED = SynchedEntityData.defineId(DroneEntity.class, EntityDataSerializers.BOOLEAN);
	/** Falcon: where the pilot's body started (block position); {@code BlockPos.ZERO} while nobody flies it. */
	private static final EntityDataAccessor<BlockPos> DATA_HOME = SynchedEntityData.defineId(DroneEntity.class, EntityDataSerializers.BLOCK_POS);

	/** Set by the client: the player who looks through a drone, and the drone's id; the camera then follows his view. */
	public static @Nullable Player clientPilot;
	public static int clientDroneId = -1;

	// client visuals
	public float rotor;
	public float rotorO;
	/** Falcon: bank angle into the turn, from the yaw change (like the jet). */
	public float roll;
	public float rollO;

	// server state
	private @Nullable UUID owner;
	private @Nullable UUID pilot;
	private float inYaw;
	private float inPitch;
	private int inKeys;
	/** Analog stick input of a radio ({@code -1..1}, added to the keys): forward, to the left and up. */
	private float inFwd;
	private float inStrafe;
	private float inUp;
	/** One-shot keys (fire, exit) stay pending until a tick has seen them, however many packets arrive in between. */
	private int latched;
	private long inputTick;
	private int markCooldown;
	private float pilotHealth;
	private boolean exploded;
	private boolean warned;
	private int launchTicks;
	private double flightSpeed = FALCON_LOITER;

	public DroneEntity(EntityType<? extends DroneEntity> type, Level level) {
		super(type, level);
		this.setNoGravity(true);
		this.setPersistenceRequired();
		// the vanilla look control levels a mob's pitch every tick, which would keep the kamikaze drone's nose from tilting
		this.lookControl = new LookControl(this) {
			@Override
			protected boolean resetXRotOnTick() {
				return false;
			}
		};
	}

	public static AttributeSupplier.Builder createAttributes(double health) {
		return Mob.createMobAttributes()
			.add(Attributes.MAX_HEALTH, health)
			.add(Attributes.MOVEMENT_SPEED, 0.2)
			.add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
			.add(Attributes.FOLLOW_RANGE, 2.0);
	}

	public boolean kamikaze() {
		return this.getType() == ModEntities.KAMIKAZE_DRONE;
	}

	/** The fixed-wing loitering munition that is launched from the missile truck. */
	public boolean falcon() {
		return this.getType() == ModEntities.FALCON_DRONE;
	}

	/** Carries a warhead. */
	public boolean armed() {
		return kamikaze() || falcon();
	}

	public double range() {
		return falcon() ? FALCON_RANGE : kamikaze() ? KAMIKAZE_RANGE : RECON_RANGE;
	}

	/** Server and client: how far the radio link is stretched. The falcon's pilot is moved along with it, so it counts from the pilot's start. */
	public double linkDistance(Entity viewer) {
		BlockPos home = this.entityData.get(DATA_HOME);
		if (falcon() && !BlockPos.ZERO.equals(home)) {
			return this.position().distanceTo(Vec3.atCenterOf(home));
		}
		return this.distanceTo(viewer);
	}

	void setHome(BlockPos home) {
		this.entityData.set(DATA_HOME, home);
	}

	public int maxBattery() {
		return falcon() ? FALCON_FUEL : kamikaze() ? KAMIKAZE_BATTERY : RECON_BATTERY;
	}

	private float warheadPower() {
		return falcon() ? FALCON_WARHEAD_POWER : WARHEAD_POWER;
	}

	/** Server: the missile truck's rocket booster pushes the falcon off the rail along {@code direction}. */
	public void launchFrom(Vec3 direction) {
		this.launchTicks = FALCON_LAUNCH_TICKS;
		this.flightSpeed = 1.2;
		this.setYRot((float) (Mth.atan2(-direction.x, direction.z) * Mth.RAD_TO_DEG));
		this.setXRot((float) (-Math.asin(Mth.clamp(direction.y, -1.0, 1.0)) * Mth.RAD_TO_DEG));
		this.yRotO = this.getYRot();
		this.xRotO = this.getXRot();
		this.setYHeadRot(this.getYRot());
		this.setYBodyRot(this.getYRot());
		this.setDeltaMovement(direction.scale(flightSpeed));
	}

	public int battery() {
		return this.entityData.get(DATA_BATTERY);
	}

	public boolean piloted() {
		return this.entityData.get(DATA_PILOTED);
	}

	public @Nullable UUID owner() {
		return owner;
	}

	public void setOwner(@Nullable UUID owner) {
		this.owner = owner;
	}

	public @Nullable UUID pilotId() {
		return pilot;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_BATTERY, RECON_BATTERY);
		builder.define(DATA_PILOTED, false);
		builder.define(DATA_HOME, BlockPos.ZERO);
	}

	public void initBattery() {
		this.entityData.set(DATA_BATTERY, maxBattery());
	}

	// ------------------------------------------------------------------ the camera follows the pilot's view

	@Override
	public float getViewYRot(float partial) {
		if (this.level().isClientSide() && clientPilot != null && this.getId() == clientDroneId) {
			return clientPilot.getViewYRot(partial);
		}
		return super.getViewYRot(partial);
	}

	@Override
	public float getViewXRot(float partial) {
		if (this.level().isClientSide() && clientPilot != null && this.getId() == clientDroneId) {
			return clientPilot.getViewXRot(partial);
		}
		return super.getViewXRot(partial);
	}

	// ------------------------------------------------------------------ control link (server)

	/**
	 * The pilot's stick input; ignored from anyone who does not fly this drone. {@code fwd}, {@code strafe} (positive =
	 * left) and {@code up} come from an analog radio and add to the keys; the keyboard sends zeros.
	 */
	public void applyInput(ServerPlayer player, float yaw, float pitch, int keys, float fwd, float strafe, float up) {
		if (!player.getUUID().equals(pilot) || !Float.isFinite(yaw) || !Float.isFinite(pitch)
			|| !Float.isFinite(fwd) || !Float.isFinite(strafe) || !Float.isFinite(up)) {
			return;
		}
		this.inYaw = yaw;
		this.inPitch = Mth.clamp(pitch, -90.0F, 90.0F);
		this.inKeys = keys;
		this.inFwd = Mth.clamp(fwd, -1.0F, 1.0F);
		this.inStrafe = Mth.clamp(strafe, -1.0F, 1.0F);
		this.inUp = Mth.clamp(up, -1.0F, 1.0F);
		this.latched |= keys & (KEY_FIRE | KEY_EXIT);
		this.inputTick = this.level().getGameTime();
		if (has(keys, KEY_EXIT) && !(this.level() instanceof ServerLevel l && l.isPositionEntityTicking(this.blockPosition()))) {
			// a drone that left the area the server keeps ticking cannot answer: let the pilot out anyway
			release(player, true);
		}
	}

	public void takeControl(ServerPlayer player) {
		ServerPlayer old = pilotPlayer();
		if (old != null && old != player) {
			release(old, true);
		}
		this.pilot = player.getUUID();
		this.pilotHealth = player.getHealth();
		this.inputTick = this.level().getGameTime();
		this.inKeys = 0;
		this.inFwd = 0.0F;
		this.inStrafe = 0.0F;
		this.inUp = 0.0F;
		this.latched = 0;
		this.inYaw = this.getYRot();
		this.inPitch = falcon() ? this.getXRot() : 0.0F;
		this.warned = false;
		this.entityData.set(DATA_PILOTED, true);
		ServerPlayNetworking.send(player, new ModNetworking.DroneLinkPayload(this.getId()));
		if (falcon()) {
			// the pilot's body follows the camera, so the chunks and the drone stay with the pilot however far it flies
			RemoteView.begin(player, this);
		}
	}

	private @Nullable ServerPlayer pilotPlayer() {
		if (pilot == null || !(this.level() instanceof ServerLevel level)) {
			return null;
		}
		return level.getServer().getPlayerList().getPlayer(pilot);
	}

	/** The pilot lets go; the drone hovers where it is. */
	public void release(@Nullable ServerPlayer player, boolean message) {
		if (pilot == null) {
			return;
		}
		pilot = null;
		inKeys = 0;
		inFwd = 0.0F;
		inStrafe = 0.0F;
		inUp = 0.0F;
		latched = 0;
		this.entityData.set(DATA_PILOTED, false);
		if (player != null) {
			ServerPlayNetworking.send(player, new ModNetworking.DroneLinkPayload(-1));
			if (message) {
				player.sendOverlayMessage(Component.translatable(falcon() ? "message.militarymod.drone_released_falcon" : "message.militarymod.drone_released")
					.withStyle(ChatFormatting.YELLOW));
			}
			if (falcon()) {
				RemoteView.end(player);
			}
		}
		if (falcon()) {
			this.entityData.set(DATA_HOME, BlockPos.ZERO);
			if (this.level() instanceof ServerLevel level && !this.isRemoved()) {
				keepLoaded(level);
			}
		}
	}

	/** Nobody is near an unpiloted falcon far away: a chunk ticket keeps it flying (and eventually burning out) there. */
	private void keepLoaded(ServerLevel level) {
		level.getChunkSource().addTicketWithRadius(TicketType.PORTAL, ChunkPos.containing(this.blockPosition()), 2);
	}

	@Override
	public void remove(Entity.RemovalReason reason) {
		// the pilot must not keep looking through a camera that no longer exists
		if (pilot != null && !this.level().isClientSide()) {
			release(pilotPlayer(), false);
		}
		super.remove(reason);
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (!(player instanceof ServerPlayer sp)) {
			return InteractionResult.SUCCESS;
		}
		boolean mine = owner == null || owner.equals(player.getUUID());
		if (!mine) {
			sp.sendOverlayMessage(Component.translatable("message.militarymod.drone_not_yours").withStyle(ChatFormatting.RED));
			return InteractionResult.SUCCESS;
		}
		if (player.isSecondaryUseActive()) {
			release(sp, false);
			ItemStack stack = new ItemStack(item());
			if (!player.getInventory().add(stack)) {
				player.spawnAtLocation((ServerLevel) this.level(), stack);
			}
			this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 0.8F, 1.2F);
			this.discard();
			return InteractionResult.SUCCESS;
		}
		if (battery() <= 0) {
			sp.sendOverlayMessage(Component.translatable("message.militarymod.drone_empty").withStyle(ChatFormatting.RED));
		} else {
			takeControl(sp);
		}
		return InteractionResult.SUCCESS;
	}

	// ------------------------------------------------------------------ flight (server)

	private Vec3 wish(int keys) {
		double f = Mth.clamp((has(keys, KEY_FORWARD) ? 1 : 0) - (has(keys, KEY_BACK) ? 1 : 0) + inFwd, -1.0, 1.0);
		double s = Mth.clamp((has(keys, KEY_LEFT) ? 1 : 0) - (has(keys, KEY_RIGHT) ? 1 : 0) + inStrafe, -1.0, 1.0);
		double u = Mth.clamp((has(keys, KEY_UP) ? 1 : 0) - (has(keys, KEY_DOWN) ? 1 : 0) + inUp, -1.0, 1.0);
		double yaw = Math.toRadians(inYaw);
		Vec3 forward = kamikaze() ? Vec3.directionFromRotation(inPitch, inYaw) : new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw));
		Vec3 left = new Vec3(Math.cos(yaw), 0.0, Math.sin(yaw));
		double speed = kamikaze() ? 0.8 : 0.45;
		if (has(keys, KEY_BOOST)) {
			speed *= kamikaze() ? 1.4 : 1.6;
		}
		Vec3 flat = forward.scale(f).add(left.scale(s));
		if (flat.lengthSqr() > 1.0) {
			flat = flat.normalize();
		}
		return flat.scale(speed).add(0.0, u * (kamikaze() ? 0.4 : 0.3), 0.0);
	}

	private static boolean has(int keys, int bit) {
		return (keys & bit) != 0;
	}

	@Override
	public void travel(Vec3 input) {
		if (falcon()) {
			flyFalcon();
			return;
		}
		Vec3 v = this.getDeltaMovement();
		if (battery() <= 0) {
			v = new Vec3(v.x * 0.97, Math.max(v.y - 0.05, -1.2), v.z * 0.97);
		} else {
			Vec3 target = pilot != null ? wish(inKeys) : Vec3.ZERO;
			v = v.add(target.subtract(v).scale(pilot != null ? 0.14 : 0.08));
		}
		Vec3 before = v;
		// the move zeroes the parts of the velocity that run into something; the kamikaze judges by the speed before
		this.setDeltaMovement(v);
		this.move(MoverType.SELF, v);
		if (this.level() instanceof ServerLevel level && kamikaze() && this.tickCount > ARMING_TICKS
			&& (this.horizontalCollision || this.verticalCollision) && before.length() > 0.12) {
			detonate(level);
		}
	}

	/**
	 * Fixed-wing flight: the drone always flies along its nose. The pilot's view is the wished heading, the drone
	 * follows it at a limited turn rate (the faster, the wider the turns); W boosts, S brakes. Without a pilot it
	 * circles at a low speed and keeps its height above the ground.
	 */
	private void flyFalcon() {
		float yaw = this.getYRot();
		float pitch = this.getXRot();
		double target;
		float wantYaw = yaw;
		float wantPitch = pitch;
		double accel = 0.07;
		boolean locked = launchTicks > 0;
		boolean loiter = false;
		if (battery() <= 0) {
			// out of fuel: it just falls (the next server tick detonates it)
			Vec3 fall = this.getDeltaMovement().add(0.0, -0.08, 0.0);
			this.setDeltaMovement(fall);
			this.move(MoverType.SELF, fall);
			return;
		}
		if (locked) {
			launchTicks--;
			target = FALCON_CRUISE;
			accel = 0.12;
		} else if (pilot != null) {
			wantYaw = inYaw;
			wantPitch = Mth.clamp(inPitch, -85.0F, 85.0F);
			// W or sprint boost, S brakes; a radio's throttle blends between brake, cruise and boost
			double throttle = falconThrottle();
			target = throttle >= 0.0 ? Mth.lerp(throttle, FALCON_CRUISE, FALCON_BOOST) : Mth.lerp(-throttle, FALCON_CRUISE, FALCON_BRAKE);
		} else {
			loiter = true;
			target = FALCON_LOITER;
			wantYaw = yaw + 4.0F;
			wantPitch = loiterPitch();
		}
		// a falcon that lost its pilot sheds speed quickly, so it does not drift far beyond the radio range
		flightSpeed += Mth.clamp(target - flightSpeed, loiter ? -0.25 : -0.1, accel);
		if (!locked) {
			double fast = Mth.clamp((flightSpeed - FALCON_BRAKE) / (FALCON_BOOST - FALCON_BRAKE), 0.0, 1.0);
			float yawRate = loiter ? 4.0F : (float) Mth.lerp(fast, 9.5, 5.5);
			float pitchRate = (float) Mth.lerp(fast, 7.0, 4.0);
			yaw += Mth.clamp(Mth.wrapDegrees(wantYaw - yaw), -yawRate, yawRate);
			pitch += Mth.clamp(wantPitch - pitch, -pitchRate, pitchRate);
			pitch = Mth.clamp(pitch, -89.0F, 89.0F);
			this.setYRot(yaw);
			this.setXRot(pitch);
			this.setYHeadRot(yaw);
			this.setYBodyRot(yaw);
		}
		Vec3 v = Vec3.directionFromRotation(this.getXRot(), this.getYRot()).scale(flightSpeed);
		this.setDeltaMovement(v);
		this.move(MoverType.SELF, v);
		if (this.level() instanceof ServerLevel level && this.tickCount > FALCON_ARMING_TICKS
			&& (this.horizontalCollision || this.verticalCollision)) {
			detonate(level);
		}
	}

	/** Falcon: -1 (brake) to 1 (boost), from the keys and the radio's throttle. */
	private double falconThrottle() {
		double k = has(inKeys, KEY_FORWARD) || has(inKeys, KEY_BOOST) ? 1.0 : has(inKeys, KEY_BACK) ? -1.0 : 0.0;
		return Mth.clamp(k + inFwd, -1.0, 1.0);
	}

	/** Pitch that keeps a circling falcon between 10 and 40 blocks above the ground. */
	private float loiterPitch() {
		int ground = this.level().getHeight(Heightmap.Types.MOTION_BLOCKING, this.getBlockX(), this.getBlockZ());
		double above = this.getY() - ground;
		if (above < 10.0) {
			return -25.0F;
		}
		return above > 40.0 ? 10.0F : 0.0F;
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			rotorO = rotor;
			rotor += battery() > 0 ? (falcon() ? 90.0F : piloted() ? 70.0F : 45.0F) : 0.0F;
			if (falcon()) {
				rollO = roll;
				float turn = Mth.wrapDegrees(this.getYRot() - this.yRotO);
				roll += (Mth.clamp(-turn * 6.0F, -60.0F, 60.0F) - roll) * 0.25F;
			}
			return;
		}
		if (!(this.level() instanceof ServerLevel level)) {
			return;
		}
		serverTick(level);
	}

	private void serverTick(ServerLevel level) {
		int battery = battery();
		if (battery > 0) {
			battery -= pilot != null && (has(inKeys, KEY_BOOST) || falcon() && falconThrottle() > 0.5) ? 2 : 1;
			this.entityData.set(DATA_BATTERY, Math.max(0, battery));
		}
		if (markCooldown > 0) {
			markCooldown--;
		}
		ServerPlayer p = pilotPlayer();
		if (pilot != null) {
			checkLink(level, p);
			p = pilotPlayer();
		}
		if (p != null) {
			if (!falcon()) {
				float t = 0.5F;
				this.setYRot(Mth.rotLerp(t, this.getYRot(), inYaw));
				this.setYHeadRot(this.getYRot());
				this.setYBodyRot(this.getYRot());
				this.setXRot(kamikaze() ? Mth.rotLerp(t, this.getXRot(), inPitch) : 0.0F);
			}
			int once = inKeys | latched;
			latched = 0;
			if (has(once, KEY_EXIT)) {
				release(p, true);
			} else if (has(once, KEY_FIRE)) {
				if (armed()) {
					if (this.tickCount > (falcon() ? FALCON_ARMING_TICKS : ARMING_TICKS)) {
						detonate(level);
						return;
					}
				} else if (markCooldown <= 0) {
					markCooldown = 15;
					mark(level, p);
				}
			}
		}
		if (battery() <= 0) {
			if (armed()) {
				detonate(level);
				return;
			}
			if (this.onGround() || this.isInWater()) {
				level.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 0.2, this.getZ(), 8, 0.2, 0.1, 0.2, 0.02);
				level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, 0.4F, 1.6F);
				this.discard();
				return;
			}
		}
		if (falcon()) {
			if (pilot == null && this.tickCount % 40 == 0) {
				keepLoaded(level);
			}
			falconEffects(level);
		} else if (this.tickCount % 12 == 0 && battery() > 0) {
			level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.BEE_LOOP, SoundSource.NEUTRAL, piloted() ? 0.5F : 0.3F, 1.5F);
		}
	}

	/** Booster flame after the launch, a hot exhaust when the pilot boosts, and the engine drone. */
	private void falconEffects(ServerLevel level) {
		Vec3 back = this.position().subtract(this.getLookAngle().scale(0.9));
		if (launchTicks > 0) {
			level.sendParticles(ParticleTypes.FLAME, back.x, back.y, back.z, 4, 0.08, 0.08, 0.08, 0.03);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, back.x, back.y, back.z, 2, 0.1, 0.1, 0.1, 0.01);
		} else if (pilot != null && falconThrottle() > 0.5 && battery() > 0) {
			level.sendParticles(ParticleTypes.FLAME, back.x, back.y, back.z, 1, 0.04, 0.04, 0.04, 0.01);
		}
		if (this.tickCount % 6 == 0 && battery() > 0) {
			level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.BEE_LOOP_AGGRESSIVE, SoundSource.NEUTRAL, 1.2F, launchTicks > 0 ? 0.9F : 0.6F);
		}
	}

	/** Pilot gone, hurt, too far away or no longer sending? Then the link breaks. */
	private void checkLink(ServerLevel level, @Nullable ServerPlayer p) {
		if (p == null || p.isRemoved() || !p.isAlive() || p.level() != level) {
			release(p, false);
			return;
		}
		if (p.getHealth() < pilotHealth - 0.01F) {
			release(p, true);
			return;
		}
		pilotHealth = p.getHealth();
		if (level.getGameTime() - inputTick > INPUT_TIMEOUT) {
			release(p, false);
			return;
		}
		double d = linkDistance(p);
		if (d > range()) {
			p.sendOverlayMessage(Component.translatable("message.militarymod.drone_signal_lost").withStyle(ChatFormatting.RED));
			release(p, false);
		} else if (d > range() * 0.8 && !warned) {
			warned = true;
			p.sendOverlayMessage(Component.translatable("message.militarymod.drone_signal_weak").withStyle(ChatFormatting.GOLD));
		} else if (d < range() * 0.7) {
			warned = false;
		}
	}

	/** Reconnaissance: whatever the camera looks at gets marked, spotted for everybody and copied to the target designator. */
	private void mark(ServerLevel level, ServerPlayer p) {
		Vec3 from = this.getEyePosition();
		Vec3 dir = Vec3.directionFromRotation(inPitch, inYaw);
		Vec3 to = from.add(dir.scale(MARK_RANGE));
		BlockHitResult block = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		if (block.getType() != HitResult.Type.MISS) {
			to = block.getLocation();
		}
		EntityHitResult hit = ProjectileUtil.getEntityHitResult(level, this, from, to, new AABB(from, to).inflate(1.0),
			e -> e != this && e != p && e instanceof LivingEntity && e.isAlive() && !e.isSpectator(), 0.4F);
		Vec3 aim;
		Component what;
		if (hit != null) {
			aim = hit.getEntity().position();
			what = hit.getEntity().getDisplayName();
			if (hit.getEntity() instanceof LivingEntity living) {
				living.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200, 0, false, false));
			}
		} else if (block.getType() != HitResult.Type.MISS) {
			aim = block.getLocation();
			what = Component.translatable("message.militarymod.drone_ground");
		} else {
			p.sendOverlayMessage(Component.translatable("message.militarymod.drone_no_target").withStyle(ChatFormatting.RED));
			return;
		}
		BlockPos target = BlockPos.containing(aim);
		ItemStack designator = TargetDesignatorItem.find(p);
		if (designator != null) {
			designator.set(ModComponents.TARGET, target);
			p.getInventory().setChanged();
		}
		p.sendOverlayMessage(Component.translatable(designator != null ? "message.militarymod.drone_marked" : "message.militarymod.drone_marked_free",
			what, target.getX(), target.getY(), target.getZ(), (int) aim.distanceTo(p.position())).withStyle(ChatFormatting.GREEN));
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.8F, 1.8F);
	}

	/** Kamikaze drone and falcon: the warhead goes off. */
	private void detonate(ServerLevel level) {
		if (exploded) {
			return;
		}
		exploded = true;
		release(pilotPlayer(), false);
		level.explode(this, this.getX(), this.getY(), this.getZ(), warheadPower(), false, Level.ExplosionInteraction.MOB);
		this.discard();
	}

	// ------------------------------------------------------------------ misc behaviour

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (this.level() instanceof ServerLevel level) {
			if (armed()) {
				detonate(level);
			} else {
				level.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY(), this.getZ(), 10, 0.2, 0.1, 0.2, 0.02);
			}
		}
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("Battery", battery());
		if (owner != null) {
			output.store("Owner", UUIDUtil.CODEC, owner);
		}
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.entityData.set(DATA_BATTERY, input.getIntOr("Battery", maxBattery()));
		owner = input.read("Owner", UUIDUtil.CODEC).orElse(null);
	}

	@Override
	public boolean removeWhenFarAway(double distSqr) {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean canBreatheUnderwater() {
		return true;
	}

	@Override
	public boolean isAffectedByPotions() {
		return false;
	}

	@Override
	public boolean causeFallDamage(double fallDistance, float damageModifier, DamageSource damageSource) {
		return false;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		double range = falcon() ? 220.0 : 160.0;
		return distance < range * range;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.ANVIL_PLACE;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.GENERIC_EXPLODE.value();
	}

	@Override
	protected float getSoundVolume() {
		return 0.4F;
	}

	/** Item this drone folds back into. */
	public Item item() {
		return falcon() ? ModItems.FALCON_DRONE : kamikaze() ? ModItems.KAMIKAZE_DRONE : ModItems.RECON_DRONE;
	}
}
