package de.militarymod.entity;

import de.militarymod.ModDamageTypes;
import de.militarymod.block.CommandCenterBlock;
import de.militarymod.item.ModItems;
import de.militarymod.item.TargetMemoryItem;
import de.militarymod.missile.MissileType;
import de.militarymod.network.ModNetworking;
import de.militarymod.team.Team;
import de.militarymod.team.Teams;
import java.util.ArrayList;
import java.util.List;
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
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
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
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The ballistic missile submarine: it sails on the surface like a ship and dives to hide, and it fires cruise and ballistic
 * missiles out of its eight tubes behind the sail, from the surface or from below it.
 *
 * <p>The boat is driven by the server (like the attack helicopter), from the keys of the captain: W / S set the throttle, A / D
 * the rudder, Space brings it up and Ctrl takes it down; without a key it holds its depth. Nobody on board drowns. Submerged,
 * the boat is invisible to every radar (see {@link Stealth}); firing a missile gives it away for a while. Left-click launches the
 * selected missile at the target of the target memory, V switches between cruise and ballistic, H opens the fire control for
 * entering coordinates and firing a salvo.
 *
 * <p>Model space: x to port (left), z to the bow, y up from the keel. The hull is a tube of 5 blocks with the sail 5 to 7.5.
 */
public class SubmarineEntity extends Mob implements HullOwner, Owned, Crewed {
	public static final double LENGTH = 30.0;
	public static final double BEAM = 5.0;
	/** Height of the pressure hull above the keel; the sail rises to {@link #SAIL_TOP}. */
	public static final double HULL_H = 5.0;
	public static final double SAIL_TOP = 7.5;
	/** The keel hangs this deep below the surface when the boat is trimmed up: the top of the hull stays 1.2 blocks dry. */
	public static final double SURFACE_DRAFT = HULL_H - 1.2;
	public static final int TUBES = 8;
	public static final int SEATS = 4;

	/** Client -> server actions. */
	public static final int ACTION_FIRE = 0;
	public static final int ACTION_SWITCH = 1;
	public static final int ACTION_CONSOLE = 2;

	private static final double SURFACE_SPEED = 0.42;
	private static final double DIVED_SPEED = 0.28;
	private static final double CLIMB_SPEED = 0.14;
	private static final double DIVE_SPEED = 0.14;
	/** Rudder effect in degrees per tick at full speed. */
	private static final float TURN = 1.3F;
	/** Missiles leave only from a boat that has (nearly) stopped: blocks per tick. */
	private static final double LAUNCH_SPEED = 0.12;
	private static final int TUBE_INTERVAL = 14;
	private static final int HATCH_OPEN_TICKS = 50;
	/** How long a launch gives the position away to radar. */
	private static final int REVEAL_TICKS = 400;
	/** A hatch row: tubes sit in two columns of four behind the sail (x to port, z to the bow, in the boat's frame). */
	private static final double TUBE_X = 0.75;
	private static final double[] TUBE_Z = {-1.8, -3.9, -6.0, -8.1};

	/** Where the eyes of the crew are: the captain in the sail, the others in the hull. */
	private static final Vec3[] SEAT_EYES = {
		new Vec3(0.0, 5.7, 5.5), new Vec3(0.0, 3.2, 1.0), new Vec3(0.0, 3.2, -3.0), new Vec3(0.0, 3.2, 9.0)
	};

	/** The boxes of the hull (see {@link ShipPart}): a tube with a tapered bow and stern, and the sail. */
	private static final ShipEntity.Piece[] PIECES = {
		new ShipEntity.Piece(0, -13.5, 1.25, 1.5, 4.0),
		new ShipEntity.Piece(0, -10.5, 2.0, 1.5, 4.8),
		new ShipEntity.Piece(0, -7.0, 2.5, 2.0, 5.0),
		new ShipEntity.Piece(0, -3.0, 2.5, 2.0, 5.0),
		new ShipEntity.Piece(0, 1.0, 2.5, 2.0, 5.0),
		new ShipEntity.Piece(0, 5.0, 2.5, 2.0, 5.0),
		new ShipEntity.Piece(0, 9.0, 2.5, 2.0, 5.0),
		new ShipEntity.Piece(0, 12.25, 2.0, 1.25, 4.8),
		new ShipEntity.Piece(0, 14.25, 1.25, 0.75, 4.0),
		new ShipEntity.Piece(0, 5.5, 1.25, 2.5, SAIL_TOP)
	};

