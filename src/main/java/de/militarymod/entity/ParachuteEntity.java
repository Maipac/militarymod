package de.militarymod.entity;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A round parachute with a person or a crate hanging under it. A person who leaves a transport plane in the air (or uses the
 * parachute pack) is put into one a moment later; the player steers it with the mouse (the canopy turns towards where they look),
 * W glides faster and sinks quicker, S brakes. A crate keeps its course and puts its cargo down when it touches the ground:
 * the item is used there as if the pilot had put it down, so a vehicle simply stands in the field afterwards.
 */
public class ParachuteEntity extends Mob {
	public static final int KIND_PERSON = 0;
	public static final int KIND_CRATE = 1;
	private static final double SINK = 0.2;
	private static final double SINK_FAST = 0.27;
	private static final double SINK_SLOW = 0.12;
	private static final double GLIDE = 0.16;
	private static final double GLIDE_FAST = 0.42;
	private static final double GLIDE_SLOW = 0.05;
	/** Below this height above the ground the rider may cut away (leave the parachute). */
	private static final double CUT_AWAY = 2.5;

	private static final EntityDataAccessor<Integer> DATA_KIND = SynchedEntityData.defineId(ParachuteEntity.class, EntityDataSerializers.INT);

	/** Parachutes that open a moment after the jump: (dimension, entity, ticks left). */
	private static final List<Pending> PENDING = new ArrayList<>();

	private record Pending(ResourceKey<Level> dimension, UUID id, int[] ticks) {}

	private ItemStack cargo = ItemStack.EMPTY;
	private @Nullable UUID dropper;
	private int emptyTicks;

	public ParachuteEntity(EntityType<? extends ParachuteEntity> type, Level level) {
		super(type, level);
		this.setNoGravity(true);
		this.setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes()
			.add(Attributes.MAX_HEALTH, 20.0)
			.add(Attributes.MOVEMENT_SPEED, 0.2)
			.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
			.add(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 1.0);
	}

