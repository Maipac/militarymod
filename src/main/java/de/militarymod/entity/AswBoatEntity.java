package de.militarymod.entity;

import de.militarymod.item.ModItems;
import de.militarymod.item.TargetMemoryItem;
import de.militarymod.team.Team;
import de.militarymod.team.Teams;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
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
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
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
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The anti-submarine boat: a fast escort of 26 blocks with an active sonar, two triple torpedo mounts and a rack of naval mines
 * at the stern. Without a crew it does its job on its own: it keeps station beside the nearest friendly aircraft carrier
 * (a carrier of the owner or the team), pings for submarines and fires its torpedoes at every foreign one it hears. With a crew
 * the captain steers (W / S throttle, A / D rudder), left-click fires the selected weapon, V switches between torpedoes and
 * mines, H sends an extra ping.
 *
 * <p>The boat is driven by the server (like the submarine); its own origin is the keel, the waterline is {@link #DRAFT} above it.
 */
public class AswBoatEntity extends Mob implements HullOwner, Owned, Crewed {
	public static final double LENGTH = 26.0;
	public static final double BEAM = 5.0;
	/** The keel hangs this deep below the waterline. */
	public static final double DRAFT = 1.6;
	public static final int SEATS = 2;
	public static final int TORPEDOES = 6;
	public static final int MINES = 8;
	/** Range of the sonar in blocks (a submarine that lies still under water is heard from half of it, see {@link SubmarineEntity#noise}). */
	public static final double SONAR_RANGE = 240.0;
	/** A torpedo is fired at a contact closer than this. */
	private static final double FIRE_RANGE = 190.0;
	private static final int FIRE_INTERVAL = 50;

	/** Client -> server actions (the same numbers as the submarine's, see {@link de.militarymod.network.ModNetworking.SubmarineControlPayload}). */
	public static final int ACTION_FIRE = 0;
	public static final int ACTION_SWITCH = 1;
	public static final int ACTION_PING = 2;
	/** Pick the next submarine the sonar hears as the target of the torpedoes. */
	public static final int ACTION_LOCK = 3;

	private static final double MAX_SPEED = 0.52;
	private static final float TURN = 2.0F;

	/** Where the eyes of the crew are: both in the bridge. */
	private static final Vec3[] SEAT_EYES = {new Vec3(0.0, 5.4, 3.4), new Vec3(0.0, 5.4, 0.8)};

	/** The boxes of the hull (see {@link ShipPart}), measured from the keel: the hull up to the deck and the bridge. */
	private static final ShipEntity.Piece[] PIECES = {
		new ShipEntity.Piece(0, -10.5, 2.0, 2.5, 3.4),
		new ShipEntity.Piece(0, -5.5, 2.5, 2.5, 3.4),
		new ShipEntity.Piece(0, -0.5, 2.5, 2.5, 3.4),
		new ShipEntity.Piece(0, 4.5, 2.5, 2.5, 3.4),
		new ShipEntity.Piece(0, 9.0, 2.0, 2.0, 3.4),
		new ShipEntity.Piece(0, 12.2, 1.1, 1.2, 3.4),
		new ShipEntity.Piece(0, 2.2, 1.8, 3.0, 6.2)
	};

	private static final EntityDataAccessor<Integer> DATA_TORPEDOES = SynchedEntityData.defineId(AswBoatEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_MINES = SynchedEntityData.defineId(AswBoatEntity.class, EntityDataSerializers.INT);
	/** 0 torpedoes, 1 mines. */
	private static final EntityDataAccessor<Integer> DATA_SELECTED = SynchedEntityData.defineId(AswBoatEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<java.util.Optional<BlockPos>> DATA_TARGET = SynchedEntityData.defineId(AswBoatEntity.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
	private static final EntityDataAccessor<Float> DATA_SPEED = SynchedEntityData.defineId(AswBoatEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DATA_THROTTLE = SynchedEntityData.defineId(AswBoatEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Integer> DATA_RELOAD = SynchedEntityData.defineId(AswBoatEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_SEAT_0 = SynchedEntityData.defineId(AswBoatEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_SEAT_1 = SynchedEntityData.defineId(AswBoatEntity.class, EntityDataSerializers.INT);
	@SuppressWarnings("unchecked")
	private static final EntityDataAccessor<Integer>[] DATA_SEAT = new EntityDataAccessor[] {DATA_SEAT_0, DATA_SEAT_1};
	/** Distance of the nearest foreign submarine the sonar hears, or -1. */
	private static final EntityDataAccessor<Integer> DATA_SONAR_DIST = SynchedEntityData.defineId(AswBoatEntity.class, EntityDataSerializers.INT);
	/** Minecraft yaw of that contact. */
	private static final EntityDataAccessor<Float> DATA_SONAR_YAW = SynchedEntityData.defineId(AswBoatEntity.class, EntityDataSerializers.FLOAT);
	/** Bit 0: a foreign mine close by, bit 1: a foreign torpedo in the water. */
	private static final EntityDataAccessor<Integer> DATA_SONAR_FLAGS = SynchedEntityData.defineId(AswBoatEntity.class, EntityDataSerializers.INT);
	/** Distance of the submarine the crew has picked, or -1 while the torpedoes choose for themselves. */
	private static final EntityDataAccessor<Integer> DATA_LOCK_DIST = SynchedEntityData.defineId(AswBoatEntity.class, EntityDataSerializers.INT);
	/** Minecraft yaw of the picked submarine. */
	private static final EntityDataAccessor<Float> DATA_LOCK_YAW = SynchedEntityData.defineId(AswBoatEntity.class, EntityDataSerializers.FLOAT);
	/** Its number among the submarines heard, as number * 100 + how many; 0 while the sonar has lost it for a moment. */
	private static final EntityDataAccessor<Integer> DATA_LOCK_NUMBER = SynchedEntityData.defineId(AswBoatEntity.class, EntityDataSerializers.INT);
	/** 0 holds position, 1 escorts a carrier, 2 hunts a submarine (what the boat does by itself). */
	private static final EntityDataAccessor<Integer> DATA_MODE = SynchedEntityData.defineId(AswBoatEntity.class, EntityDataSerializers.INT);

	private @Nullable UUID owner;
	private float throttle;
	private double speed;
	private float rudder;
	private int engineSound;
	private int fireSide;
	private int fireSlot;
	private @Nullable DamageSource lastHitSource;
	private long lastHitTick = -1L;
	private float lastHitDamage;
	private final ShipPart[] parts = new ShipPart[PIECES.length];
	// the boat's own mind
	private List<Sonar.Contact> contacts = List.of();
	private @Nullable UUID hunted;
	private int huntLost;
	// the submarine picked by the crew: it stays the target of every torpedo until it is lost for good or released
	private static final int LOCK_HOLD = 5 * Sonar.PING_INTERVAL;
	private @Nullable UUID lockId;
	private final List<UUID> lockOrder = new ArrayList<>();
	private int lockSeen;
	private @Nullable UUID escort;
	private int escortSearch;
	private int blocked;
	private int detour;
	private int mineCooldown;
	/** Client: the angle of the radar antenna's last frame, and of the propellers. */
	public float propeller;
	public float propellerO;

	public AswBoatEntity(EntityType<? extends AswBoatEntity> type, Level level) {
		super(type, level);
		this.setPersistenceRequired();
		this.setNoGravity(true);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes()
			.add(Attributes.MAX_HEALTH, 200.0)
			.add(Attributes.ARMOR, 6.0)
			.add(Attributes.ARMOR_TOUGHNESS, 2.0)
			.add(Attributes.MOVEMENT_SPEED, 0.2)
			.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
			.add(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 1.0)
			.add(Attributes.CAMERA_DISTANCE, 20.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_TORPEDOES, 0);
		builder.define(DATA_MINES, 0);
		builder.define(DATA_SELECTED, 0);
		builder.define(DATA_TARGET, java.util.Optional.empty());
		builder.define(DATA_SPEED, 0.0F);
		builder.define(DATA_THROTTLE, 0.0F);
		builder.define(DATA_RELOAD, 0);
		for (EntityDataAccessor<Integer> seat : DATA_SEAT) {
			builder.define(seat, -1);
		}
		builder.define(DATA_SONAR_DIST, -1);
		builder.define(DATA_SONAR_YAW, 0.0F);
		builder.define(DATA_SONAR_FLAGS, 0);
		builder.define(DATA_MODE, 0);
		builder.define(DATA_LOCK_DIST, -1);
		builder.define(DATA_LOCK_YAW, 0.0F);
		builder.define(DATA_LOCK_NUMBER, 0);
	}

	// ------------------------------------------------------------------ state for HUD and renderer

	public int torpedoes() {
		return this.entityData.get(DATA_TORPEDOES);
	}

	public int mines() {
		return this.entityData.get(DATA_MINES);
	}

	public boolean minesSelected() {
		return this.entityData.get(DATA_SELECTED) == 1;
	}

	public @Nullable BlockPos target() {
		return this.entityData.get(DATA_TARGET).orElse(null);
	}

	public float speedNow() {
		return this.entityData.get(DATA_SPEED);
	}

	public float throttle() {
		return this.entityData.get(DATA_THROTTLE);
	}

	public int reload() {
		return this.entityData.get(DATA_RELOAD);
	}

	/** Distance of the nearest foreign submarine on the sonar, or -1. */
	public int sonarDistance() {
		return this.entityData.get(DATA_SONAR_DIST);
	}

	public float sonarYaw() {
		return this.entityData.get(DATA_SONAR_YAW);
	}

	/** Distance of the submarine picked as target, or -1. */
	public int lockDistance() {
		return this.entityData.get(DATA_LOCK_DIST);
	}

	public float lockYaw() {
		return this.entityData.get(DATA_LOCK_YAW);
	}

	/** number * 100 + how many submarines are heard, 0 while the picked one is out of earshot. */
	public int lockNumber() {
		return this.entityData.get(DATA_LOCK_NUMBER);
	}

	public boolean sonarMine() {
		return (this.entityData.get(DATA_SONAR_FLAGS) & Sonar.FLAG_MINE) != 0;
	}

	public boolean sonarTorpedo() {
		return (this.entityData.get(DATA_SONAR_FLAGS) & Sonar.FLAG_TORPEDO) != 0;
	}

	/** The submarine on the sonar display is one of ours. */
	public boolean sonarFriendly() {
		return (this.entityData.get(DATA_SONAR_FLAGS) & Sonar.FLAG_FRIENDLY) != 0;
	}

	public int mode() {
		return this.entityData.get(DATA_MODE);
	}

	public int seatOf(Entity passenger) {
		int id = passenger.getId();
		for (int i = 0; i < SEATS; i++) {
			if (this.entityData.get(DATA_SEAT[i]) == id) {
				return i;
			}
		}
		return -1;
	}

	public @Nullable Entity occupant(int seat) {
		int id = this.entityData.get(DATA_SEAT[seat]);
		if (id < 0) {
			return null;
		}
		for (Entity e : this.getPassengers()) {
			if (e.getId() == id) {
				return e;
			}
		}
		return null;
	}

	public @Nullable ServerPlayer captain() {
		return occupant(0) instanceof ServerPlayer p ? p : null;
	}

	@Override
	public @Nullable UUID owner() {
		return owner;
	}

	public void setOwner(@Nullable UUID owner) {
		this.owner = owner;
	}

	@Override
	public @Nullable Team team() {
		for (Entity p : this.getPassengers()) {
			Team t = Teams.of(p);
			if (t != null) {
				return t;
			}
		}
		return owner != null && this.level().getServer() != null ? Teams.ofPlayer(this.level().getServer(), owner) : null;
	}

	private boolean canUse(Player player) {
		Team mine = owner != null && this.level().getServer() != null ? Teams.ofPlayer(this.level().getServer(), owner) : null;
		return owner == null || owner.equals(player.getUUID()) || Teams.isFriend(mine, player);
	}

	// ------------------------------------------------------------------ hull boxes

	@Override
	public ShipEntity.Piece[] hullPieces() {
		return PIECES;
	}

	@Override
	public double hullDatum() {
		return 0.0;
	}

	@Override
	public void registerPart(int index, ShipPart part) {
		if (index >= 0 && index < parts.length) {
			parts[index] = part;
		}
	}

	private void placeParts() {
		for (ShipPart part : parts) {
			if (part != null && !part.isRemoved()) {
				part.place();
			}
		}
	}

	private void ensureParts(ServerLevel level) {
		for (int i = 0; i < parts.length; i++) {
			if (parts[i] != null && !parts[i].isRemoved()) {
				continue;
			}
			parts[i] = null;
			Vec3 at = toWorld(PIECES[i].x(), 0.0, PIECES[i].z());
			if (!level.isLoaded(BlockPos.containing(at))) {
				continue;
			}
			ShipPart part = ModEntities.SHIP_PART.create(level, EntitySpawnReason.TRIGGERED);
			if (part != null) {
				part.bind(this, i);
				level.addFreshEntity(part);
				parts[i] = part;
			}
		}
	}

	@Override
	public void remove(Entity.RemovalReason reason) {
		for (int i = 0; i < parts.length; i++) {
			if (parts[i] != null) {
				parts[i].discard();
				parts[i] = null;
			}
		}
		super.remove(reason);
	}

	/** Transforms a point of the boat's own frame (x to port, y above the keel, z to the bow) into the world. */
	public Vec3 toWorld(double x, double y, double z) {
		Vec3 flat = new Vec3(x, 0.0, z).yRot(-this.getYRot() * Mth.DEG_TO_RAD);
		return this.position().add(flat.x, y, flat.z);
	}

	// ------------------------------------------------------------------ soldiers as crew

	/** The levers of a soldier at the helm. */
	private final SeaHelm npcHelm = new SeaHelm();

	@Override
	public int crewSeats() {
		return SEATS;
	}

	@Override
	public @Nullable Entity helmsman() {
		return occupant(0);
	}

	@Override
	public boolean mayCommand(Player player) {
		return canUse(player);
	}

	@Override
	public void crewJoined(Player player) {
		if (owner == null) {
			owner = player.getUUID();
		}
	}

	@Override
	public boolean afloat() {
		return true;
	}

	@Override
	public double halfLength() {
		return LENGTH / 2.0;
	}

	@Override
	public double standoff() {
		return 40.0;
	}

	// ------------------------------------------------------------------ boarding and loading

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		InteractionResult crew = Crews.interact(this, player, hand);
		if (crew != null) {
			return crew;
		}
		if (this.level().isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		ItemStack held = player.getItemInHand(hand);
		if (!canUse(player)) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.ship_not_yours").withStyle(ChatFormatting.RED));
			return InteractionResult.SUCCESS;
		}
		if (!player.isSecondaryUseActive() && takeTargetFromMemory(player, false)) {
			return InteractionResult.SUCCESS;
		}
		if (held.is(Items.IRON_BLOCK) && this.getHealth() < this.getMaxHealth()) {
			this.heal(this.getMaxHealth() * 0.2F);
			held.consume(1, player);
			this.playSound(SoundEvents.ANVIL_USE, 1.0F, 0.9F);
		} else if (held.is(ModItems.TORPEDO)) {
			load(player, held, true);
		} else if (held.is(ModItems.SEA_MINE)) {
			load(player, held, false);
		} else if (held.isEmpty() && player.isSecondaryUseActive()) {
			packUp(player);
		} else if (!player.isSecondaryUseActive()) {
			if (this.getPassengers().size() >= SEATS) {
				player.sendOverlayMessage(Component.translatable("message.militarymod.ship_full_crew").withStyle(ChatFormatting.RED));
			} else {
				player.startRiding(this);
				player.sendOverlayMessage(Component.translatable("message.militarymod.asw_boarded",
					Component.translatable("message.militarymod.asw_seat." + Math.max(0, seatOf(player)))).withStyle(ChatFormatting.GREEN));
			}
		}
		return InteractionResult.SUCCESS;
	}

	private void load(Player player, ItemStack held, boolean torpedo) {
		int have = torpedo ? torpedoes() : mines();
		int room = (torpedo ? TORPEDOES : MINES) - have;
		if (room <= 0) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.ship_full").withStyle(ChatFormatting.RED));
			return;
		}
		int n = Math.min(room, held.getCount());
		this.entityData.set(torpedo ? DATA_TORPEDOES : DATA_MINES, have + n);
		held.consume(n, player);
		this.playSound(SoundEvents.PISTON_EXTEND, 1.0F, 0.6F);
		this.playSound(SoundEvents.IRON_TRAPDOOR_CLOSE, 1.0F, 0.5F);
		player.sendOverlayMessage(Component.translatable("message.militarymod.asw_loaded", torpedoes(), TORPEDOES, mines(), MINES).withStyle(ChatFormatting.GREEN));
	}

	/** A new target on the target memory the player carries is taken over (that click does nothing else). */
	private boolean takeTargetFromMemory(Player player, boolean quiet) {
		BlockPos stored = TargetMemoryItem.target(player);
		if (stored == null || stored.equals(target())) {
			return false;
		}
		this.entityData.set(DATA_TARGET, java.util.Optional.of(stored.immutable()));
		if (!quiet) {
			this.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 1.0F, 1.6F);
			player.sendOverlayMessage(Component.translatable("message.militarymod.ship_target_set", stored.getX(), stored.getZ(),
				(int) Math.sqrt(stored.distToCenterSqr(this.getX(), stored.getY() + 0.5, this.getZ()))).withStyle(ChatFormatting.GREEN));
		}
		return true;
	}

	private void packUp(Player player) {
		if (!this.getPassengers().isEmpty()) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.sub_crew_aboard").withStyle(ChatFormatting.RED));
			return;
		}
		if (this.getHealth() < this.getMaxHealth() * 0.5F) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.tank_too_damaged").withStyle(ChatFormatting.RED));
			return;
		}
		give(player, new ItemStack(ModItems.ASW_BOAT));
		if (torpedoes() > 0) {
			give(player, new ItemStack(ModItems.TORPEDO, torpedoes()));
		}
		if (mines() > 0) {
			give(player, new ItemStack(ModItems.SEA_MINE, mines()));
		}
		this.entityData.set(DATA_TORPEDOES, 0);
		this.entityData.set(DATA_MINES, 0);
		this.discard();
	}

	private void give(Player player, ItemStack stack) {
		if (!player.getInventory().add(stack)) {
			player.spawnAtLocation((ServerLevel) this.level(), stack);
		}
	}

	// ------------------------------------------------------------------ seats

	@Override
	public @Nullable LivingEntity getControllingPassenger() {
		return null;
	}

	@Override
	protected boolean canAddPassenger(Entity passenger) {
		return this.getPassengers().size() < SEATS;
	}

	@Override
	protected void addPassenger(Entity passenger) {
		super.addPassenger(passenger);
		if (!this.level().isClientSide()) {
			for (int i = 0; i < SEATS; i++) {
				if (occupant(i) == null) {
					this.entityData.set(DATA_SEAT[i], passenger.getId());
					break;
				}
			}
		}
	}

	@Override
	protected void removePassenger(Entity passenger) {
		int seat = seatOf(passenger);
		super.removePassenger(passenger);
		if (!this.level().isClientSide() && !this.isRemoved() && seat >= 0) {
			this.entityData.set(DATA_SEAT[seat], -1);
		}
	}

	@Override
	protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
		int seat = seatOf(passenger);
		if (seat < 0) {
			seat = Mth.clamp(this.getPassengers().indexOf(passenger), 0, SEATS - 1);
		}
		double eyeAboveSeat = passenger.getEyeHeight() - passenger.getVehicleAttachmentPoint(this).y;
		Vec3 eye = SEAT_EYES[seat].subtract(0.0, eyeAboveSeat, 0.0);
		return new Vec3(eye.x, eye.y, eye.z).yRot(-this.getYRot() * Mth.DEG_TO_RAD);
	}

	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
		double side = (Math.max(0, seatOf(passenger)) % 2 == 0 ? 1.0 : -1.0) * (BEAM / 2.0 + 1.5);
		Vec3 flat = new Vec3(side, 0.0, 2.0).yRot(-this.getYRot() * Mth.DEG_TO_RAD);
		double sea = seaLevel();
		double y = Double.isNaN(sea) ? this.getY() + DRAFT : sea + 0.2;
		return new Vec3(this.getX() + flat.x, y, this.getZ() + flat.z);
	}

	// ------------------------------------------------------------------ sailing

	@Override
	public void travel(Vec3 input) {
		if (!(this.level() instanceof ServerLevel level)) {
			return;
		}
		ServerPlayer captain = captain();
		float steer;
		if (captain != null) {
			Input keys = captain.getLastClientInput();
			if (keys.forward() && !keys.backward()) {
				throttle = Math.min(1.0F, throttle + 0.015F);
			} else if (keys.backward() && !keys.forward()) {
				throttle = Math.max(-0.3F, throttle - 0.025F);
			}
			steer = (keys.left() ? 1.0F : 0.0F) - (keys.right() ? 1.0F : 0.0F);
		} else {
			// a soldier at the helm follows his order, but on guard the boat still hunts by itself; with nobody there
			// the boat's own mind decides (or it lies still)
			SoldierEntity helmsman = npcDriver();
			Entity quarry = helmsman == null ? null : quarry(level);
			boolean hunting = helmsman != null && (helmsman.order() == SoldierEntity.Order.GUARD || helmsman.order() == SoldierEntity.Order.DEFEND) && quarry != null && quarry.isAlive();
			float[] mind;
			if (helmsman == null || hunting) {
				mind = think(level);
			} else {
				SeaHelm.Command command = npcHelm.steer(level, this, this, helmsman, MAX_SPEED, BEAM, Math.abs(speed),
					(x, z) -> openWater(x, z));
				mind = new float[] {command.throttle(), command.steer()};
			}
			throttle += (mind[0] - throttle) * 0.1F;
			steer = mind[1];
		}
		double sea = seaLevel();
		if (Double.isNaN(sea)) {
			speed = 0.0;
			throttle = 0.0F;
			this.setNoGravity(false);
			super.travel(Vec3.ZERO);
			return;
		}
		this.setNoGravity(true);
		double wanted = throttle * MAX_SPEED;
		speed += (wanted - speed) * (wanted > speed ? 0.025 : 0.04);
		if (Math.abs(speed) < 0.002 && wanted == 0.0) {
			speed = 0.0;
		}
		rudder += (steer - rudder) * 0.15F;
		double moving = Mth.clamp(Math.abs(speed) / (MAX_SPEED * 0.5), 0.0, 1.0);
		float yaw = this.getYRot() + (float) (-rudder * TURN * (0.2 + 0.8 * moving) * (speed < 0 ? -1.0 : 1.0));

		// the keel follows the water level
		double wantedY = sea - DRAFT;
		double dy = Mth.clamp((wantedY - this.getY()) * 0.3, -0.3, 0.3);
		Vec3 dir = Vec3.directionFromRotation(0.0F, yaw);
		Vec3 pos = this.position();
		Vec3 step = new Vec3(dir.x * speed, dy, dir.z * speed);
		if (step.lengthSqr() > 1.0E-8 && !hullClear(pos.add(step), yaw)) {
			if (hullClear(pos.add(0.0, step.y, 0.0), yaw)) {
				speed *= 0.4;
				throttle = Math.min(throttle, 0.0F);
				step = new Vec3(0.0, step.y, 0.0);
				blocked++;
			} else {
				speed *= 0.4;
				throttle = Math.min(throttle, 0.0F);
				step = Vec3.ZERO;
				blocked++;
				if (!hullClear(pos, yaw)) {
					yaw = this.getYRot();
				}
			}
		} else if (yaw != this.getYRot() && !hullClear(pos, yaw)) {
			yaw = this.getYRot();
		} else if (speed > 0.05) {
			blocked = 0;
		}
		this.setYRot(yaw);
		this.yBodyRot = this.yHeadRot = yaw;
		this.setDeltaMovement(step);
		this.move(MoverType.SELF, step);
		this.setDeltaMovement(Vec3.ZERO);
		this.resetFallDistance();
		setIfChanged(DATA_SPEED, (float) speed);
		setIfChanged(DATA_THROTTLE, throttle);
	}

	private void setIfChanged(EntityDataAccessor<Float> accessor, float value) {
		if (Math.abs(this.entityData.get(accessor) - value) > 0.01F) {
			this.entityData.set(accessor, value);
		}
	}

	/** Height of the water surface at the boat, or NaN when the middle of the hull is not in water. */
	private double seaLevel() {
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		int y = Mth.floor(this.getY() + DRAFT * 0.5);
		p.set(this.getBlockX(), y, this.getBlockZ());
		if (!this.level().getFluidState(p).is(FluidTags.WATER)) {
			return Double.NaN;
		}
		int top = this.level().getMaxY();
		while (y < top) {
			p.set(this.getBlockX(), y + 1, this.getBlockZ());
			if (!this.level().getFluidState(p).is(FluidTags.WATER)) {
				break;
			}
			y++;
		}
		p.set(this.getBlockX(), y, this.getBlockZ());
		FluidState fluid = this.level().getFluidState(p);
		return y + fluid.getHeight(this.level(), p);
	}

	private static final double[] PROBE_Z = {-12.8, -8.5, -4.5, -0.5, 3.5, 7.5, 11.0, 12.8};
	private static final double[] PROBE_X = {-1.9, 0.0, 1.9};
	private static final double[] PROBE_Y = {0.4, 2.6};

	/** Is the whole hull in free space at this place and course (water or air, no block in the way)? */
	private boolean hullClear(Vec3 pos, float yaw) {
		BlockPos.MutableBlockPos bp = new BlockPos.MutableBlockPos();
		for (double z : PROBE_Z) {
			double narrow = Math.abs(z) > 10.0 ? 0.4 : 1.0;
			for (double x : PROBE_X) {
				Vec3 o = new Vec3(x * narrow, 0.0, z).yRot(-yaw * Mth.DEG_TO_RAD);
				for (double y : PROBE_Y) {
					bp.set(Mth.floor(pos.x + o.x), Mth.floor(pos.y + y), Mth.floor(pos.z + o.z));
					if (!this.level().isLoaded(bp) || !this.level().getBlockState(bp).getCollisionShape(this.level(), bp).isEmpty()) {
						return false;
					}
				}
			}
		}
		return true;
	}

	/** Is there enough free water here to put the boat in? (Used when placing it.) */
	public boolean fitsHere() {
		return !Double.isNaN(seaLevel()) && hullClear(this.position(), this.getYRot());
	}

	/** Open water of the boat's depth at a point of the sea, ahead of the bow? */
	private boolean openWater(double x, double z) {
		BlockPos bp = BlockPos.containing(x, this.getY() + 0.8, z);
		return this.level().isLoaded(bp) && this.level().getFluidState(bp).is(FluidTags.WATER)
			&& this.level().getBlockState(bp).getCollisionShape(this.level(), bp).isEmpty();
	}

	/** Can the boat sail on for {@code distance} blocks beyond its bow on the course {@code yaw}? */
	private boolean courseClear(float yaw, double distance) {
		Vec3 dir = Vec3.directionFromRotation(0.0F, yaw);
		for (double d = 8.0; d <= distance; d += 8.0) {
			Vec3 ahead = this.position().add(dir.scale(LENGTH / 2.0 + d));
			if (!openWater(ahead.x, ahead.z)) {
				return false;
			}
		}
		return true;
	}

	// ------------------------------------------------------------------ the boat's own mind

	/** Without a captain: {throttle, steer} for this tick. */
	private float[] think(ServerLevel level) {
		float wantYaw = this.getYRot();
		float wantThrottle = 0.0F;
		int mode = 0;
		Entity quarry = quarry(level);
		if (quarry != null && quarry.isAlive()) {
			// hunt: turn to the contact and close in until the torpedoes can reach it
			mode = 2;
			Vec3 at = quarry.getBoundingBox().getCenter();
			double distance = Math.sqrt(Mth.square(at.x - this.getX()) + Mth.square(at.z - this.getZ()));
			wantYaw = Sonar.yawTo(this.position(), at);
			wantThrottle = distance > FIRE_RANGE * 0.5 ? 0.85F : 0.35F;
		} else {
			Entity carrier = escortCarrier(level);
			if (carrier != null) {
				mode = 1;
				// a slot beside and ahead of the carrier, in its own frame: station keeping
				int slot = Math.floorMod(this.getUUID().hashCode(), 4);
				double sx = (slot % 2 == 0 ? -1 : 1) * (48.0 + 6.0 * (slot / 2));
				double sz = slot < 2 ? 38.0 : -30.0;
				ShipEntity ship = (ShipEntity) carrier;
				Vec3 slotPos = ship.toWorld(sx, 0.0, sz);
				double dx = slotPos.x - this.getX();
				double dz = slotPos.z - this.getZ();
				double distance = Math.sqrt(dx * dx + dz * dz);
				if (distance > 14.0) {
					wantYaw = Sonar.yawTo(this.position(), slotPos);
				} else {
					wantYaw = ship.getYRot();
				}
				double wanted = Mth.clamp(ship.speed() + (distance - 8.0) * 0.012, 0.0, MAX_SPEED);
				wantThrottle = (float) (wanted / MAX_SPEED);
			}
		}
		if (this.entityData.get(DATA_MODE) != mode) {
			this.entityData.set(DATA_MODE, mode);
		}
		// shore, rocks and mines of one's own: look ahead and go round
		float steerYaw = wantYaw;
		if (mode != 0 && !courseClear(Mth.wrapDegrees(wantYaw), 24.0)) {
			detour = 40;
		}
		if (detour > 0) {
			detour--;
			float[] tries = {35.0F, -35.0F, 70.0F, -70.0F, 110.0F, -110.0F};
			steerYaw = this.getYRot() + 180.0F;
			for (float t : tries) {
				if (courseClear(this.getYRot() + t, 24.0)) {
					steerYaw = this.getYRot() + t;
					break;
				}
			}
			wantThrottle = Math.min(wantThrottle, 0.4F);
		}
		float diff = Mth.wrapDegrees(steerYaw - this.getYRot());
		float steer = Mth.clamp(-diff / 20.0F, -1.0F, 1.0F);
		if (blocked > 30) {
			// stuck on something: back off and turn
			wantThrottle = -0.25F;
			steer = 1.0F;
			if (blocked > 90) {
				blocked = 0;
			}
		}
		return new float[] {wantThrottle, steer};
	}

	/** The nearest friendly aircraft carrier within 600 blocks, or null (looked for every few seconds). */
	private @Nullable Entity escortCarrier(ServerLevel level) {
		if (owner == null) {
			return null;
		}
		Entity current = escort == null ? null : level.getEntity(escort);
		if (current instanceof ShipEntity s && s.isAlive() && s.distanceToSqr(this) < 700.0 * 700.0) {
			return current;
		}
		escort = null;
		if (escortSearch-- > 0) {
			return null;
		}
		escortSearch = 60;
		Team mine = team();
		ShipEntity best = null;
		double bestDistance = Double.MAX_VALUE;
		for (ShipEntity s : level.getEntitiesOfClass(ShipEntity.class, this.getBoundingBox().inflate(600.0))) {
			if (s.type() == ShipEntity.Type.CARRIER && s.isAlive() && Sonar.friendly(owner, mine, s)) {
				double d = s.distanceToSqr(this);
				if (d < bestDistance) {
					bestDistance = d;
					best = s;
				}
			}
		}
		if (best != null) {
			escort = best.getUUID();
		}
		return best;
	}

	/** One ping of the sonar: what it hears goes to the screen of the crew, and the boat's own mind picks a quarry. */
	private void tickSonar(ServerLevel level) {
		Vec3 at = this.position().add(0.0, DRAFT - 0.6, 0.0);
		contacts = Sonar.ping(level, at, SONAR_RANGE, owner, team(), this);
		Sonar.Contact nearest = Sonar.nearestSubmarine(contacts);
		Sonar.Contact shown = Sonar.shown(contacts);
		int distance = shown == null ? -1 : (int) shown.distance();
		if (this.entityData.get(DATA_SONAR_DIST) != distance) {
			this.entityData.set(DATA_SONAR_DIST, distance);
		}
		if (shown != null) {
			this.entityData.set(DATA_SONAR_YAW, shown.bearing());
		}
		int flags = Sonar.flags(contacts, shown);
		int before = this.entityData.get(DATA_SONAR_FLAGS);
		if (before != flags) {
			this.entityData.set(DATA_SONAR_FLAGS, flags);
			int danger = flags & (Sonar.FLAG_MINE | Sonar.FLAG_TORPEDO);
			if (danger != 0 && danger != (before & (Sonar.FLAG_MINE | Sonar.FLAG_TORPEDO))) {
				warn(Sonar.flagMessage(flags));
			}
		}
		if (nearest != null) {
			this.playSound(SoundEvents.NOTE_BLOCK_BIT.value(), 0.6F, 1.0F + (float) Math.max(0.0, 1.0 - nearest.distance() / SONAR_RANGE));
			if (hunted == null || !hunted.equals(nearest.entity().getUUID())) {
				hunted = nearest.entity().getUUID();
				warn(contactMessage(nearest));
			}
			huntLost = 0;
		} else if (hunted != null && ++huntLost > 5) {
			hunted = null;
		}
		updateLock(level);
	}

	/** What the boat goes after: the submarine the crew picked, else what its sonar found. */
	private @Nullable Entity quarry(ServerLevel level) {
		UUID id = lockId != null ? lockId : hunted;
		return id == null ? null : level.getEntity(id);
	}

	private List<Sonar.Contact> foreignSubmarines() {
		return contacts.stream().filter(c -> c.kind() == Sonar.Kind.SUBMARINE && !c.friendly() && c.entity().isAlive()).toList();
	}

	private static Sonar.@Nullable Contact contactOf(List<Sonar.Contact> list, UUID id) {
		for (Sonar.Contact c : list) {
			if (c.entity().getUUID().equals(id)) {
				return c;
			}
		}
		return null;
	}

	/** The order the key walks through: nearest first when first picked, newcomers at the end, so it does not jump around. */
	private void refreshLockOrder(List<Sonar.Contact> subs) {
		lockOrder.removeIf(id -> !id.equals(lockId) && contactOf(subs, id) == null);
		for (Sonar.Contact c : subs) {
			if (!lockOrder.contains(c.entity().getUUID())) {
				lockOrder.add(c.entity().getUUID());
			}
		}
	}

	/** The key: the next submarine heard, after the last one the torpedoes choose for themselves again. */
	private void cycleLock(ServerLevel level, ServerPlayer player) {
		List<Sonar.Contact> subs = foreignSubmarines();
		Sonar.Contact next = null;
		if (lockId == null) {
			if (subs.isEmpty()) {
				player.sendOverlayMessage(Component.translatable("message.militarymod.asw_lock_none").withStyle(ChatFormatting.GRAY));
				return;
			}
			lockOrder.clear();
			refreshLockOrder(subs);
			next = subs.get(0);
		} else {
			refreshLockOrder(subs);
			for (int i = lockOrder.indexOf(lockId) + 1; i < lockOrder.size() && next == null; i++) {
				next = contactOf(subs, lockOrder.get(i));
			}
		}
		if (next == null) {
			releaseLock();
			player.sendOverlayMessage(Component.translatable("message.militarymod.asw_lock_off").withStyle(ChatFormatting.GRAY));
			this.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.8F, 0.8F);
			return;
		}
		lockId = next.entity().getUUID();
		lockSeen = this.tickCount;
		updateLock(level);
		// the last known position also goes onto the target memory, for the other platforms
		boolean stored = TargetMemoryItem.store(player, BlockPos.containing(next.entity().getBoundingBox().getCenter()), false);
		player.sendOverlayMessage(Component.translatable(stored ? "message.militarymod.asw_lock_stored" : "message.militarymod.asw_lock",
			(int) next.distance(), Component.translatable("compass." + Sonar.octant(next.bearing())), Sonar.compass(next.bearing()))
			.withStyle(ChatFormatting.GOLD));
		this.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 1.0F, 1.9F);
	}

	private void releaseLock() {
		lockId = null;
		lockOrder.clear();
		this.entityData.set(DATA_LOCK_DIST, -1);
		this.entityData.set(DATA_LOCK_NUMBER, 0);
	}

	/** Keeps the picked submarine's data up to date after a ping, and gives it up when it is sunk or gone too long. */
	private void updateLock(ServerLevel level) {
		if (lockId == null) {
			return;
		}
		if (this.getPassengers().stream().noneMatch(p -> p instanceof ServerPlayer)) {
			releaseLock();
			return;
		}
		Entity locked = level.getEntity(lockId);
		List<Sonar.Contact> subs = foreignSubmarines();
		refreshLockOrder(subs);
		Sonar.Contact c = contactOf(subs, lockId);
		if (locked == null || !locked.isAlive() || c == null && this.tickCount - lockSeen > LOCK_HOLD) {
			releaseLock();
			warn(Component.translatable("message.militarymod.asw_lock_lost").withStyle(ChatFormatting.RED));
		} else if (c == null) {
			this.entityData.set(DATA_LOCK_NUMBER, 0);
		} else {
			lockSeen = this.tickCount;
			this.entityData.set(DATA_LOCK_DIST, (int) c.distance());
			this.entityData.set(DATA_LOCK_YAW, c.bearing());
			this.entityData.set(DATA_LOCK_NUMBER, (lockOrder.indexOf(lockId) + 1) * 100 + lockOrder.size());
		}
	}

	private Component contactMessage(Sonar.Contact c) {
		return Sonar.contactMessage(c);
	}

	private void warn(Component message) {
		Sonar.warn(this, message);
	}

	/** The submarine the crew picked, else the nearest foreign submarine of the last ping in torpedo range, or null. */
	private @Nullable Entity torpedoTarget() {
		if (lockId != null && this.level() instanceof ServerLevel level) {
			Entity locked = level.getEntity(lockId);
			if (locked != null && locked.isAlive()) {
				return locked;
			}
		}
		for (Sonar.Contact c : contacts) {
			if (c.kind() == Sonar.Kind.SUBMARINE && !c.friendly() && c.distance() <= FIRE_RANGE) {
				return c.entity();
			}
		}
		return null;
	}

	// ------------------------------------------------------------------ weapons

	/** Called for a control packet of a crew member. */
	public void control(ServerPlayer player, int action) {
		if (!(this.level() instanceof ServerLevel level) || seatOf(player) < 0) {
			return;
		}
		if (action == ACTION_SWITCH) {
			this.entityData.set(DATA_SELECTED, 1 - this.entityData.get(DATA_SELECTED));
			player.sendOverlayMessage(Component.translatable("message.militarymod.asw_selected",
				Component.translatable("hud.militarymod.asw.weapon." + this.entityData.get(DATA_SELECTED))).withStyle(ChatFormatting.GOLD));
			this.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.8F, 1.2F);
		} else if (action == ACTION_LOCK) {
			cycleLock(level, player);
		} else if (action == ACTION_PING) {
			tickSonar(level);
			if (contacts.isEmpty()) {
				player.sendOverlayMessage(Component.translatable("message.militarymod.sonar_clear").withStyle(ChatFormatting.GRAY));
			}
		} else if (action == ACTION_FIRE) {
			if (minesSelected()) {
				layMine(level, player);
			} else {
				takeTargetFromMemory(player, true);
				fireTorpedo(level, player);
			}
		}
	}

	/** Fires a torpedo at the nearest sonar contact, else at the target of the target memory, else straight ahead. */
	private boolean fireTorpedo(ServerLevel level, @Nullable ServerPlayer shooter) {
		if (reload() > 0) {
			return false;
		}
		if (torpedoes() <= 0) {
			if (shooter != null) {
				shooter.sendOverlayMessage(Component.translatable("message.militarymod.asw_no_torpedoes").withStyle(ChatFormatting.RED));
			}
			this.entityData.set(DATA_RELOAD, 20);
			return false;
		}
		double sea = seaLevel();
		if (Double.isNaN(sea)) {
			return false;
		}
		Entity targetEntity = torpedoTarget();
		Vec3 aim = null;
		float heading = this.getYRot();
		if (targetEntity != null) {
			heading = Sonar.yawTo(this.position(), targetEntity.getBoundingBox().getCenter());
		} else if (target() != null) {
			BlockPos t = target();
			double dx = t.getX() + 0.5 - this.getX();
			double dz = t.getZ() + 0.5 - this.getZ();
			if (Math.sqrt(dx * dx + dz * dz) <= 600.0) {
				aim = new Vec3(t.getX() + 0.5, sea - 1.2, t.getZ() + 0.5);
				heading = Sonar.yawTo(this.position(), aim);
			}
		}
		// the mount on the side the target lies on
		float relative = Mth.wrapDegrees(heading - this.getYRot());
		int side = Math.abs(relative) > 6.0F ? (relative > 0 ? -1 : 1) : (fireSide++ % 2 == 0 ? 1 : -1);
		// each side has a triple mount beside the bridge; its three tubes fire one after the other
		Vec3 muzzle = toWorld(side * (BEAM / 2.0 + 0.9), 0.0, 2.2 + (fireSlot++ % 3 - 1) * 0.9);
		Vec3 at = new Vec3(muzzle.x, sea - 1.2, muzzle.z);
		float yaw = targetEntity == null && aim == null ? this.getYRot() + side * 12.0F : heading;
		TorpedoEntity torpedo = TorpedoEntity.launch(level, at, yaw, 8.0F, owner, this, targetEntity, aim);
		if (torpedo == null) {
			return false;
		}
		this.entityData.set(DATA_TORPEDOES, torpedoes() - 1);
		this.entityData.set(DATA_RELOAD, FIRE_INTERVAL);
		if (shooter != null) {
			shooter.sendOverlayMessage(Component.translatable("message.militarymod.asw_torpedo_away", torpedoes()).withStyle(ChatFormatting.GOLD));
		}
		return true;
	}

	private void layMine(ServerLevel level, @Nullable ServerPlayer shooter) {
		if (mineCooldown > 0) {
			return;
		}
		if (mines() <= 0) {
			if (shooter != null) {
				shooter.sendOverlayMessage(Component.translatable("message.militarymod.asw_no_mines").withStyle(ChatFormatting.RED));
			}
			mineCooldown = 20;
			return;
		}
		double sea = seaLevel();
		if (Double.isNaN(sea)) {
			return;
		}
		Vec3 stern = toWorld(0.0, 0.0, -LENGTH / 2.0 - 2.5);
		if (SeaMineEntity.place(level, stern.x, sea, stern.z, owner) != null) {
			this.entityData.set(DATA_MINES, mines() - 1);
			mineCooldown = 30;
			if (shooter != null) {
				shooter.sendOverlayMessage(Component.translatable("message.militarymod.asw_mine_laid", mines()).withStyle(ChatFormatting.GOLD));
			}
		}
	}

	// ------------------------------------------------------------------ tick

	@Override
	public void tick() {
		super.tick();
		this.yBodyRot = this.yHeadRot = this.getYRot();
		if (this.level() instanceof ServerLevel level) {
			serverTick(level);
			if (this.isAlive() && this.tickCount % 10 == 0) {
				ensureParts(level);
			}
		} else {
			clientTick();
		}
		placeParts();
	}

	private void serverTick(ServerLevel level) {
		if (reload() > 0) {
			this.entityData.set(DATA_RELOAD, reload() - 1);
		}
		if (mineCooldown > 0) {
			mineCooldown--;
		}
		for (int i = 0; i < SEATS; i++) {
			if (this.entityData.get(DATA_SEAT[i]) >= 0 && occupant(i) == null) {
				this.entityData.set(DATA_SEAT[i], -1);
			}
		}
		if (this.tickCount % Sonar.PING_INTERVAL == 11) {
			tickSonar(level);
		}
		// on its own the boat shoots at what it has found
		if (captain() == null && (hunted != null || lockId != null) && torpedoes() > 0 && reload() == 0) {
			Entity quarry = quarry(level);
			if (quarry != null && quarry.isAlive() && torpedoTarget() == quarry) {
				float diff = Math.abs(Mth.wrapDegrees(Sonar.yawTo(this.position(), quarry.getBoundingBox().getCenter()) - this.getYRot()));
				if (diff < 80.0F) {
					fireTorpedo(level, null);
				}
			}
		}
		if (this.isVehicle() && ++engineSound >= 20) {
			engineSound = 0;
			SoundEvent sound = speed > 0.05 ? SoundEvents.MINECART_RIDING : SoundEvents.BEACON_AMBIENT;
			this.playSound(sound, 0.6F, 0.5F);
		}
	}

	private void clientTick() {
		double moved = this.position().subtract(new Vec3(this.xo, this.yo, this.zo)).horizontalDistance();
		propellerO = propeller;
		propeller += (float) (moved * 140.0);
		if (moved <= 0.03) {
			return;
		}
		double power = Mth.clamp(moved / (MAX_SPEED * 0.6), 0.2, 1.0);
		double sea = this.getY() + DRAFT + 0.05;
		for (int side = -1; side <= 1; side += 2) {
			for (double z = LENGTH * 0.42; z > LENGTH * 0.1; z -= LENGTH * 0.16) {
				Vec3 flank = toWorld(side * BEAM * 0.46, 0.0, z);
				if (this.random.nextDouble() < power) {
					this.level().addParticle(ParticleTypes.SPLASH, flank.x, sea, flank.z, side * 0.04, 0.2, 0.0);
					this.level().addParticle(ParticleTypes.CLOUD, flank.x, sea + 0.15, flank.z, side * 0.03, 0.02, 0.0);
				}
			}
		}
		for (int i = 0; i < 4; i++) {
			Vec3 trail = toWorld((this.random.nextDouble() - 0.5) * BEAM * 0.8, 0.0, -LENGTH * (0.46 + this.random.nextDouble() * 0.3));
			this.level().addParticle(ParticleTypes.BUBBLE_POP, trail.x, sea - 0.1, trail.z, 0.0, 0.02, 0.0);
			if (this.random.nextDouble() < power) {
				this.level().addParticle(ParticleTypes.CLOUD, trail.x, sea + 0.15, trail.z, 0.0, 0.015, 0.0);
			}
		}
	}

	// ------------------------------------------------------------------ misc behaviour

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (source.is(de.militarymod.ModDamageTypes.BULLET)) {
			damage *= 0.25F;
		}
		// an explosion reaches the boat through several boxes of its hull in the same moment: it hurts once, with its largest hit
		long now = level.getGameTime();
		if (source == lastHitSource && now == lastHitTick) {
			if (damage <= lastHitDamage) {
				return false;
			}
			float rest = damage - lastHitDamage;
			lastHitDamage = damage;
			damage = rest;
		} else {
			lastHitSource = source;
			lastHitTick = now;
			lastHitDamage = damage;
		}
		return super.hurtServer(level, source, damage);
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (this.level() instanceof ServerLevel level) {
			this.ejectPassengers();
			// the torpedoes and mines on board go off
			int blasts = Math.min(3, 1 + (torpedoes() + mines()) / 4);
			for (int i = 0; i < blasts; i++) {
				Vec3 at = toWorld((this.random.nextDouble() - 0.5) * BEAM * 0.5, DRAFT + 1.0, (this.random.nextDouble() - 0.5) * LENGTH * 0.5);
				level.explode(this, at.x, at.y, at.z, 3.0F + (torpedoes() + mines()) * 0.15F, true, Level.ExplosionInteraction.NONE);
			}
		}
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
	public boolean showVehicleHealth() {
		return false;
	}

	@Override
	public boolean isPushedByFluid() {
		return false;
	}

	@Override
	public boolean canBreatheUnderwater() {
		return true;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 400 * 400;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		if (owner != null) {
			output.store("Owner", UUIDUtil.CODEC, owner);
		}
		if (target() != null) {
			output.store("Target", BlockPos.CODEC, target());
		}
		output.putInt("Torpedoes", torpedoes());
		output.putInt("Mines", mines());
		output.putInt("Selected", this.entityData.get(DATA_SELECTED));
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		owner = input.read("Owner", UUIDUtil.CODEC).orElse(null);
		this.entityData.set(DATA_TARGET, input.read("Target", BlockPos.CODEC).map(java.util.Optional::of).orElse(java.util.Optional.empty()));
		this.entityData.set(DATA_TORPEDOES, Mth.clamp(input.getIntOr("Torpedoes", 0), 0, TORPEDOES));
		this.entityData.set(DATA_MINES, Mth.clamp(input.getIntOr("Mines", 0), 0, MINES));
		this.entityData.set(DATA_SELECTED, input.getIntOr("Selected", 0) == 1 ? 1 : 0);
	}
}