	private static final EntityDataAccessor<Integer> DATA_CRUISE = SynchedEntityData.defineId(SubmarineEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_BALLISTIC = SynchedEntityData.defineId(SubmarineEntity.class, EntityDataSerializers.INT);
	/** 0 cruise, 1 ballistic. */
	private static final EntityDataAccessor<Integer> DATA_SELECTED = SynchedEntityData.defineId(SubmarineEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<java.util.Optional<BlockPos>> DATA_TARGET = SynchedEntityData.defineId(SubmarineEntity.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
	/** How far the top of the hull is below the surface (negative: above it). */
	private static final EntityDataAccessor<Float> DATA_DEPTH = SynchedEntityData.defineId(SubmarineEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DATA_SPEED = SynchedEntityData.defineId(SubmarineEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DATA_THROTTLE = SynchedEntityData.defineId(SubmarineEntity.class, EntityDataSerializers.FLOAT);
	/** Ticks until the next missile can leave. */
	private static final EntityDataAccessor<Integer> DATA_RELOAD = SynchedEntityData.defineId(SubmarineEntity.class, EntityDataSerializers.INT);
	/** Bit i is set while the hatch of tube i is open. */
	private static final EntityDataAccessor<Integer> DATA_HATCHES = SynchedEntityData.defineId(SubmarineEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_SEAT_0 = SynchedEntityData.defineId(SubmarineEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_SEAT_1 = SynchedEntityData.defineId(SubmarineEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_SEAT_2 = SynchedEntityData.defineId(SubmarineEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_SEAT_3 = SynchedEntityData.defineId(SubmarineEntity.class, EntityDataSerializers.INT);
	@SuppressWarnings("unchecked")
	private static final EntityDataAccessor<Integer>[] DATA_SEAT = new EntityDataAccessor[] {DATA_SEAT_0, DATA_SEAT_1, DATA_SEAT_2, DATA_SEAT_3};

	private @Nullable UUID owner;
	// helm state (server)
	private float throttle;
	private double speed;
	private float rudder;
	private double climb;
	private int revealTicks;
	/** Held on the radars after a sonar ping heard the boat (see {@link Sonar}). */
	private int sonarTicks;
	/** Pause before the crew is told about the next ping. */
	private int pingWarnCooldown;
	private final int[] hatchTimers = new int[TUBES];
	/** A salvo from the fire control: the aim point of every missile still to go, and the pause before the next one. */
	private final List<PendingShot> salvo = new ArrayList<>();
	private int salvoTimer;
	private int engineSound;
	private @Nullable DamageSource lastHitSource;
	private long lastHitTick = -1L;
	private float lastHitDamage;
	private final ShipPart[] parts = new ShipPart[PIECES.length];
	/** Client: how far each hatch is open (0..1) and how it was a tick ago, for the renderer. */
	public final float[] hatchOpen = new float[TUBES];
	public final float[] hatchOpenO = new float[TUBES];
	/** Client: the propeller's angle. */
	public float propeller;
	public float propellerO;

	private record PendingShot(MissileType type, Vec3 aim) {}

	public SubmarineEntity(EntityType<? extends SubmarineEntity> type, Level level) {
		super(type, level);
		this.setPersistenceRequired();
		this.setNoGravity(true);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes()
			.add(Attributes.MAX_HEALTH, 320.0)
			.add(Attributes.ARMOR, 12.0)
			.add(Attributes.ARMOR_TOUGHNESS, 4.0)
			.add(Attributes.MOVEMENT_SPEED, 0.2)
			.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
			.add(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 1.0)
			.add(Attributes.CAMERA_DISTANCE, 24.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_CRUISE, 0);
		builder.define(DATA_BALLISTIC, 0);
		builder.define(DATA_SELECTED, 1);
		builder.define(DATA_TARGET, java.util.Optional.empty());
		builder.define(DATA_DEPTH, (float) -(HULL_H - SURFACE_DRAFT));
		builder.define(DATA_SPEED, 0.0F);
		builder.define(DATA_THROTTLE, 0.0F);
		builder.define(DATA_RELOAD, 0);
		builder.define(DATA_HATCHES, 0);
		for (EntityDataAccessor<Integer> seat : DATA_SEAT) {
			builder.define(seat, -1);
		}
	}

	// ------------------------------------------------------------------ state for HUD and renderer

	public int cruise() {
		return this.entityData.get(DATA_CRUISE);
	}

	public int ballistic() {
		return this.entityData.get(DATA_BALLISTIC);
	}

	public int stock() {
		return cruise() + ballistic();
	}

	public MissileType selectedMissile() {
		return this.entityData.get(DATA_SELECTED) == 0 ? MissileType.CRUISE : MissileType.BALLISTIC;
	}

	public @Nullable BlockPos target() {
		return this.entityData.get(DATA_TARGET).orElse(null);
	}

	/** How far the top of the hull lies below the water surface (negative while it is above it). */
	public float depth() {
		return this.entityData.get(DATA_DEPTH);
	}

	/** Blocks per tick, negative astern. */
	public float speedNow() {
		return this.entityData.get(DATA_SPEED);
	}

	public float throttle() {
		return this.entityData.get(DATA_THROTTLE);
	}

	public int reload() {
		return this.entityData.get(DATA_RELOAD);
	}

	public boolean hatchOpen(int tube) {
		return (this.entityData.get(DATA_HATCHES) >> tube & 1) != 0;
	}

	/** Surfaced: the hull is above the water (the sail even more). */
	public boolean surfaced() {
		return depth() <= 0.3F;
	}

	/** Only the sail (and the periscope on it) is above the water. */
	public boolean periscopeDepth() {
		return depth() > 0.3F && depth() < SAIL_TOP - HULL_H + 0.3F;
	}

	/** Completely under the surface. */
	public boolean submerged() {
		return depth() >= SAIL_TOP - HULL_H + 0.3F;
	}

	/**
	 * How well a radar sees the boat, see {@link Stealth}: all of it on the surface, only the sail at periscope depth and
	 * nothing under water, except for a while after a launch (the rocket plume gives it away).
	 */
	public double radarSignature() {
		double base = surfaced() ? 1.0 : periscopeDepth() ? 0.3 : 0.0;
		return revealTicks > 0 || sonarTicks > 0 ? Math.max(base, 0.6) : base;
	}

	/**
	 * How loud the boat is, 0.5 (lying still under water) to 1 (full speed, on the surface, or just after a launch): a sonar hears
	 * the boat from this share of its range.
	 */
	public double noise() {
		if (revealTicks > 0 || surfaced()) {
			return 1.0;
		}
		return 0.5 + 0.5 * Math.min(1.0, Math.abs(speed) / DIVED_SPEED);
	}

	/** A sonar heard the boat: the radars hold it for a while. */
	public void tracked(int ticks) {
		sonarTicks = Math.max(sonarTicks, ticks);
	}

	/** A foreign sonar pings the boat from the direction {@code yaw}: the crew is told (not too often). */
	public void hearPing(float yaw, double distance) {
		if (pingWarnCooldown > 0) {
			return;
		}
		pingWarnCooldown = 100;
		Component warning = Component.translatable("message.militarymod.sub_ping", (int) distance,
			Component.translatable("compass." + Sonar.octant(yaw)), Sonar.compass(yaw)).withStyle(ChatFormatting.YELLOW);
		for (Entity passenger : this.getPassengers()) {
			if (passenger instanceof ServerPlayer player) {
				player.sendOverlayMessage(warning);
			}
		}
		this.playSound(SoundEvents.NOTE_BLOCK_BIT.value(), 2.0F, 1.7F);
	}

	@Override
	public @Nullable UUID owner() {
		return owner;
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

	/** The captain steers from the first seat. */
	public @Nullable ServerPlayer captain() {
		return occupant(0) instanceof ServerPlayer p ? p : null;
	}

	public boolean isCaptain(Entity passenger) {
		return seatOf(passenger) == 0;
	}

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

	public void setOwner(@Nullable UUID owner) {
		this.owner = owner;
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
		return 50.0;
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
			// a new target on the target memory the player carries is taken over (that click does nothing else)
			return InteractionResult.SUCCESS;
		}
		MissileType missile = MissileType.fromStack(held);
		if (held.is(Items.IRON_BLOCK) && this.getHealth() < this.getMaxHealth()) {
			this.heal(this.getMaxHealth() * 0.2F);
			held.consume(1, player);
			this.playSound(SoundEvents.ANVIL_USE, 1.0F, 0.9F);
		} else if (missile != MissileType.NONE) {
			loadMissile(player, held, missile);
		} else if (held.isEmpty() && player.isSecondaryUseActive()) {
			packUp(player);
		} else if (!player.isSecondaryUseActive()) {
			if (this.getPassengers().size() >= SEATS) {
				player.sendOverlayMessage(Component.translatable("message.militarymod.ship_full_crew").withStyle(ChatFormatting.RED));
			} else {
				player.startRiding(this);
				player.sendOverlayMessage(Component.translatable("message.militarymod.sub_boarded",
					Component.translatable("message.militarymod.sub_seat." + Math.max(0, seatOf(player)))).withStyle(ChatFormatting.GREEN));
			}
		}
		return InteractionResult.SUCCESS;
	}

	private void loadMissile(Player player, ItemStack held, MissileType missile) {
		if (!missile.tactical()) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.ship_tactical_only").withStyle(ChatFormatting.RED));
			return;
		}
		int room = TUBES - stock();
		if (room <= 0) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.ship_full").withStyle(ChatFormatting.RED));
			return;
		}
		int n = Math.min(room, held.getCount());
		if (missile == MissileType.CRUISE) {
			this.entityData.set(DATA_CRUISE, cruise() + n);
		} else {
			this.entityData.set(DATA_BALLISTIC, ballistic() + n);
		}
		held.consume(n, player);
		this.playSound(SoundEvents.PISTON_EXTEND, 1.0F, 0.6F);
		this.playSound(SoundEvents.IRON_TRAPDOOR_CLOSE, 1.0F, 0.5F);
		player.sendOverlayMessage(Component.translatable("message.militarymod.sub_tubes", cruise(), ballistic(), TUBES).withStyle(ChatFormatting.GREEN));
	}

	/** Takes the target of the target memory the player carries; true when that changed the boat's target. */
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
		if (!salvo.isEmpty()) {
			return;
		}
		give(player, new ItemStack(ModItems.SUBMARINE));
		if (cruise() > 0) {
			give(player, new ItemStack(ModItems.CRUISE_MISSILE, cruise()));
		}
		if (ballistic() > 0) {
			give(player, new ItemStack(ModItems.BALLISTIC_MISSILE, ballistic()));
		}
		this.entityData.set(DATA_CRUISE, 0);
		this.entityData.set(DATA_BALLISTIC, 0);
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
		// the server drives the boat, no client controls it directly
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
		if (!this.level().isClientSide() && !this.isRemoved()) {
			if (seat >= 0) {
				this.entityData.set(DATA_SEAT[seat], -1);
			}
			if (seat == 0) {
				// nobody at the helm: the boat coasts to a halt and holds its depth
				throttle = 0.0F;
			}
		}
	}

	@Override
	protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
		int seat = seatOf(passenger);
		if (seat < 0) {
			seat = Mth.clamp(this.getPassengers().indexOf(passenger), 0, SEATS - 1);
		}
		// every crew member's eye sits at the seat's spot, whatever the passenger's own proportions
		double eyeAboveSeat = passenger.getEyeHeight() - passenger.getVehicleAttachmentPoint(this).y;
		Vec3 eye = SEAT_EYES[seat].subtract(0.0, eyeAboveSeat, 0.0);
		return new Vec3(eye.x, eye.y, eye.z).yRot(-this.getYRot() * Mth.DEG_TO_RAD);
	}

	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
		// out into the water beside the boat (there is no deck to stand on)
		double side = (Math.max(0, seatOf(passenger)) % 2 == 0 ? 1.0 : -1.0) * (BEAM / 2.0 + 1.5);
		Vec3 flat = new Vec3(side, 0.0, 4.0).yRot(-this.getYRot() * Mth.DEG_TO_RAD);
		double sea = seaLevel();
		double y = Double.isNaN(sea) ? this.getY() + HULL_H : sea + 0.2;
		return new Vec3(this.getX() + flat.x, y, this.getZ() + flat.z);
	}

	// ------------------------------------------------------------------ sailing

	/** Water a submarine can move through at this spot. */
	private boolean openWater(double x, double y, double z) {
		BlockPos at = BlockPos.containing(x, y, z);
		return this.level().isLoaded(at) && this.level().getFluidState(at).is(FluidTags.WATER)
			&& this.level().getBlockState(at).getCollisionShape(this.level(), at).isEmpty();
	}

	@Override
	public void travel(Vec3 input) {
		if (!(this.level() instanceof ServerLevel)) {
			return;
		}
		ServerPlayer captain = captain();
		boolean manned = captain != null;
		Input keys = manned ? captain.getLastClientInput() : Input.EMPTY;
		if (manned) {
			if (keys.forward() && !keys.backward()) {
				throttle = Math.min(1.0F, throttle + 0.012F);
			} else if (keys.backward() && !keys.forward()) {
				throttle = Math.max(-0.35F, throttle - 0.02F);
			}
		} else if (npcDriver() == null) {
			throttle = 0.0F;
		}
		double sea = seaLevel();
		if (Double.isNaN(sea)) {
			// no water around: aground (or just put down in mid-air)
			speed = 0.0;
			climb = 0.0;
			throttle = 0.0F;
			this.setNoGravity(false);
			super.travel(Vec3.ZERO);
			return;
		}
		this.setNoGravity(true);
		double depth = sea - (this.getY() + HULL_H);
		double maxSpeed = depth > 1.0 ? DIVED_SPEED : SURFACE_SPEED;
		double wanted = throttle * maxSpeed;
		speed += (wanted - speed) * (wanted > speed ? 0.02 : 0.03);
		if (Math.abs(speed) < 0.002 && wanted == 0.0) {
			speed = 0.0;
		}
		// rudder: slow to react, and a boat only turns while it moves
		float steer = manned ? (keys.left() ? 1.0F : 0.0F) - (keys.right() ? 1.0F : 0.0F) : 0.0F;
		SoldierEntity helmsman = manned ? null : npcDriver();
		if (helmsman != null) {
			// a soldier at the helm: he keeps the depth and sails where his order takes him
			double keel = this.getY();
			SeaHelm.Command command = npcHelm.steer((ServerLevel) this.level(), this, this, helmsman, maxSpeed, BEAM, Math.abs(speed),
				(x, z) -> openWater(x, keel + HULL_H * 0.5, z));
			throttle += Mth.clamp(command.throttle() - throttle, -0.02F, 0.012F);
			steer = command.steer();
		}
		rudder += (steer - rudder) * 0.12F;
		double moving = Mth.clamp(Math.abs(speed) / (maxSpeed * 0.5), 0.0, 1.0);
		float turnRate = (float) (-rudder * TURN * (0.2 + 0.8 * moving) * (speed < 0 ? -1.0 : 1.0));
		float yaw = this.getYRot() + turnRate;

		// vertical: Space climbs, Ctrl dives, otherwise the boat holds its depth
		double wantedClimb = !manned ? 0.0 : keys.jump() ? CLIMB_SPEED : keys.sprint() ? -DIVE_SPEED : 0.0;
		climb += (wantedClimb - climb) * 0.15;
		// the top of the hull stays near the surface when trimmed up: no flying
		double ceiling = sea - SURFACE_DRAFT;
		if (this.getY() + climb > ceiling) {
			climb = (ceiling - this.getY()) * 0.5;
		}

		Vec3 dir = Vec3.directionFromRotation(0.0F, yaw);
		Vec3 pos = this.position();
		Vec3 step = new Vec3(dir.x * speed, climb, dir.z * speed);
		if (step.lengthSqr() > 1.0E-8) {
			if (!hullClear(pos.add(step), yaw)) {
				if (hullClear(pos.add(step.x, 0.0, step.z), yaw)) {
					// the keel or the roof is in the way: slide along
					climb = 0.0;
					step = new Vec3(step.x, 0.0, step.z);
				} else if (hullClear(pos.add(0.0, step.y, 0.0), yaw)) {
					// the bow or the stern would hit something: stop, but keep diving or rising
					speed *= 0.4;
					throttle = Math.min(throttle, 0.0F);
					step = new Vec3(0.0, step.y, 0.0);
				} else {
					speed *= 0.4;
					throttle = Math.min(throttle, 0.0F);
					climb = 0.0;
					step = Vec3.ZERO;
					if (!hullClear(pos, yaw)) {
						yaw = this.getYRot();
					}
				}
			}
		} else if (yaw != this.getYRot() && !hullClear(pos, yaw)) {
			yaw = this.getYRot();
		}
		this.setYRot(yaw);
		this.yBodyRot = this.yHeadRot = yaw;
		this.setDeltaMovement(step);
		this.move(MoverType.SELF, step);
		this.setDeltaMovement(Vec3.ZERO);
		this.resetFallDistance();
		syncState(sea);
	}

	private void syncState(double sea) {
		setIfChanged(DATA_DEPTH, (float) (sea - (this.getY() + HULL_H)));
		setIfChanged(DATA_SPEED, (float) speed);
		setIfChanged(DATA_THROTTLE, throttle);
	}

	private void setIfChanged(EntityDataAccessor<Float> accessor, float value) {
		if (Math.abs(this.entityData.get(accessor) - value) > 0.01F) {
			this.entityData.set(accessor, value);
		}
	}

	/** Height of the water surface above the boat, or NaN when the middle of the hull is not in water. */
	private double seaLevel() {
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		int y = Mth.floor(this.getY() + HULL_H * 0.5);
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

	private static final double[] PROBE_Z = {-14.5, -10.5, -6.5, -2.5, 1.5, 5.5, 9.5, 13.0, 14.7};
	private static final double[] PROBE_X = {-2.0, 0.0, 2.0};
	private static final double[] PROBE_Y = {0.4, 2.5, 4.6};

	/** Is the whole hull in free space at this place and course (water or air, no block in the way)? */
	private boolean hullClear(Vec3 pos, float yaw) {
		BlockPos.MutableBlockPos bp = new BlockPos.MutableBlockPos();
		for (double z : PROBE_Z) {
			double narrow = Math.abs(z) > 11.0 ? 0.45 : 1.0;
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

	// ------------------------------------------------------------------ weapons

	/** Called for a control packet of a crew member. */
	public void control(ServerPlayer player, int action) {
		if (!(this.level() instanceof ServerLevel level) || seatOf(player) < 0) {
			return;
		}
		if (action == ACTION_SWITCH) {
			this.entityData.set(DATA_SELECTED, 1 - this.entityData.get(DATA_SELECTED));
			player.sendOverlayMessage(Component.translatable("message.militarymod.ship_missile_selected",
				Component.translatable("hud.militarymod.slot." + selectedMissile().getSerializedName())).withStyle(ChatFormatting.GOLD));
			this.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.8F, 1.2F);
		} else if (action == ACTION_CONSOLE) {
			openConsole(player);
		} else if (action == ACTION_FIRE) {
			fireSelected(level, player);
		}
	}

	/** Why the boat cannot launch right now (a message key), or null when it can. */
	private @Nullable String launchBlocker(ServerLevel level) {
		if (Math.abs(speed) > LAUNCH_SPEED) {
			return "message.militarymod.sub_too_fast";
		}
		double sea = seaLevel();
		if (Double.isNaN(sea)) {
			return "message.militarymod.sub_no_water";
		}
		// the missile climbs straight up through the water: nothing may roof the boat over (ice, a bridge, a cave)
		int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, this.getBlockX(), this.getBlockZ());
		if (top > sea + 1.5) {
			return "message.militarymod.sub_blocked_above";
		}
		return null;
	}

	/** Left click: the next missile of the selected kind at the target of the target memory (or the one set before). */
	private void fireSelected(ServerLevel level, ServerPlayer player) {
		if (reload() > 0 || !salvo.isEmpty()) {
			return;
		}
		takeTargetFromMemory(player, true);
		BlockPos target = target();
		if (target == null) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.ship_no_target").withStyle(ChatFormatting.RED));
			this.entityData.set(DATA_RELOAD, 20);
			return;
		}
		MissileType type = selectedMissile();
		if (count(type) <= 0) {
			type = type == MissileType.CRUISE ? MissileType.BALLISTIC : MissileType.CRUISE;
			if (count(type) <= 0) {
				player.sendOverlayMessage(Component.translatable("message.militarymod.ship_no_missiles").withStyle(ChatFormatting.RED));
				this.entityData.set(DATA_RELOAD, 20);
				return;
			}
		}
		Vec3 aim = new Vec3(target.getX() + 0.5, level.getMinY(), target.getZ() + 0.5);
		double dist = Math.sqrt(Mth.square(aim.x - this.getX()) + Mth.square(aim.z - this.getZ()));
		if (dist < type.minRange || dist > type.maxRange) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.ship_out_of_range", (int) dist).withStyle(ChatFormatting.RED));
			this.entityData.set(DATA_RELOAD, 20);
			return;
		}
		String blocker = launchBlocker(level);
		if (blocker != null) {
			player.sendOverlayMessage(Component.translatable(blocker).withStyle(ChatFormatting.RED));
			this.entityData.set(DATA_RELOAD, 20);
			return;
		}
		launch(level, type, aim.add((this.random.nextDouble() - 0.5) * 8.0, 0.0, (this.random.nextDouble() - 0.5) * 8.0));
		player.sendOverlayMessage(Component.translatable("message.militarymod.ship_missile_away", Component.translatable("hud.militarymod.slot." + type.getSerializedName()),
			stock()).withStyle(ChatFormatting.GOLD));
	}

	private int count(MissileType type) {
		return type == MissileType.CRUISE ? cruise() : ballistic();
	}

	/** Takes a missile out of its tube and sends it up through the hatch; the hatch of that tube opens for a moment. */
	private void launch(ServerLevel level, MissileType type, Vec3 aim) {
		int tube = Mth.clamp(TUBES - stock(), 0, TUBES - 1);
		if (type == MissileType.CRUISE) {
			this.entityData.set(DATA_CRUISE, cruise() - 1);
		} else {
			this.entityData.set(DATA_BALLISTIC, ballistic() - 1);
		}
		this.entityData.set(DATA_RELOAD, TUBE_INTERVAL);
		hatchTimers[tube] = HATCH_OPEN_TICKS;
		this.entityData.set(DATA_HATCHES, this.entityData.get(DATA_HATCHES) | 1 << tube);
		revealTicks = REVEAL_TICKS;
		Vec3 hatch = toWorld(tube % 2 == 0 ? TUBE_X : -TUBE_X, HULL_H, TUBE_Z[tube / 2 % TUBE_Z.length]);
		Vec3 start = hatch.add(0.0, -0.5, 0.0);
		level.addFreshEntity(LongRangeMissile.ascent(level, type, start, aim));
		level.playSound(null, hatch.x, hatch.y, hatch.z, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.NEUTRAL, 3.0F, 0.5F);
		level.playSound(null, hatch.x, hatch.y, hatch.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 3.0F, 0.5F);
		level.playSound(null, hatch.x, hatch.y, hatch.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.NEUTRAL, 5.0F, 0.4F);
		level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, hatch.x, hatch.y - 1.0, hatch.z, 60, 0.5, 1.5, 0.5, 0.2);
		level.sendParticles(ParticleTypes.BUBBLE, hatch.x, hatch.y, hatch.z, 40, 0.8, 0.8, 0.8, 0.3);
		level.sendParticles(ParticleTypes.CLOUD, hatch.x, hatch.y, hatch.z, 12, 0.5, 0.3, 0.5, 0.05);
	}

	// ------------------------------------------------------------------ fire control

	/** Opens the fire control: coordinates, one missile or a salvo. */
	private void openConsole(ServerPlayer player) {
		takeTargetFromMemory(player, false);
		BlockPos target = target();
		int tx = target != null ? target.getX() : this.getBlockX();
		int tz = target != null ? target.getZ() : this.getBlockZ();
		ServerPlayNetworking.send(player, new ModNetworking.OpenConsolePayload(this.blockPosition(), ModNetworking.MODE_SUBMARINE, this.getId(),
			tx, tz, 1, cruise(), ballistic(), 0, 0, 0, 0, 0, java.util.List.of()));
	}

	/** An action of the fire control (see {@link CommandCenterBlock#handleAction}). */
	public void handleConsole(ServerPlayer player, int x, int z, int action) {
		if (!(this.level() instanceof ServerLevel level) || seatOf(player) < 0) {
			return;
		}
		this.entityData.set(DATA_TARGET, java.util.Optional.of(new BlockPos(x, level.getMinY(), z)));
		if (action == CommandCenterBlock.ACTION_SAVE) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.target_saved", x, z).withStyle(ChatFormatting.GREEN));
			return;
		}
		if (!salvo.isEmpty() || reload() > 0) {
			player.sendSystemMessage(Component.translatable("message.militarymod.sub_busy").withStyle(ChatFormatting.RED));
			return;
		}
		String blocker = launchBlocker(level);
		if (blocker != null) {
			player.sendSystemMessage(Component.translatable(blocker).withStyle(ChatFormatting.RED));
			return;
		}
		Vec3 target = new Vec3(x + 0.5, level.getMinY(), z + 0.5);
		double dist = Math.sqrt(Mth.square(target.x - this.getX()) + Mth.square(target.z - this.getZ()));
		boolean one = action == CommandCenterBlock.ACTION_FIRE_ONE;
		int ballistic = ballistic();
		int cruise = cruise();
		int outOfRange = 0;
		MissileType first = selectedMissile();
		int queued = 0;
		// the selected kind goes first, then the other one
		for (MissileType type : new MissileType[] {first, first == MissileType.CRUISE ? MissileType.BALLISTIC : MissileType.CRUISE}) {
			int available = type == MissileType.CRUISE ? cruise : ballistic;
			if (available <= 0) {
				continue;
			}
			if (dist < type.minRange || dist > type.maxRange) {
				outOfRange += available;
				continue;
			}
			for (int i = 0; i < available && (!one || queued == 0); i++) {
				Vec3 aim = queued == 0 ? target : target.add((this.random.nextDouble() * 2 - 1) * 6, 0, (this.random.nextDouble() * 2 - 1) * 6);
				salvo.add(new PendingShot(type, aim));
				queued++;
			}
		}
		if (queued > 0) {
			salvoTimer = 0;
			int seconds = salvo.get(0).type().flightSeconds(dist) + queued * TUBE_INTERVAL / 20;
			player.sendSystemMessage(Component.translatable("message.militarymod.missiles_launched", queued, x, z, seconds).withStyle(ChatFormatting.GOLD));
			this.playSound(SoundEvents.BEACON_ACTIVATE, 1.0F, 1.4F);
		} else if (outOfRange > 0) {
			player.sendSystemMessage(Component.translatable("message.militarymod.out_of_range", (int) dist).withStyle(ChatFormatting.RED));
		} else {
			player.sendSystemMessage(Component.translatable("message.militarymod.no_missiles").withStyle(ChatFormatting.RED));
		}
	}

	private void tickSalvo(ServerLevel level) {
		if (salvo.isEmpty()) {
			return;
		}
		if (--salvoTimer > 0) {
			return;
		}
		PendingShot shot = salvo.remove(0);
		if (count(shot.type()) > 0 && launchBlocker(level) == null) {
			launch(level, shot.type(), shot.aim());
			salvoTimer = TUBE_INTERVAL;
		} else {
			// out of missiles, or the boat is moving / roofed over now: the rest of the salvo is cancelled
			salvo.clear();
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
		int reload = reload();
		if (reload > 0) {
			this.entityData.set(DATA_RELOAD, reload - 1);
		}
		if (revealTicks > 0) {
			revealTicks--;
		}
		if (sonarTicks > 0) {
			sonarTicks--;
		}
		if (pingWarnCooldown > 0) {
			pingWarnCooldown--;
		}
		int mask = this.entityData.get(DATA_HATCHES);
		for (int i = 0; i < TUBES; i++) {
			if (hatchTimers[i] > 0 && --hatchTimers[i] == 0) {
				mask &= ~(1 << i);
			}
		}
		if (mask != this.entityData.get(DATA_HATCHES)) {
			this.entityData.set(DATA_HATCHES, mask);
		}
		tickSalvo(level);
		for (int i = 0; i < SEATS; i++) {
			if (this.entityData.get(DATA_SEAT[i]) >= 0 && occupant(i) == null) {
				this.entityData.set(DATA_SEAT[i], -1);
			}
		}
		// nobody on board drowns: the boat has air for everyone
		for (Entity passenger : this.getPassengers()) {
			if (passenger instanceof LivingEntity living) {
				living.setAirSupply(living.getMaxAirSupply());
			}
		}
		if (this.isVehicle() && ++engineSound >= 26) {
			engineSound = 0;
			this.playSound(Math.abs(speed) > 0.04 ? SoundEvents.MINECART_RIDING : SoundEvents.BEACON_AMBIENT, 0.6F, 0.3F);
		}
	}

	private void clientTick() {
		System.arraycopy(hatchOpen, 0, hatchOpenO, 0, TUBES);
		for (int i = 0; i < TUBES; i++) {
			float want = hatchOpen(i) ? 1.0F : 0.0F;
			hatchOpen[i] += Mth.clamp(want - hatchOpen[i], -0.12F, 0.12F);
		}
		propellerO = propeller;
		float speed = speedNow();
		propeller += speed * 70.0F;
		if (Math.abs(speed) > 0.04F && this.tickCount % 2 == 0) {
			Vec3 stern = toWorld(0.0, HULL_H * 0.5, -15.5);
			this.level().addParticle(ParticleTypes.BUBBLE, stern.x + (this.random.nextDouble() - 0.5), stern.y + (this.random.nextDouble() - 0.5), stern.z + (this.random.nextDouble() - 0.5),
				0.0, 0.05, 0.0);
		}
		// on the surface: a bow wave and a foamy wake
		if (depth() < SAIL_TOP - HULL_H && Math.abs(speed) > 0.05F) {
			double sea = this.getY() + HULL_H + depth();
			for (int side = -1; side <= 1; side += 2) {
				Vec3 flank = toWorld(side * 2.0, 0.0, 11.0);
				if (this.random.nextFloat() < Math.abs(speed) * 2.0F) {
					this.level().addParticle(ParticleTypes.SPLASH, flank.x, sea + 0.05, flank.z, side * 0.04, 0.2, 0.0);
				}
			}
			Vec3 trail = toWorld((this.random.nextDouble() - 0.5) * 3.0, 0.0, -15.0 - this.random.nextDouble() * 4.0);
			this.level().addParticle(ParticleTypes.CLOUD, trail.x, sea + 0.1, trail.z, 0.0, 0.015, 0.0);
		}
	}

	// ------------------------------------------------------------------ misc behaviour

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (source.is(ModDamageTypes.BULLET)) {
			damage *= 0.1F;
		}
		// the water takes the force out of blasts and shells: a boat that is deep down hardly feels them (torpedoes and mines are made for it)
		boolean waterWeapon = source.getDirectEntity() instanceof TorpedoEntity || source.getDirectEntity() instanceof SeaMineEntity;
		if (!waterWeapon && submerged() && (source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypeTags.IS_PROJECTILE))) {
			damage *= 0.4F;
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
			// the warheads in the tubes go off one after the other, an empty boat only breaks apart
			int blasts = stock() == 0 ? 1 : Math.min(4, 1 + stock() / 2);
			for (int i = 0; i < blasts; i++) {
				Vec3 at = toWorld((this.random.nextDouble() - 0.5) * BEAM * 0.5, HULL_H * 0.8, -2.0 - this.random.nextDouble() * 8.0);
				level.explode(this, at.x, at.y, at.z, 3.0F + stock() * 0.25F, true, Level.ExplosionInteraction.NONE);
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

	/** The HUD shows the hull; the vanilla heart row for a 320 HP vehicle would cover the screen. */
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
	public boolean isAffectedByPotions() {
		return false;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return true;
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
		return 0.8F;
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
		output.putInt("Cruise", cruise());
		output.putInt("Ballistic", ballistic());
		output.putInt("Selected", this.entityData.get(DATA_SELECTED));
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		owner = input.read("Owner", UUIDUtil.CODEC).orElse(null);
		this.entityData.set(DATA_TARGET, input.read("Target", BlockPos.CODEC).map(java.util.Optional::of).orElse(java.util.Optional.empty()));
		this.entityData.set(DATA_CRUISE, Mth.clamp(input.getIntOr("Cruise", 0), 0, TUBES));
		this.entityData.set(DATA_BALLISTIC, Mth.clamp(input.getIntOr("Ballistic", 0), 0, TUBES - cruise()));
		this.entityData.set(DATA_SELECTED, input.getIntOr("Selected", 1) == 0 ? 0 : 1);
	}
}