	/** Called once at start-up: opens the parachutes that were waiting for their delay. */
	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (PENDING.isEmpty()) {
				return;
			}
			Iterator<Pending> it = PENDING.iterator();
			while (it.hasNext()) {
				Pending p = it.next();
				if (--p.ticks[0] > 0) {
					continue;
				}
				it.remove();
				ServerLevel level = server.getLevel(p.dimension);
				if (level != null && level.getEntity(p.id) instanceof LivingEntity jumper) {
					open(level, jumper);
				}
			}
		});
	}

	/** The jumper opens a parachute in {@code delay} ticks (if they are still falling by then); until then they fall with {@code motion}. */
	public static void deployLater(LivingEntity jumper, int delay, Vec3 motion) {
		if (!(jumper.level() instanceof ServerLevel level)) {
			return;
		}
		jumper.setDeltaMovement(motion);
		jumper.needsSync = true;
		PENDING.add(new Pending(level.dimension(), jumper.getUUID(), new int[] {Math.max(1, delay)}));
	}

	/** Puts the jumper into a parachute right now. Returns false if they are on the ground, dead or already in a vehicle. */
	public static boolean open(ServerLevel level, LivingEntity jumper) {
		if (!jumper.isAlive() || jumper.isPassenger() || jumper.onGround() || jumper.isInWater() || jumper.isFallFlying()) {
			return false;
		}
		ParachuteEntity chute = de.militarymod.entity.ModEntities.PARACHUTE.create(level, EntitySpawnReason.TRIGGERED);
		if (chute == null) {
			return false;
		}
		chute.snapTo(jumper.getX(), jumper.getY(), jumper.getZ(), jumper.getYRot(), 0.0F);
		Vec3 v = jumper.getDeltaMovement();
		chute.setDeltaMovement(v.x, Math.max(v.y, -0.7), v.z);
		level.addFreshEntity(chute);
		if (!jumper.startRiding(chute, true, false)) {
			chute.discard();
			return false;
		}
		jumper.resetFallDistance();
		chute.playSound(SoundEvents.WOOL_PLACE, 2.0F, 0.5F);
		chute.playSound(SoundEvents.PHANTOM_FLAP, 1.6F, 0.6F);
		return true;
	}

	/** Pushes a stack of cargo out under a parachute. */
	public static void dropCargo(ServerLevel level, Vec3 at, float yaw, Vec3 motion, ItemStack stack, @Nullable UUID dropper) {
		ParachuteEntity chute = de.militarymod.entity.ModEntities.PARACHUTE.create(level, EntitySpawnReason.TRIGGERED);
		if (chute == null) {
			level.addFreshEntity(new ItemEntity(level, at.x, at.y, at.z, stack));
			return;
		}
		chute.snapTo(at.x, at.y, at.z, yaw, 0.0F);
		chute.entityData.set(DATA_KIND, KIND_CRATE);
		chute.cargo = stack;
		chute.dropper = dropper;
		chute.setDeltaMovement(motion.x, Math.min(motion.y, -0.3), motion.z);
		level.addFreshEntity(chute);
		chute.playSound(SoundEvents.WOOL_PLACE, 2.0F, 0.5F);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_KIND, KIND_PERSON);
	}

	public int kind() {
		return this.entityData.get(DATA_KIND);
	}

	// ------------------------------------------------------------------ riding

	@Override
	public @Nullable LivingEntity getControllingPassenger() {
		return this.getFirstPassenger() instanceof Player p ? p : null;
	}

	@Override
	protected boolean canAddPassenger(Entity passenger) {
		return this.getPassengers().isEmpty() && kind() == KIND_PERSON;
	}

	@Override
	protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
		// the harness: the passenger's feet hang at the parachute's position (the vehicle attachment of a person is 0.6 above the feet)
		return new Vec3(0.0, 0.6, 0.0);
	}

	@Override
	protected void tickRidden(Player controller, Vec3 riddenInput) {
		super.tickRidden(controller, riddenInput);
		this.yBodyRot = this.yHeadRot = this.getYRot();
	}

	@Override
	protected Vec3 getRiddenInput(Player controller, Vec3 selfInput) {
		return new Vec3(controller.xxa, 0.0, controller.zza);
	}

	/** Called by the mixin that keeps a rider in the harness: only close to the ground they may cut away. */
	public boolean mayLeave(Player player) {
		return this.onGround() || groundWithin(CUT_AWAY);
	}

	private boolean groundWithin(double blocks) {
		return !this.level().noCollision(this, this.getBoundingBox().expandTowards(0.0, -blocks, 0.0));
	}

	// ------------------------------------------------------------------ flight

	@Override
	public void travel(Vec3 input) {
		Vec3 dir = Vec3.directionFromRotation(0.0F, this.getYRot());
		double glide = kind() == KIND_CRATE ? 0.0 : GLIDE * 0.5;
		double sink = SINK;
		LivingEntity rider = getControllingPassenger();
		if (rider instanceof Player player) {
			// the canopy turns towards where the player looks; W glides, S brakes
			this.setYRot(Mth.approachDegrees(this.getYRot(), player.getYRot(), 4.0F));
			dir = Vec3.directionFromRotation(0.0F, this.getYRot());
			glide = GLIDE;
			if (input.z > 0) {
				glide = GLIDE_FAST;
				sink = SINK_FAST;
			} else if (input.z < 0) {
				glide = GLIDE_SLOW;
				sink = SINK_SLOW;
			}
		}
		Vec3 v = this.getDeltaMovement();
		// the speed the jumper had decays into the glide: the opening shock
		double hx = v.x + (dir.x * glide - v.x) * 0.06;
		double hz = v.z + (dir.z * glide - v.z) * 0.06;
		double vy = v.y + (-sink - v.y) * 0.12;
		Vec3 motion = new Vec3(hx, vy, hz);
		this.move(MoverType.SELF, motion);
		this.setDeltaMovement(motion);
		this.resetFallDistance();
		this.yBodyRot = this.yHeadRot = this.getYRot();
		for (Entity e : this.getPassengers()) {
			e.resetFallDistance();
		}
	}

	@Override
	public void tick() {
		super.tick();
		if (!(this.level() instanceof ServerLevel level)) {
			return;
		}
		if (kind() == KIND_PERSON && !this.isVehicle()) {
			// the rider is gone (landed, died, or logged out): the empty canopy drifts down and vanishes
			if (++emptyTicks > 40) {
				this.discard();
			}
			return;
		}
		emptyTicks = 0;
		if (this.tickCount > 8 && (this.onGround() || this.isInWater() || groundWithin(0.25))) {
			touchDown(level);
		}
	}

	private void touchDown(ServerLevel level) {
		Vec3 p = this.position();
		if (kind() == KIND_CRATE) {
			deliver(level);
		} else {
			this.ejectPassengers();
		}
		level.playSound(null, p.x, p.y, p.z, SoundEvents.WOOL_BREAK, net.minecraft.sounds.SoundSource.NEUTRAL, 1.5F, 0.7F);
		this.discard();
	}

	/** Uses the cargo where it landed, as if the pilot had put it down there; what cannot be put down is dropped. */
	private void deliver(ServerLevel level) {
		ServerPlayer owner = dropper == null ? null : level.getServer().getPlayerList().getPlayer(dropper);
		BlockPos feet = this.blockPosition();
		BlockPos ground = level.getBlockState(feet).isAir() || level.getBlockState(feet).canBeReplaced() ? feet.below() : feet;
		ItemStack stack = cargo.copy();
		int count = stack.getCount();
		cargo = ItemStack.EMPTY;
		boolean used = false;
		try {
			BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(ground).add(0.0, 0.5, 0.0), Direction.UP, ground, false);
			InteractionResult result = stack.getItem().useOn(new CargoContext(level, owner, stack, hit));
			used = result.consumesAction();
		} catch (RuntimeException e) {
			de.militarymod.MilitaryMod.LOGGER.warn("Cargo {} could not be put down: {}", stack, e.toString());
		}
		Vec3 at = this.position();
		if (used && owner != null) {
			owner.sendOverlayMessage(Component.translatable("message.militarymod.transport_cargo_landed", stack.getHoverName(), (int) at.x, (int) at.z).withStyle(ChatFormatting.GREEN));
		}
		int rest = used ? count - 1 : count;
		if (rest > 0) {
			ItemStack left = stack.copyWithCount(rest);
			level.addFreshEntity(new ItemEntity(level, at.x, at.y + 0.5, at.z, left));
		}
	}

	/** The use context of a parachuted stack: nobody holds it. */
	private static final class CargoContext extends UseOnContext {
		CargoContext(Level level, @Nullable Player player, ItemStack stack, BlockHitResult hit) {
			super(level, player, InteractionHand.MAIN_HAND, stack, hit);
		}
	}

	// ------------------------------------------------------------------ misc behaviour

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		// only the void kills it: the canopy is not a target
		return source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && super.hurtServer(level, source, damage);
	}

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	/** The canopy has no hull to show. */
	@Override
	public boolean showVehicleHealth() {
		return false;
	}

	@Override
	public boolean removeWhenFarAway(double distSqr) {
		return false;
	}

	@Override
	public boolean isAffectedByPotions() {
		return false;
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		return InteractionResult.PASS;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 256.0 * 256.0;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("Kind", kind());
		if (!cargo.isEmpty()) {
			output.store("Cargo", ItemStack.CODEC, cargo);
		}
		if (dropper != null) {
			output.putString("Dropper", dropper.toString());
		}
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.entityData.set(DATA_KIND, input.getIntOr("Kind", KIND_PERSON));
		cargo = input.read("Cargo", ItemStack.CODEC).orElse(ItemStack.EMPTY);
		dropper = input.getString("Dropper").map(s -> {
			try {
				return UUID.fromString(s);
			} catch (IllegalArgumentException e) {
				return null;
			}
		}).orElse(null);
	}
}
