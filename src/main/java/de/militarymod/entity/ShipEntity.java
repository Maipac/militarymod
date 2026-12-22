package de.militarymod.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.militarymod.block.SamSiteBlockEntity;
import de.militarymod.item.AmmoHelper;
import de.militarymod.item.ModItems;
import de.militarymod.item.TargetMemoryItem;
import de.militarymod.missile.MissileType;
import de.militarymod.network.ModNetworking;
import de.militarymod.team.Team;
import de.militarymod.team.Teams;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Warships that really sail: a destroyer with a gun turret and anti-aircraft guns, a missile cruiser whose
 * vertical launch cells fire cruise and ballistic missiles at the target of the target memory, and an
 * aircraft carrier with a hangar that launches and recovers jets.
 *
 * <p>Passengers sit in fixed seats (the first one is the captain). W / S set the throttle, A / D the rudder,
 * left-click fires the weapon of the seat, {@code V} switches it. All ships defend themselves against aircraft
 * with surface-to-air missiles loaded by hand.
 *
 * <p>Model space and seat offsets: x is positive to port (left), z positive to the bow, y above the waterline.
 */
public class ShipEntity extends Mob implements HullOwner, Owned, Crewed {
	/**
	 * One box of the hull ({@link ShipPart}): the centre ({@code x} to port, {@code z} to the bow) and half the size of a
	 * rectangle in the ship's own frame, and its top above the waterline. Taken from the models (tools/gen_ships.py).
	 */
	public record Piece(double x, double z, double hx, double hz, double top) {}

	public enum Type {
		DESTROYER(260.0F, 8.0F, 7.0F, 0.50, 0.9F, 1.7F, 30.0, 5.0, 8,
			new Vec3[] {new Vec3(0, 3.5, 1.3), new Vec3(0, 3.4, 4.6), new Vec3(0, 3.2, -11.0), new Vec3(1.4, 1.75, 4.5)},
			new Vec3(0, 3.0, -13.6), 1.75,
			new Piece[] {
				// hull plates, stern to bow
				new Piece(0, -12, 2.5, 3.0, 2.2), new Piece(0, -6, 2.5, 3.0, 2.2), new Piece(0, 0, 2.5, 3.0, 2.2), new Piece(0, 6, 2.3, 3.0, 2.2), new Piece(0, 12, 1.0, 3.0, 2.2),
				// AA mount and SAM rack, funnels, deckhouse with the bridge, forward turret
				new Piece(0, -12.25, 1.0, 2.75, 3.6), new Piece(0, -7.5, 1.1, 3.0, 4.5), new Piece(0, -0.75, 1.75, 3.25, 4.5), new Piece(0, 8.5, 1.3, 1.3, 3.5)}),
		CRUISER(340.0F, 10.0F, 8.0F, 0.42, 0.7F, 1.3F, 34.0, 6.0, 8,
			new Vec3[] {new Vec3(0, 4.0, 0.6), new Vec3(0, 1.75, 2.0), new Vec3(2.1, 1.75, -7.0), new Vec3(-2.1, 1.75, -7.0)},
			new Vec3(0, 3.0, -16.0), 1.75,
			new Piece[] {
				new Piece(0, -13.5, 3.0, 3.5, 2.2), new Piece(0, -6.5, 3.0, 3.5, 2.2), new Piece(0, 0.5, 3.0, 3.5, 2.2), new Piece(0, 7.5, 2.8, 3.5, 2.2), new Piece(0, 14, 1.4, 3.0, 2.2),
				// funnels, deckhouse with the bridge, forward gun
				new Piece(0, -9.5, 1.3, 3.5, 4.5), new Piece(0, -1.25, 2.25, 2.75, 5.25), new Piece(0, 11, 0.9, 1.0, 2.7)}),
		CARRIER(900.0F, 16.0F, 14.0F, 0.30, 0.45F, 0.65F, 72.0, 20.0, 4,
			new Vec3[] {new Vec3(-7.8, 8.6, 0.0), new Vec3(-4.0, 3.4, 8.0), new Vec3(7.5, 3.4, 8.0), new Vec3(7.5, 3.4, 11.0)},
			new Vec3(8.9, 4.2, -26.0), 3.4,
			new Piece[] {
				// the flight deck (just above it, so aircraft taking off are not inside the boxes), the trimmed bow and the island
				new Piece(0, -30, 10.0, 6.0, 3.5), new Piece(0, -18, 10.0, 6.0, 3.5), new Piece(0, -6, 10.0, 6.0, 3.5), new Piece(0, 6, 10.0, 6.0, 3.5),
				new Piece(0, 17.5, 10.0, 5.5, 3.5), new Piece(0, 25.5, 8.0, 2.5, 3.5), new Piece(0, 30, 5.5, 2.0, 3.5), new Piece(0, 33.5, 3.0, 1.5, 3.5),
				new Piece(-7.75, -2, 2.25, 6.0, 8.6)});

		public final float health;
		public final float armor;
		/** Footprint of the hitbox: the model is far bigger, the hull is kept from the shore by probes instead. */
		public final float width;
		public final double maxSpeed;
		final float accel;
		final float turn;
		/** Length and beam of the hull in blocks. */
		public final double length;
		public final double beam;
		public final int samCapacity;
		final Vec3[] seats;
		final Vec3 samLauncher;
		/** Height of the deck above the waterline. */
		public final double deck;
		private final Piece[] pieces;

		Type(float health, float armor, float width, double maxSpeed, float accel, float turn, double length, double beam, int samCapacity,
			Vec3[] seats, Vec3 samLauncher, double deck, Piece[] pieces) {
			this.health = health;
			this.armor = armor;
			this.width = width;
			this.maxSpeed = maxSpeed;
			this.accel = accel;
			this.turn = turn;
			this.length = length;
			this.beam = beam;
			this.samCapacity = samCapacity;
			this.seats = seats;
			this.samLauncher = samLauncher;
			this.deck = deck;
			this.pieces = pieces;
		}

		/** The boxes of the hull, see {@link ShipPart}. */
		public Piece[] pieces() {
			return pieces;
		}

		public int seatCount() {
			return seats.length;
		}

		/** Interceptor missiles of the anti-missile defence. */
		public int interceptorCapacity() {
			return switch (this) {
				case DESTROYER -> 8;
				case CRUISER -> 16;
				case CARRIER -> 8;
			};
		}

		public String key() {
			return name().toLowerCase(java.util.Locale.ROOT);
		}

		public Item item() {
			return switch (this) {
				case DESTROYER -> ModItems.DESTROYER;
				case CRUISER -> ModItems.MISSILE_CRUISER;
				case CARRIER -> ModItems.CARRIER_SHIP;
			};
		}

		public EntityType<ShipEntity> entity() {
			return switch (this) {
				case DESTROYER -> ModEntities.DESTROYER;
				case CRUISER -> ModEntities.MISSILE_CRUISER;
				case CARRIER -> ModEntities.CARRIER_SHIP;
			};
		}
	}

	/** Client -> server actions (see {@link #control}). */
	public static final int ACTION_PRIMARY = 0;
	public static final int ACTION_SECONDARY = 1;
	/** Destroyer: move to the next free station. */
	public static final int ACTION_SEAT = 3;
	/** Cycle the air-defence mode (same options as the SAM site). */
	public static final int ACTION_AA_MODE = 4;
	/** Destroyer stations: the helm on the bridge, the bow gun, the flak mount at the stern and a passenger seat. */
	public static final int STATION_BRIDGE = 0;
	public static final int STATION_GUN = 1;
	public static final int STATION_FLAK = 2;

	/** The hull sits this deep in the water. */
	public static final double DRAFT = 1.2;
	public static final int VLS_CELLS = 8;
	public static final int HANGAR = 6;
	/** Kinds of aircraft the hangar takes: fighter, strike jet, spy plane, attack helicopter, ground attacker, air superiority fighter. */
	public static final int AIRCRAFT_KINDS = 6;
	public static final int KIND_HELICOPTER = 3;
	public static final int KIND_WARTHOG = 4;
	public static final int KIND_RAPTOR = 5;
	public static final int GUN_RELOAD = 50;
	public static final int AA_RELOAD = 5;
	private static final int SAM_RELOAD = 50;
	private static final int VLS_INTERVAL = 14;
	private static final double SAM_RANGE = 150.0;
	/** Anti-missile defence: pause between two interceptors, and how far out incoming missiles are picked up. */
	private static final int INTERCEPT_RELOAD = 4;
	private static final double INTERCEPT_RANGE = 220.0;
	private static final int INTERCEPT_LOOKAHEAD = 140;
	/** Jets that left the deck are not caught again for this long. */
	private static final int RECOVERY_GRACE = 140;
	/** The arresting gear catches a jet that is no faster than this (blocks per tick) relative to the ship ... */
	public static final double RECOVERY_SPEED = 1.2;
	/** ... and between these heights above the deck. */
	public static final double RECOVERY_LOW = -1.5;
	public static final double RECOVERY_HIGH = 9.0;
	/** Helicopters are caught when they hover low over the deck and are hardly faster than the ship: relative speed and height. */
	public static final double RECOVERY_SPEED_HELI = 0.5;
	public static final double RECOVERY_HIGH_HELI = 3.0;
	/** Pilots this close to a carrier get landing guidance. */
	public static final double GUIDE_RANGE = 320.0;
	/** Landing guidance states ({@link ModNetworking.CarrierApproachPayload#state()}). */
	public static final int LAND_APPROACH = 0;
	public static final int LAND_CLEAR = 1;
	public static final int LAND_FAST = 2;
	public static final int LAND_HIGH = 3;
	public static final int LAND_LOW = 4;
	public static final int LAND_FULL = 5;
	public static final int LAND_FOREIGN = 6;

	private static final EntityDataAccessor<Integer> DATA_SAM = SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_INTERCEPT = SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_RELOAD = SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.INT);
	/** Cruiser: cruise missiles in the cells, ballistic missiles, and the type that is selected. */
	private static final EntityDataAccessor<Integer> DATA_CRUISE = SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_BALLISTIC = SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_SELECTED = SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.INT);
	/** Carrier: fighters, strike jets and spy planes in the hangar. */
	private static final EntityDataAccessor<Integer> DATA_FIGHTERS = SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_STRIKERS = SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_SPIES = SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_HELIS = SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_WARTHOGS = SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_RAPTORS = SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.INT);
	/** Cruiser: the marked target (synched for the HUD). */
	private static final EntityDataAccessor<java.util.Optional<BlockPos>> DATA_TARGET = SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
	/** Air-defence mode, the same four as the SAM site ({@link SamSiteBlockEntity#MODE_FOREIGN} ... {@link SamSiteBlockEntity#MODE_OFF}). */
	private static final EntityDataAccessor<Integer> DATA_AA_MODE = SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.INT);
	/** Destroyer: the entity id of whoever mans each station, or -1. */
	private static final EntityDataAccessor<Integer> DATA_STATION_0 = SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_STATION_1 = SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_STATION_2 = SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_STATION_3 = SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.INT);
	@SuppressWarnings("unchecked")
	private static final EntityDataAccessor<Integer>[] DATA_STATION = new EntityDataAccessor[] {DATA_STATION_0, DATA_STATION_1, DATA_STATION_2, DATA_STATION_3};
	/** Whether the AA gun of the destroyer / the sensor turret of the others is manned (for the renderer). */
	/** The nearest foreign submarine the sonar hears: distance in blocks (-1 = none), bearing as a yaw, bit 0 = mine near, bit 1 = torpedo in the water. */
	private static final EntityDataAccessor<Integer> DATA_SONAR_DIST = SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> DATA_SONAR_YAW = SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Integer> DATA_SONAR_FLAGS = SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> DATA_TURRET_YAW = SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DATA_TURRET_PITCH = SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DATA_AA_YAW = SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DATA_AA_PITCH = SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.FLOAT);

	/** The submarine the last sonar ping reported, so that a new contact is announced only once. */
	private @Nullable UUID sonarContact;
	private @Nullable UUID owner;
	/** The room below the deck ({@link de.militarymod.ship.ShipInteriors}), 0 while nobody has been in. */
	private int interiorId;
	/** The ship is being packed up: its room goes onto the item instead of being taken down. */
	private boolean packing;
	// helm state, simulated by whoever controls the ship (the pilot's client, or the server when empty)
	private float throttle;
	private double speed;
	private float rudder;
	private float turnRate;
	// server state
	private int gunCooldown;
	private int aaCooldown;
	private int samCooldown;
	private int interceptCooldown;
	/** Interceptors already sent at each incoming missile (entity id). */
	private final Map<Integer, Integer> engaged = new HashMap<>();
	private int samTarget = -1;
	private int vlsTimer;
	private int engineSound;
	private final Map<UUID, Long> launched = new HashMap<>();
	/**
	 * Carrier: every aircraft in the hangar with what it carries. The five counts in the synched data are only a copy of this
	 * for the HUD ({@link #syncHangar()}).
	 */
	private final List<Aircraft> bay = new ArrayList<>();
	/** The boxes of the hull ({@link ShipPart}), by index into {@link Type#pieces()}. */
	private final ShipPart[] parts;
	/** The last damage source that hurt the ship, when, and how much: one explosion reaches the hull through several boxes. */
	private @Nullable DamageSource lastHitSource;
	private long lastHitTick = -1L;
	private float lastHitDamage;

	/** An aircraft below deck: its kind (0 fighter, 1 strike jet, 2 spy plane, 3 attack helicopter, 4 A-10) and its loadout. */
	private record Aircraft(int kind, FighterJetEntity.Loadout loadout) {
		static final Codec<Aircraft> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.optionalFieldOf("Kind", 0).forGetter(Aircraft::kind),
			FighterJetEntity.Loadout.CODEC.optionalFieldOf("Loadout", FighterJetEntity.Loadout.EMPTY).forGetter(Aircraft::loadout)).apply(i, Aircraft::new));
	}

	public ShipEntity(EntityType<? extends ShipEntity> type, Level level) {
		super(type, level);
		this.setPersistenceRequired();
		this.setNoGravity(true);
		this.parts = new ShipPart[type().pieces().length];
	}

	public Type type() {
		EntityType<?> t = this.getType();
		if (t == ModEntities.MISSILE_CRUISER) {
			return Type.CRUISER;
		}
		if (t == ModEntities.CARRIER_SHIP) {
			return Type.CARRIER;
		}
		return Type.DESTROYER;
	}

	public static AttributeSupplier.Builder createAttributes(Type type) {
		return Mob.createMobAttributes()
			.add(Attributes.MAX_HEALTH, type.health)
			.add(Attributes.ARMOR, type.armor)
			.add(Attributes.ARMOR_TOUGHNESS, 4.0)
			.add(Attributes.MOVEMENT_SPEED, 0.2)
			.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
			.add(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 1.0)
			.add(Attributes.CAMERA_DISTANCE, type == Type.CARRIER ? 56.0 : 26.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_SAM, 0);
		builder.define(DATA_INTERCEPT, 0);
		builder.define(DATA_RELOAD, 0);
		builder.define(DATA_CRUISE, 0);
		builder.define(DATA_BALLISTIC, 0);
		builder.define(DATA_SELECTED, 0);
		builder.define(DATA_FIGHTERS, 0);
		builder.define(DATA_STRIKERS, 0);
		builder.define(DATA_SPIES, 0);
		builder.define(DATA_HELIS, 0);
		builder.define(DATA_WARTHOGS, 0);
		builder.define(DATA_RAPTORS, 0);
		builder.define(DATA_TARGET, java.util.Optional.empty());
		builder.define(DATA_AA_MODE, SamSiteBlockEntity.MODE_FOREIGN);
		for (EntityDataAccessor<Integer> station : DATA_STATION) {
			builder.define(station, -1);
		}
		builder.define(DATA_SONAR_DIST, -1);
		builder.define(DATA_SONAR_YAW, 0.0F);
		builder.define(DATA_SONAR_FLAGS, 0);
		builder.define(DATA_TURRET_YAW, 0.0F);
		builder.define(DATA_TURRET_PITCH, 0.0F);
		builder.define(DATA_AA_YAW, 0.0F);
		builder.define(DATA_AA_PITCH, 0.0F);
	}

	// ------------------------------------------------------------------ state for HUD and renderer

	public @Nullable UUID owner() {
		return owner;
	}

	public void setOwner(@Nullable UUID owner) {
		this.owner = owner;
	}

	/** Range of the hull sonar of this ship in blocks; the big carrier hears the least (it is loud itself and has no towed array). */
	public double sonarRange() {
		return switch (type()) {
			case DESTROYER -> 160.0;
			case CRUISER -> 180.0;
			case CARRIER -> 110.0;
		};
	}

	/** Distance in blocks to the nearest foreign submarine the sonar hears, or -1. */
	public int sonarDistance() {
		return this.entityData.get(DATA_SONAR_DIST);
	}

	/** Bearing of that contact as a yaw. */
	public float sonarYaw() {
		return this.entityData.get(DATA_SONAR_YAW);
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

	public int sam() {
		return this.entityData.get(DATA_SAM);
	}

	public int interceptors() {
		return this.entityData.get(DATA_INTERCEPT);
	}

	public int reload() {
		return this.entityData.get(DATA_RELOAD);
	}

	public int cruise() {
		return this.entityData.get(DATA_CRUISE);
	}

	public int ballistic() {
		return this.entityData.get(DATA_BALLISTIC);
	}

	public MissileType selectedMissile() {
		return this.entityData.get(DATA_SELECTED) == 0 ? MissileType.CRUISE : MissileType.BALLISTIC;
	}

	/** Aircraft in the hangar: 0 fighters, 1 strike jets, 2 spy planes, 3 attack helicopters, 4 A-10s, 5 Raptors. */
	public int hangar(int kind) {
		return this.entityData.get(kind == 0 ? DATA_FIGHTERS : kind == 1 ? DATA_STRIKERS : kind == 2 ? DATA_SPIES : kind == KIND_HELICOPTER ? DATA_HELIS
			: kind == KIND_RAPTOR ? DATA_RAPTORS : DATA_WARTHOGS);
	}

	public int hangarTotal() {
		return hangar(0) + hangar(1) + hangar(2) + hangar(3) + hangar(KIND_WARTHOG) + hangar(KIND_RAPTOR);
	}

	/** The kind of aircraft the next launch takes (carrier): the selected one, or the next that is there. */
	public int selectedAircraft() {
		int s = this.entityData.get(DATA_SELECTED);
		for (int i = 0; i < AIRCRAFT_KINDS; i++) {
			int k = (s + i) % AIRCRAFT_KINDS;
			if (hangar(k) > 0) {
				return k;
			}
		}
		return s % AIRCRAFT_KINDS;
	}

	public int aaMode() {
		return this.entityData.get(DATA_AA_MODE);
	}

	public boolean airDefenseAuto() {
		return aaMode() != SamSiteBlockEntity.MODE_OFF;
	}

	public @Nullable BlockPos target() {
		return this.entityData.get(DATA_TARGET).orElse(null);
	}

	public float throttle() {
		return throttle;
	}

	/** Horizontal speed in blocks per tick, measured from the movement (the helm state only lives on the captain's client). */
	public double speed() {
		double dx = this.getX() - this.xo;
		double dz = this.getZ() - this.zo;
		return Math.sqrt(dx * dx + dz * dz);
	}

	public float turretYaw() {
		return this.entityData.get(DATA_TURRET_YAW);
	}

	public float turretPitch() {
		return this.entityData.get(DATA_TURRET_PITCH);
	}

	public float aaYaw() {
		return this.entityData.get(DATA_AA_YAW);
	}

	public float aaPitch() {
		return this.entityData.get(DATA_AA_PITCH);
	}

	/** The seat of a passenger, or -1: the boarding order, on the destroyer the station that is manned. */
	public int seatOf(Entity passenger) {
		if (type() == Type.DESTROYER) {
			int id = passenger.getId();
			for (int i = 0; i < DATA_STATION.length; i++) {
				if (this.entityData.get(DATA_STATION[i]) == id) {
					return i;
				}
			}
			return -1;
		}
		return this.getPassengers().indexOf(passenger);
	}

	/** Whoever is at a station of the destroyer (the seats of the other ships are in boarding order). */
	public @Nullable Entity occupant(int seat) {
		if (type() != Type.DESTROYER) {
			return seat >= 0 && seat < this.getPassengers().size() ? this.getPassengers().get(seat) : null;
		}
		int id = this.entityData.get(DATA_STATION[seat]);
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

	/** The captain steers from wherever they sit. */
	public boolean isCaptain(Entity passenger) {
		return this.getFirstPassenger() == passenger;
	}

	/** The team of the crew, or of whoever set the ship up when nobody is aboard. */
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

	/** Whether this player may go into the room below the deck (owner, team, or anybody when the ship has no owner). */
	public boolean canEnter(Player player) {
		return canUse(player);
	}

	/** The room below the deck (0 = none yet). */
	public int interiorId() {
		return interiorId;
	}

	public void setInteriorId(int id) {
		this.interiorId = id;
	}

	/**
	 * How far a point is from the hull in the water plane (0 when over the hull); far away when it is much too high
	 * or low to step on board.
	 */
	public double distanceToHull(Vec3 point) {
		Vec3 d = point.subtract(this.position());
		Vec3 local = new Vec3(d.x, 0.0, d.z).yRot(this.getYRot() * Mth.DEG_TO_RAD);
		double ly = d.y - DRAFT;
		if (ly < -8.0 || ly > type().deck + 10.0) {
			return Double.MAX_VALUE;
		}
		double ox = Math.max(Math.abs(local.x) - type().beam / 2.0, 0.0);
		double oz = Math.max(Math.abs(local.z) - type().length / 2.0, 0.0);
		return Math.sqrt(ox * ox + oz * oz);
	}

	/** Transforms a point of the ship's own frame (x to port, y above the waterline, z to the bow) into the world. */
	public Vec3 toWorld(double x, double y, double z) {
		Vec3 flat = new Vec3(x, 0.0, z).yRot(-this.getYRot() * Mth.DEG_TO_RAD);
		return this.position().add(flat.x, DRAFT + y, flat.z);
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
		Type type = type();
		if (!canUse(player)) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.ship_not_yours").withStyle(ChatFormatting.RED));
			return InteractionResult.SUCCESS;
		}
		if (type == Type.CRUISER && !player.isSecondaryUseActive() && takeTargetFromMemory(player, false)) {
			// a new target on the target memory the player carries is taken over (that click does nothing else)
			return InteractionResult.SUCCESS;
		}
		if (held.is(Items.IRON_BLOCK) && this.getHealth() < this.getMaxHealth()) {
			this.heal(this.getMaxHealth() * 0.2F);
			held.consume(1, player);
			this.playSound(SoundEvents.ANVIL_USE, 1.0F, 1.0F);
		} else if (held.is(ModItems.SAM_MISSILE)) {
			int room = type.samCapacity - sam();
			if (room <= 0) {
				player.sendOverlayMessage(Component.translatable("message.militarymod.ship_full").withStyle(ChatFormatting.RED));
			} else {
				int n = Math.min(room, held.getCount());
				this.entityData.set(DATA_SAM, sam() + n);
				held.consume(n, player);
				this.playSound(SoundEvents.IRON_TRAPDOOR_CLOSE, 1.0F, 0.6F);
				player.sendOverlayMessage(Component.translatable("message.militarymod.ship_sam_loaded", sam(), type.samCapacity).withStyle(ChatFormatting.GREEN));
			}
		} else if (held.is(ModItems.INTERCEPTOR)) {
			int room = type.interceptorCapacity() - interceptors();
			if (room <= 0) {
				player.sendOverlayMessage(Component.translatable("message.militarymod.ship_full").withStyle(ChatFormatting.RED));
			} else {
				int n = Math.min(room, held.getCount());
				this.entityData.set(DATA_INTERCEPT, interceptors() + n);
				held.consume(n, player);
				this.playSound(SoundEvents.IRON_TRAPDOOR_CLOSE, 1.0F, 0.8F);
				player.sendOverlayMessage(Component.translatable("message.militarymod.ship_interceptor_loaded", interceptors(), type.interceptorCapacity()).withStyle(ChatFormatting.GREEN));
			}
		} else if (type == Type.CRUISER && MissileType.fromStack(held) != MissileType.NONE) {
			loadMissile(player, held, MissileType.fromStack(held));
		} else if (type == Type.CARRIER && hangarKind(held) >= 0) {
			loadAircraft(player, held, hangarKind(held));
		} else if (held.isEmpty() && player.isSecondaryUseActive()) {
			packUp(player);
		} else if (!player.isSecondaryUseActive()) {
			if (this.getPassengers().size() >= type.seatCount()) {
				player.sendOverlayMessage(Component.translatable("message.militarymod.ship_full_crew").withStyle(ChatFormatting.RED));
			} else {
				player.startRiding(this);
				player.sendOverlayMessage(Component.translatable("message.militarymod.ship_boarded", this.getName(),
					Component.translatable("message.militarymod.ship_seat." + type.key() + "." + seatOf(player))).withStyle(ChatFormatting.GREEN));
			}
		}
		return InteractionResult.SUCCESS;
	}

	/**
	 * The cruiser takes the target of the target memory the player carries. Returns true when that changed the ship's
	 * target ({@code quiet} leaves out the confirmation, for the fire command).
	 */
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

	private void loadMissile(Player player, ItemStack held, MissileType missile) {
		if (!missile.tactical()) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.ship_tactical_only").withStyle(ChatFormatting.RED));
			return;
		}
		int room = VLS_CELLS - cruise() - ballistic();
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
		this.playSound(SoundEvents.PISTON_EXTEND, 1.0F, 0.7F);
		player.sendOverlayMessage(Component.translatable("message.militarymod.ship_cells", cruise(), ballistic(), VLS_CELLS).withStyle(ChatFormatting.GREEN));
	}

	/** Which kind of aircraft an item is: 0 fighter, 1 strike jet, 2 spy plane, 3 attack helicopter, 4 A-10, 5 Raptor, -1 something else. */
	public static int hangarKind(ItemStack stack) {
		if (stack.is(ModItems.FIGHTER_JET)) {
			return 0;
		}
		if (stack.is(ModItems.STRIKE_JET)) {
			return 1;
		}
		if (stack.is(ModItems.ATTACK_HELICOPTER)) {
			return KIND_HELICOPTER;
		}
		if (stack.is(ModItems.WARTHOG)) {
			return KIND_WARTHOG;
		}
		if (stack.is(ModItems.RAPTOR)) {
			return KIND_RAPTOR;
		}
		return stack.is(ModItems.SPY_PLANE) ? 2 : -1;
	}

	/** The jet of a kind 0 to 2, 4 or 5 (the helicopter is no {@link FighterJetEntity}, see {@link #launchHelicopter}). */
	public static EntityType<? extends FighterJetEntity> aircraftType(int kind) {
		return kind == 0 ? ModEntities.FIGHTER_JET : kind == 1 ? ModEntities.STRIKE_JET : kind == KIND_WARTHOG ? ModEntities.WARTHOG
			: kind == KIND_RAPTOR ? ModEntities.RAPTOR : ModEntities.SPY_PLANE;
	}

	private static Item aircraftItem(int kind) {
		return kind == 0 ? ModItems.FIGHTER_JET : kind == 1 ? ModItems.STRIKE_JET : kind == 2 ? ModItems.SPY_PLANE
			: kind == KIND_WARTHOG ? ModItems.WARTHOG : kind == KIND_RAPTOR ? ModItems.RAPTOR : ModItems.ATTACK_HELICOPTER;
	}

	/** What the rockets and the bombs of a loadout are: the Raptor's missile bays hold radar and heat-seeking air-to-air missiles instead. */
	private static Item rocketItem(int kind) {
		return kind == KIND_RAPTOR ? ModItems.AIM_120 : ModItems.ROCKET;
	}

	private static Item bombItem(int kind) {
		return kind == KIND_RAPTOR ? ModItems.AIM_9 : ModItems.AIRCRAFT_BOMB;
	}

	/** What the {@code missiles} of a loadout are: cruise missiles on the strike jet, guided missiles on the helicopter and the A-10. */
	private static Item missileItem(int kind) {
		return kind == KIND_HELICOPTER || kind == KIND_WARTHOG ? ModItems.GUIDED_MISSILE : ModItems.CRUISE_MISSILE;
	}

	/** Lowers an aircraft into the hangar together with the rockets, bombs or missiles it still carries. */
	private void stow(int kind, FighterJetEntity.Loadout loadout) {
		bay.add(new Aircraft(kind, loadout));
		syncHangar();
	}

	/** Takes the aircraft of this kind that has been in the hangar longest; it keeps its loadout. */
	private FighterJetEntity.Loadout takeOut(int kind) {
		for (int i = 0; i < bay.size(); i++) {
			if (bay.get(i).kind() == kind) {
				FighterJetEntity.Loadout loadout = bay.remove(i).loadout();
				syncHangar();
				return loadout;
			}
		}
		return FighterJetEntity.Loadout.EMPTY;
	}

	/** Copies the counts of {@link #bay} into the synched data the HUD reads. */
	private void syncHangar() {
		int[] counts = new int[AIRCRAFT_KINDS];
		for (Aircraft aircraft : bay) {
			counts[aircraft.kind()]++;
		}
		this.entityData.set(DATA_FIGHTERS, counts[0]);
		this.entityData.set(DATA_STRIKERS, counts[1]);
		this.entityData.set(DATA_SPIES, counts[2]);
		this.entityData.set(DATA_HELIS, counts[KIND_HELICOPTER]);
		this.entityData.set(DATA_WARTHOGS, counts[KIND_WARTHOG]);
		this.entityData.set(DATA_RAPTORS, counts[KIND_RAPTOR]);
	}

	private void loadAircraft(Player player, ItemStack held, int kind) {
		if (hangarTotal() >= HANGAR) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.ship_hangar_full").withStyle(ChatFormatting.RED));
			return;
		}
		stow(kind, FighterJetEntity.Loadout.EMPTY);
		held.consume(1, player);
		this.playSound(SoundEvents.IRON_DOOR_CLOSE, 1.0F, 0.6F);
		player.sendOverlayMessage(Component.translatable("message.militarymod.ship_hangar", hangarTotal(), HANGAR).withStyle(ChatFormatting.GREEN));
	}

	private void packUp(Player player) {
		if (!this.getPassengers().isEmpty() || !(this.level() instanceof ServerLevel level)) {
			return;
		}
		if (this.getHealth() < this.getMaxHealth() * 0.5F) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.ship_too_damaged").withStyle(ChatFormatting.RED));
			return;
		}
		ItemStack item = new ItemStack(type().item());
		if (interiorId > 0) {
			var plots = de.militarymod.ship.ShipInteriors.get(level.getServer());
			var plot = plots.plot(interiorId);
			if (plot != null) {
				if (de.militarymod.ship.ShipInterior.occupied(level.getServer(), plot)) {
					player.sendOverlayMessage(Component.translatable("message.militarymod.interior_occupied").withStyle(ChatFormatting.RED));
					return;
				}
				// the room stays as it is and goes onto the item
				plots.detach(plot);
				item.set(de.militarymod.ModComponents.INTERIOR, interiorId);
			}
		}
		packing = true;
		give(player, item);
		if (sam() > 0) {
			give(player, new ItemStack(ModItems.SAM_MISSILE, sam()));
		}
		if (interceptors() > 0) {
			give(player, new ItemStack(ModItems.INTERCEPTOR, interceptors()));
		}
		if (cruise() > 0) {
			give(player, new ItemStack(ModItems.CRUISE_MISSILE, cruise()));
		}
		if (ballistic() > 0) {
			give(player, new ItemStack(ModItems.BALLISTIC_MISSILE, ballistic()));
		}
		for (Aircraft aircraft : bay) {
			FighterJetEntity.Loadout load = aircraft.loadout();
			give(player, new ItemStack(aircraftItem(aircraft.kind())));
			give(player, new ItemStack(rocketItem(aircraft.kind()), load.rockets()));
			give(player, new ItemStack(bombItem(aircraft.kind()), load.bombs()));
			give(player, new ItemStack(missileItem(aircraft.kind()), load.missiles()));
		}
		this.discard();
	}

	private static void give(Player player, ItemStack stack) {
		while (!stack.isEmpty()) {
			ItemStack part = stack.split(Math.min(stack.getCount(), stack.getMaxStackSize()));
			if (!player.getInventory().add(part) && player.level() instanceof ServerLevel level) {
				player.spawnAtLocation(level, part);
			}
		}
	}

	// ------------------------------------------------------------------ seats

	@Override
	public @Nullable LivingEntity getControllingPassenger() {
		// with a soldier at the helm the server sails the ship, whoever else is aboard
		return npcDriver() == null && this.getFirstPassenger() instanceof Player p ? p : null;
	}

	@Override
	protected boolean canAddPassenger(Entity passenger) {
		return this.getPassengers().size() < type().seatCount();
	}

	@Override
	protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
		Type type = type();
		int seat = Mth.clamp(seatOf(passenger), 0, type.seatCount() - 1);
		Vec3 s = type.seats[seat];
		Vec3 flat = new Vec3(s.x, 0.0, s.z).yRot(-this.getYRot() * Mth.DEG_TO_RAD);
		return new Vec3(flat.x, DRAFT + s.y, flat.z);
	}

	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
		Type type = type();
		double side = (seatOf(passenger) % 2 == 0 ? 1.0 : -1.0) * (type.beam / 2.0 + 2.0);
		Vec3 flat = new Vec3(side, 0.0, -2.0).yRot(-this.getYRot() * Mth.DEG_TO_RAD);
		return this.position().add(flat.x, DRAFT + 0.2, flat.z);
	}

	@Override
	protected void addPassenger(Entity passenger) {
		super.addPassenger(passenger);
		if (type() == Type.DESTROYER && !this.level().isClientSide()) {
			for (int i = 0; i < DATA_STATION.length; i++) {
				if (occupant(i) == null) {
					this.entityData.set(DATA_STATION[i], passenger.getId());
					break;
				}
			}
		}
	}

	@Override
	protected void removePassenger(Entity passenger) {
		int station = type() == Type.DESTROYER ? seatOf(passenger) : -1;
		super.removePassenger(passenger);
		if (station >= 0 && !this.level().isClientSide()) {
			this.entityData.set(DATA_STATION[station], -1);
		}
		if (this.getPassengers().isEmpty()) {
			// nobody at the helm: the ship coasts to a halt
			throttle = 0.0F;
		}
	}

	// ------------------------------------------------------------------ sailing

	@Override
	protected void tickRidden(Player controller, Vec3 riddenInput) {
		super.tickRidden(controller, riddenInput);
		this.yBodyRot = this.yHeadRot = this.getYRot();
		this.setXRot(0.0F);
	}

	@Override
	protected Vec3 getRiddenInput(Player controller, Vec3 selfInput) {
		return new Vec3(controller.xxa, 0.0, controller.zza);
	}

	@Override
	public void travel(Vec3 input) {
		Type type = type();
		boolean manned = this.getControllingPassenger() instanceof Player && this.isVehicle();
		if (manned) {
			if (input.z > 0) {
				throttle = Math.min(1.0F, throttle + 0.012F * type.accel);
			} else if (input.z < 0) {
				throttle = Math.max(-0.35F, throttle - 0.02F * type.accel);
			}
		}
		double wanted = throttle * type.maxSpeed;
		speed += (wanted - speed) * (wanted > speed ? 0.012 * type.accel : 0.02 * type.accel + 0.004);
		if (Math.abs(speed) < 0.002 && wanted == 0.0) {
			speed = 0.0;
		}
		// rudder: slow to react, and a ship only turns while it moves
		float wantedRudder = manned ? (float) -input.x : 0.0F;
		SoldierEntity helmsman = manned ? null : npcDriver();
		if (helmsman != null && this.level() instanceof ServerLevel level) {
			double water = seaLevel();
			if (!Double.isNaN(water)) {
				SeaHelm.Command command = npcHelm.steer(level, this, this, helmsman, type.maxSpeed, type.beam, Math.abs(speed),
					(x, z) -> water(x, z, water));
				throttle += Mth.clamp(command.throttle() - throttle, -0.02F * type.accel, 0.012F * type.accel);
				wantedRudder = -command.steer();
			}
		}
		rudder += (wantedRudder - rudder) * 0.1F;
		double moving = Mth.clamp(Math.abs(speed) / (type.maxSpeed * 0.6), 0.0, 1.0);
		turnRate = (float) (rudder * type.turn * moving * (speed < 0 ? -1.0 : 1.0));

		double sea = seaLevel();
		if (Double.isNaN(sea)) {
			// no water below: aground (or just placed in mid-air)
			speed = 0.0;
			throttle = 0.0F;
			this.setNoGravity(false);
			super.travel(Vec3.ZERO);
			return;
		}
		this.setNoGravity(true);
		float yaw = this.getYRot() + turnRate;
		Vec3 motion = Vec3.directionFromRotation(0.0F, yaw).scale(speed);
		Vec3 next = this.position().add(motion);
		boolean ok = seaIsClear(next, yaw, sea);
		if (!ok && seaIsClear(this.position(), this.getYRot(), sea)) {
			// the bow would run aground: stop dead, but keep the rudder working to swing round
			speed *= 0.5;
			throttle = Math.min(throttle, 0.0F);
			motion = Vec3.ZERO;
			yaw = this.getYRot();
			if (!seaIsClear(this.position(), yaw + turnRate, sea) && Math.abs(speed) < 0.05) {
				turnRate = 0.0F;
			}
		}
		this.setYRot(ok ? yaw : yaw);
		this.yBodyRot = this.yHeadRot = this.getYRot();
		double dy = Mth.clamp((sea - DRAFT - this.getY()) * 0.25, -0.25, 0.25);
		Vec3 step = new Vec3(motion.x, dy, motion.z);
		this.setDeltaMovement(step);
		this.move(MoverType.SELF, step);
		this.setDeltaMovement(this.getDeltaMovement().multiply(0.9, 0.0, 0.9));
		if (this.horizontalCollision) {
			speed *= 0.4;
		}
		this.resetFallDistance();
	}

	/** Is there enough open water here, in the direction the ship points? (Used when placing it.) */
	public boolean fitsHere() {
		double sea = seaLevel();
		return !Double.isNaN(sea) && seaIsClear(this.position(), this.getYRot(), sea);
	}

	/** Height of the water surface below the ship, or NaN when there is none. */
	private double seaLevel() {
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		int y0 = Mth.floor(this.getY() + DRAFT + 2.0);
		for (int y = y0; y >= y0 - 7; y--) {
			p.set(this.getBlockX(), y, this.getBlockZ());
			FluidState fluid = this.level().getFluidState(p);
			if (fluid.is(FluidTags.WATER)) {
				p.set(this.getBlockX(), y + 1, this.getBlockZ());
				if (!this.level().getFluidState(p).is(FluidTags.WATER)) {
					return y + fluid.getHeight(this.level(), p.below());
				}
			}
		}
		return Double.NaN;
	}

	private boolean water(double x, double z, double sea) {
		BlockPos at = BlockPos.containing(x, sea - 0.4, z);
		return this.level().getFluidState(at).is(FluidTags.WATER) && this.level().getFluidState(at.below()).is(FluidTags.WATER)
			&& this.level().getBlockState(BlockPos.containing(x, sea + 0.6, z)).getCollisionShape(this.level(), BlockPos.containing(x, sea + 0.6, z)).isEmpty();
	}

	/** Bow, stern and the corners of the hull must all be over deep enough water. */
	private boolean seaIsClear(Vec3 pos, float yaw, double sea) {
		Type type = type();
		double half = type.length / 2.0 - 1.0;
		double b = type.beam / 2.0;
		double[][] probes = {{0, half}, {0, -half}, {b, half * 0.55}, {-b, half * 0.55}, {b, -half * 0.6}, {-b, -half * 0.6}, {b, 0}, {-b, 0}};
		for (double[] p : probes) {
			Vec3 o = new Vec3(p[0], 0.0, p[1]).yRot(-yaw * Mth.DEG_TO_RAD);
			if (!water(pos.x + o.x, pos.z + o.z, sea)) {
				return false;
			}
		}
		return true;
	}

	// ------------------------------------------------------------------ weapons and functions

	/** Called for a control packet of a passenger: left-click is the primary, {@code V} the secondary action of the seat. */
	public void control(ServerPlayer player, int action) {
		if (!(this.level() instanceof ServerLevel level)) {
			return;
		}
		int seat = seatOf(player);
		if (seat < 0) {
			return;
		}
		Type type = type();
		if (action == ACTION_SEAT) {
			switchStation(player);
			return;
		}
		if (action == ACTION_AA_MODE) {
			this.entityData.set(DATA_AA_MODE, (aaMode() + 1) % 4);
			player.sendOverlayMessage(Component.translatable("message.militarymod.ship_aa_mode",
				Component.translatable("message.militarymod.sam_mode." + aaMode())).withStyle(aaMode() == SamSiteBlockEntity.MODE_OFF ? ChatFormatting.GOLD : ChatFormatting.GREEN));
			this.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.8F, 1.2F);
			return;
		}
		if (action == ACTION_SECONDARY) {
			switch (type) {
				case DESTROYER -> {
					// the destroyer has nothing to select: its guns are on their own stations
				}
				case CRUISER -> {
					this.entityData.set(DATA_SELECTED, 1 - this.entityData.get(DATA_SELECTED));
					player.sendOverlayMessage(Component.translatable("message.militarymod.ship_missile_selected",
						Component.translatable("hud.militarymod.slot." + selectedMissile().getSerializedName())).withStyle(ChatFormatting.GOLD));
				}
				case CARRIER -> {
					this.entityData.set(DATA_SELECTED, (selectedAircraft() + 1) % AIRCRAFT_KINDS);
					player.sendOverlayMessage(Component.translatable("message.militarymod.ship_aircraft_selected",
						Component.translatable("hud.militarymod.ship.aircraft." + selectedAircraft()), hangar(selectedAircraft())).withStyle(ChatFormatting.GOLD));
				}
			}
			return;
		}
		switch (type) {
			case DESTROYER -> {
				if (seat == STATION_GUN) {
					fireGun(level, player);
				} else if (seat == STATION_FLAK) {
					fireAaGun(level, player);
				}
			}
			case CRUISER -> {
				if (seat <= 1) {
					fireMissile(level, player);
				}
			}
			case CARRIER -> {
				if (seat <= 1) {
					launchAircraft(level, player);
				}
			}
		}
	}

	/** Server: move a crew member of the destroyer to the next free station. */
	private void switchStation(ServerPlayer player) {
		if (type() != Type.DESTROYER) {
			return;
		}
		int current = seatOf(player);
		if (current < 0) {
			return;
		}
		for (int k = 1; k < DATA_STATION.length; k++) {
			int next = (current + k) % DATA_STATION.length;
			if (occupant(next) == null) {
				this.entityData.set(DATA_STATION[current], -1);
				this.entityData.set(DATA_STATION[next], player.getId());
				player.sendOverlayMessage(Component.translatable("message.militarymod.ship_station",
					Component.translatable("message.militarymod.ship_seat.destroyer." + next)).withStyle(ChatFormatting.YELLOW));
				this.playSound(SoundEvents.ARMOR_EQUIP_IRON.value(), 0.6F, 1.0F);
				return;
			}
		}
		player.sendOverlayMessage(Component.translatable("message.militarymod.ship_no_station").withStyle(ChatFormatting.RED));
	}

	// ------------------------------------------------------------------ soldiers as crew

	@Override
	public int crewSeats() {
		return type().seatCount();
	}

	@Override
	public @Nullable Entity helmsman() {
		return type() == Type.DESTROYER ? occupant(STATION_BRIDGE) : this.getFirstPassenger();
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
		return type().length / 2.0;
	}

	@Override
	public double standoff() {
		return 70.0;
	}

	/** The levers of a soldier at the helm. */
	private final SeaHelm npcHelm = new SeaHelm();
	/** What the soldier at the bow gun of the destroyer is aiming at (entity id, -1 none). */
	private int npcGunTarget = -1;

	private static final double NPC_GUN_RANGE = 96.0;
	private static final double NPC_GUN_MIN_RANGE = 14.0;

	/** A soldier at the bow gun picks a foe of another team on the surface or the shore and shells it. */
	private void soldierGunnery(ServerLevel level, SoldierEntity gunner) {
		Team team = gunner.team();
		Vec3 pivot = toWorld(GUN_PIVOT.x, GUN_PIVOT.y, GUN_PIVOT.z);
		if (this.tickCount % 10 == 0) {
			AABB box = this.getBoundingBox().inflate(NPC_GUN_RANGE, 24.0, NPC_GUN_RANGE);
			LivingEntity found = level.getEntitiesOfClass(LivingEntity.class, box, e -> gunTargetAt(level, team, gunner, pivot, e)).stream()
				.min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
			npcGunTarget = found == null ? -1 : found.getId();
		}
		if (!(npcGunTarget >= 0 && level.getEntity(npcGunTarget) instanceof LivingEntity target && target.isAlive())) {
			setIfChanged(DATA_TURRET_YAW, 0.0F);
			setIfChanged(DATA_TURRET_PITCH, 0.0F);
			return;
		}
		Vec3 line = target.getBoundingBox().getCenter().subtract(pivot);
		double flight = line.length() / 3.6;
		float yaw = (float) (Mth.atan2(-line.x, line.z) * Mth.RAD_TO_DEG);
		float pitch = (float) (-Mth.atan2(line.y + 0.5 * 0.012 * flight * flight, line.horizontalDistance()) * Mth.RAD_TO_DEG);
		setIfChanged(DATA_TURRET_YAW, Mth.wrapDegrees(yaw - this.getYRot()));
		setIfChanged(DATA_TURRET_PITCH, Mth.clamp(pitch, -45.0F, 8.0F));
		if (gunCooldown <= 0 && pitch >= -45.0F && pitch <= 8.0F) {
			gunCooldown = GUN_RELOAD * 2;
			shootGun(level, gunner, yaw, pitch);
		}
	}

	private boolean gunTargetAt(ServerLevel level, @Nullable Team team, SoldierEntity gunner, Vec3 pivot, LivingEntity e) {
		if (e == this || !e.isAlive() || e.isSpectator() || e.isInvisible() || e.getRootVehicle() == this || e.isUnderWater()) {
			return false;
		}
		if (e instanceof Player p && p.isCreative()) {
			return false;
		}
		Team theirs = Teams.of(e);
		if (theirs == null || theirs == team) {
			return false;
		}
		Vec3 aim = e.getBoundingBox().getCenter();
		double d = aim.distanceTo(pivot);
		if (d < NPC_GUN_MIN_RANGE || d > NPC_GUN_RANGE) {
			return false;
		}
		// never shell next to our own people
		boolean friendsNear = !level.getEntitiesOfClass(LivingEntity.class, e.getBoundingBox().inflate(7.0),
			f -> f != e && f.getRootVehicle() != this && (Teams.isFriend(team, f) || f instanceof Player p && p.getUUID().equals(gunner.owner()))).isEmpty();
		return !friendsNear && level.clip(new ClipContext(pivot, aim, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS
			&& !SmokeScreens.obscures(level, pivot, aim);
	}

	/** Where the bow turret of the destroyer sits, in the ship's frame. */
	private static final Vec3 GUN_PIVOT = new Vec3(0.0, 2.7, 8.5);
	private static final Vec3 AA_PIVOT = new Vec3(0.0, 3.4, -11.0);

	private void fireGun(ServerLevel level, ServerPlayer player) {
		if (gunCooldown > 0) {
			return;
		}
		if (!player.getAbilities().instabuild && AmmoHelper.take(player, ModItems.HOWITZER_SHELL, 1) < 1) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.no_ammo", ModItems.HOWITZER_SHELL.getDefaultInstance().getHoverName()).withStyle(ChatFormatting.RED));
			gunCooldown = 10;
			return;
		}
		gunCooldown = GUN_RELOAD;
		shootGun(level, player, player.getYRot(), player.getXRot());
	}

	private void shootGun(ServerLevel level, LivingEntity shooter, float yaw, float pitch) {
		Vec3 dir = Vec3.directionFromRotation(Mth.clamp(pitch, -45.0F, 8.0F), yaw);
		Vec3 muzzle = toWorld(GUN_PIVOT.x, GUN_PIVOT.y, GUN_PIVOT.z).add(dir.scale(5.2));
		ExplosiveProjectile shell = ExplosiveProjectile.create(ModEntities.HOWITZER_SHELL, level, ExplosiveProjectile.Kind.HOWITZER, shooter, muzzle);
		shell.setDeltaMovement(dir.scale(3.6));
		level.addFreshEntity(shell);
		level.playSound(null, muzzle.x, muzzle.y, muzzle.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 5.0F, 0.6F);
		level.playSound(null, muzzle.x, muzzle.y, muzzle.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.NEUTRAL, 4.0F, 0.5F);
		level.sendParticles(ParticleTypes.EXPLOSION, muzzle.x, muzzle.y, muzzle.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, muzzle.x, muzzle.y, muzzle.z, 20, 0.4, 0.4, 0.4, 0.05);
	}

	private void fireAaGun(ServerLevel level, ServerPlayer player) {
		if (aaCooldown > 0) {
			return;
		}
		if (!player.getAbilities().instabuild && AmmoHelper.take(player, ModItems.BOFORS_SHELL, 1) < 1) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.no_ammo", ModItems.BOFORS_SHELL.getDefaultInstance().getHoverName()).withStyle(ChatFormatting.RED));
			aaCooldown = 10;
			return;
		}
		aaCooldown = AA_RELOAD;
		Vec3 dir = Vec3.directionFromRotation(Mth.clamp(player.getXRot(), -85.0F, 20.0F), player.getYRot());
		Vec3 muzzle = toWorld(AA_PIVOT.x, AA_PIVOT.y, AA_PIVOT.z).add(dir.scale(1.8));
		ExplosiveProjectile shell = ExplosiveProjectile.create(ModEntities.BOFORS_SHELL, level, ExplosiveProjectile.Kind.BOFORS, player, muzzle);
		shell.setDeltaMovement(dir.scale(4.2));
		level.addFreshEntity(shell);
		level.playSound(null, muzzle.x, muzzle.y, muzzle.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.NEUTRAL, 3.0F, 1.2F);
		level.sendParticles(ParticleTypes.SMOKE, muzzle.x, muzzle.y, muzzle.z, 4, 0.1, 0.1, 0.1, 0.02);
	}

	private void fireMissile(ServerLevel level, ServerPlayer player) {
		if (vlsTimer > 0) {
			return;
		}
		takeTargetFromMemory(player, true);
		BlockPos target = target();
		if (target == null) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.ship_no_target").withStyle(ChatFormatting.RED));
			vlsTimer = 20;
			return;
		}
		MissileType type = selectedMissile();
		int stock = type == MissileType.CRUISE ? cruise() : ballistic();
		if (stock <= 0) {
			MissileType other = type == MissileType.CRUISE ? MissileType.BALLISTIC : MissileType.CRUISE;
			if ((other == MissileType.CRUISE ? cruise() : ballistic()) <= 0) {
				player.sendOverlayMessage(Component.translatable("message.militarymod.ship_no_missiles").withStyle(ChatFormatting.RED));
				vlsTimer = 20;
				return;
			}
			type = other;
		}
		Vec3 aim = new Vec3(target.getX() + 0.5, level.getMinY(), target.getZ() + 0.5);
		double dist = Math.sqrt(Mth.square(aim.x - this.getX()) + Mth.square(aim.z - this.getZ()));
		if (dist < type.minRange || dist > type.maxRange) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.ship_out_of_range", (int) dist).withStyle(ChatFormatting.RED));
			vlsTimer = 20;
			return;
		}
		int fired = VLS_CELLS - cruise() - ballistic();
		if (type == MissileType.CRUISE) {
			this.entityData.set(DATA_CRUISE, cruise() - 1);
		} else {
			this.entityData.set(DATA_BALLISTIC, ballistic() - 1);
		}
		vlsTimer = VLS_INTERVAL;
		Vec3 cell = toWorld(((fired % 2) == 0 ? 0.85 : -0.75), type().deck + 0.4, 3.15 + (fired / 2 % 4) * 1.5);
		Vec3 start = cell.add(0, 1.0, 0);
		Vec3 spread = aim.add((this.random.nextDouble() - 0.5) * 8.0, 0.0, (this.random.nextDouble() - 0.5) * 8.0);
		level.addFreshEntity(LongRangeMissile.ascent(level, type, start, spread));
		level.playSound(null, cell.x, cell.y, cell.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 3.0F, 0.6F);
		level.playSound(null, cell.x, cell.y, cell.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.NEUTRAL, 6.0F, 0.5F);
		level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, cell.x, cell.y, cell.z, 24, 1.0, 0.2, 1.0, 0.05);
		level.sendParticles(ParticleTypes.FLAME, cell.x, cell.y + 0.3, cell.z, 16, 0.3, 0.1, 0.3, 0.1);
		player.sendOverlayMessage(Component.translatable("message.militarymod.ship_missile_away", Component.translatable("hud.militarymod.slot." + type.getSerializedName()),
			cruise() + ballistic()).withStyle(ChatFormatting.GOLD));
	}

	private void launchAircraft(ServerLevel level, ServerPlayer player) {
		if (hangarTotal() <= 0) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.ship_hangar_empty").withStyle(ChatFormatting.RED));
			return;
		}
		if (this.getDeltaMovement().horizontalDistanceSqr() > 0.2 * 0.2 && false) {
			return;
		}
		int kind = selectedAircraft();
		if (kind == KIND_HELICOPTER) {
			launchHelicopter(level, player);
			return;
		}
		FighterJetEntity jet = aircraftType(kind).create(level, EntitySpawnReason.SPAWN_ITEM_USE);
		if (jet == null) {
			return;
		}
		Vec3 at = toWorld(0.0, type().deck + 1.6, 24.0);
		jet.snapTo(at.x, at.y, at.z, this.getYRot(), 0.0F);
		jet.setYBodyRot(this.getYRot());
		jet.setYHeadRot(this.getYRot());
		// a catapult shot: the jet leaves the deck at flying speed
		jet.setLaunchSpeed((float) (jet.launchSpeed() + speed()));
		// whatever it carried when it came in goes back out with it
		jet.setLoadout(takeOut(kind));
		level.addFreshEntity(jet);
		launched.put(jet.getUUID(), level.getGameTime());
		player.startRiding(jet, true, false);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.PISTON_EXTEND, SoundSource.NEUTRAL, 3.0F, 0.5F);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.NEUTRAL, 4.0F, 0.6F);
		level.sendParticles(ParticleTypes.CLOUD, at.x, at.y - 1.0, at.z, 30, 1.5, 0.2, 1.5, 0.1);
		player.sendOverlayMessage(Component.translatable("message.militarymod.ship_launched", Component.translatable("hud.militarymod.ship.aircraft." + kind),
			hangarTotal()).withStyle(ChatFormatting.GOLD));
	}

	/** The helicopter lifts off the deck aft of the catapults with its engine running and takes its loadout along. */
	private void launchHelicopter(ServerLevel level, ServerPlayer player) {
		AttackHelicopterEntity heli = ModEntities.ATTACK_HELICOPTER.create(level, EntitySpawnReason.SPAWN_ITEM_USE);
		if (heli == null) {
			return;
		}
		Vec3 at = toWorld(0.0, type().deck + 0.4, -20.0);
		heli.snapTo(at.x, at.y, at.z, this.getYRot(), 0.0F);
		heli.setYBodyRot(this.getYRot());
		heli.setYHeadRot(this.getYRot());
		heli.startEngine();
		heli.setDeltaMovement(this.getX() - this.xo, 0.0, this.getZ() - this.zo);
		heli.setLoadout(takeOut(KIND_HELICOPTER));
		level.addFreshEntity(heli);
		launched.put(heli.getUUID(), level.getGameTime());
		player.startRiding(heli, true, false);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.NEUTRAL, 3.0F, 0.7F);
		level.sendParticles(ParticleTypes.CLOUD, at.x, at.y - 0.5, at.z, 30, 3.0, 0.2, 3.0, 0.1);
		player.sendOverlayMessage(Component.translatable("message.militarymod.ship_launched", Component.translatable("hud.militarymod.ship.aircraft." + KIND_HELICOPTER),
			hangarTotal()).withStyle(ChatFormatting.GOLD));
	}

	/**
	 * Landing guidance for pilots who approach, and the arresting gear: a jet that comes in low and slow over the deck is
	 * caught and lowered into the hangar. Speed is measured relative to the moving ship.
	 */
	private void recoverAircraft(ServerLevel level) {
		Type type = type();
		for (ServerPlayer pilot : level.players()) {
			if (!(pilot.getVehicle() instanceof FighterJetEntity jet) || jet instanceof HeavyBomberEntity || jet.getControllingPassenger() != pilot) {
				continue;
			}
			int kind = jet.getType() == ModEntities.FIGHTER_JET ? 0 : jet.getType() == ModEntities.STRIKE_JET ? 1 : jet.getType() == ModEntities.SPY_PLANE ? 2
				: jet.getType() == ModEntities.WARTHOG ? KIND_WARTHOG : jet.getType() == ModEntities.RAPTOR ? KIND_RAPTOR : -1;
			Long since = launched.get(jet.getUUID());
			if (kind < 0 || since != null && level.getGameTime() - since < RECOVERY_GRACE) {
				continue;
			}
			double dx = jet.getX() - this.getX();
			double dz = jet.getZ() - this.getZ();
			if (dx * dx + dz * dz > GUIDE_RANGE * GUIDE_RANGE) {
				continue;
			}
			// position of the jet in the ship's frame
			Vec3 rel = jet.position().subtract(this.position()).yRot(this.getYRot() * Mth.DEG_TO_RAD);
			double above = rel.y - DRAFT - type.deck;
			Vec3 shipVelocity = new Vec3(this.getX() - this.xo, 0.0, this.getZ() - this.zo);
			double relSpeed = jet.serverVelocity().subtract(shipVelocity).length();
			boolean overDeck = Math.abs(rel.z) < type.length / 2.0 + 6.0 && Math.abs(rel.x) < type.beam / 2.0 + 3.0;
			int state;
			if (!overDeck) {
				state = LAND_APPROACH;
			} else if (!canUse(pilot)) {
				state = LAND_FOREIGN;
			} else if (hangarTotal() >= HANGAR) {
				state = LAND_FULL;
			} else if (relSpeed > RECOVERY_SPEED) {
				state = LAND_FAST;
			} else if (above > RECOVERY_HIGH) {
				state = LAND_HIGH;
			} else if (above < RECOVERY_LOW) {
				state = LAND_LOW;
			} else {
				state = LAND_CLEAR;
			}
			ServerPlayNetworking.send(pilot, new ModNetworking.CarrierApproachPayload(this.getId(), toWorld(0.0, type.deck, 0.0), state, (float) relSpeed, (float) above));
			if (state != LAND_CLEAR) {
				continue;
			}
			stow(kind, jet.loadout());
			pilot.stopRiding();
			jet.discard();
			launched.remove(jet.getUUID());
			Vec3 seat = toWorld(type.seats[1].x, type.seats[1].y, type.seats[1].z);
			pilot.teleportTo(seat.x, seat.y, seat.z);
			if (this.getPassengers().size() < type.seatCount()) {
				pilot.startRiding(this);
			}
			level.playSound(null, seat.x, seat.y, seat.z, SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, 2.0F, 0.6F);
			pilot.sendOverlayMessage(Component.translatable("message.militarymod.ship_recovered", hangarTotal(), HANGAR).withStyle(ChatFormatting.GREEN));
		}
		recoverHelicopters(level);
		launched.values().removeIf(t -> level.getGameTime() - t > 600);
	}

	/**
	 * A helicopter that hovers low over the deck, hardly faster than the ship, is set down and lowered into the hangar.
	 * Its crew goes with it: both come aboard as passengers of the carrier where there are seats left.
	 */
	private void recoverHelicopters(ServerLevel level) {
		Type type = type();
		for (ServerPlayer pilot : level.players()) {
			if (!(pilot.getVehicle() instanceof AttackHelicopterEntity heli) || heli.pilot() != pilot) {
				continue;
			}
			Long since = launched.get(heli.getUUID());
			if (since != null && level.getGameTime() - since < RECOVERY_GRACE) {
				continue;
			}
			double dx = heli.getX() - this.getX();
			double dz = heli.getZ() - this.getZ();
			if (dx * dx + dz * dz > GUIDE_RANGE * GUIDE_RANGE) {
				continue;
			}
			Vec3 rel = heli.position().subtract(this.position()).yRot(this.getYRot() * Mth.DEG_TO_RAD);
			double above = rel.y - DRAFT - type.deck;
			Vec3 shipVelocity = new Vec3(this.getX() - this.xo, 0.0, this.getZ() - this.zo);
			double relSpeed = heli.velocity().subtract(shipVelocity).length();
			boolean overDeck = Math.abs(rel.z) < type.length / 2.0 + 6.0 && Math.abs(rel.x) < type.beam / 2.0 + 3.0;
			int state;
			if (!overDeck) {
				state = LAND_APPROACH;
			} else if (!canUse(pilot)) {
				state = LAND_FOREIGN;
			} else if (hangarTotal() >= HANGAR) {
				state = LAND_FULL;
			} else if (relSpeed > RECOVERY_SPEED_HELI) {
				state = LAND_FAST;
			} else if (above > RECOVERY_HIGH_HELI) {
				state = LAND_HIGH;
			} else if (above < RECOVERY_LOW) {
				state = LAND_LOW;
			} else {
				state = LAND_CLEAR;
			}
			ServerPlayNetworking.send(pilot, new ModNetworking.CarrierApproachPayload(this.getId(), toWorld(0.0, type.deck, 0.0), state, (float) relSpeed, (float) above));
			if (state != LAND_CLEAR) {
				continue;
			}
			stow(KIND_HELICOPTER, heli.loadout());
			List<Entity> crew = new ArrayList<>(heli.getPassengers());
			Vec3 seat = toWorld(type.seats[1].x, type.seats[1].y, type.seats[1].z);
			for (Entity member : crew) {
				member.stopRiding();
				member.teleportTo(seat.x, seat.y, seat.z);
				if (this.getPassengers().size() < type.seatCount()) {
					member.startRiding(this);
				}
			}
			heli.discard();
			launched.remove(heli.getUUID());
			level.playSound(null, seat.x, seat.y, seat.z, SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, 2.0F, 0.8F);
			pilot.sendOverlayMessage(Component.translatable("message.militarymod.ship_recovered", hangarTotal(), HANGAR).withStyle(ChatFormatting.GREEN));
		}
	}

	// ------------------------------------------------------------------ air defence

	private void tickAirDefense(ServerLevel level) {
		if (samCooldown > 0) {
			samCooldown--;
		}
		if (sam() <= 0 || !airDefenseAuto() || samCooldown > 0 || this.tickCount % 5 != 0) {
			return;
		}
		Vec3 site = toWorld(type().samLauncher.x, type().samLauncher.y, type().samLauncher.z);
		Entity current = samTarget >= 0 ? level.getEntity(samTarget) : null;
		if (current != null && !validAirTarget(level, site, current)) {
			current = null;
		}
		if (current == null) {
			AABB box = new AABB(site.x - SAM_RANGE, site.y, site.z - SAM_RANGE, site.x + SAM_RANGE, site.y + 400.0, site.z + SAM_RANGE);
			// aircraft and flying players first, then monsters; nearest first
			current = level.getEntities((Entity) null, box, e -> validAirTarget(level, site, e)).stream()
				.min(Comparator.<Entity>comparingInt(e -> SamSiteBlockEntity.isFlyingMonster(e) ? 1 : 0).thenComparingDouble(e -> e.distanceToSqr(site))).orElse(null);
		}
		samTarget = current == null ? -1 : current.getId();
		if (current == null) {
			return;
		}
		// one missile at a time per target
		for (SamMissile m : level.getEntitiesOfClass(SamMissile.class, current.getBoundingBox().inflate(SAM_RANGE))) {
			if (m.isAlive() && m.trackedTarget() == current.getId()) {
				return;
			}
		}
		Vec3 to = Guidance.center(current).subtract(site);
		double h = Math.max(1.0E-3, to.horizontalDistance());
		double elevation = Math.max(Math.toRadians(35.0), Math.atan2(to.y, h));
		Vec3 flat = new Vec3(to.x / h, 0, to.z / h);
		Vec3 dir = flat.scale(Math.cos(elevation)).add(0, Math.sin(elevation), 0);
		Vec3 start = site.add(dir.scale(0.8));
		level.addFreshEntity(SamMissile.launch(level, start, dir, current, owner != null ? owner : firstCrew()));
		this.entityData.set(DATA_SAM, sam() - 1);
		samCooldown = SAM_RELOAD;
		level.playSound(null, site.x, site.y, site.z, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.NEUTRAL, 4.0F, 0.6F);
		level.sendParticles(ParticleTypes.CLOUD, site.x, site.y, site.z, 20, 0.6, 0.3, 0.6, 0.08);
		if (current.getFirstPassenger() instanceof ServerPlayer pilot) {
			ServerPlayNetworking.send(pilot, new ModNetworking.SamLockPayload(this.blockPosition()));
		}
	}

	/** Weapon entities that can be shot down: cruise and ballistic missiles, rockets and the high-arcing artillery shells. */
	private static final List<EntityType<ExplosiveProjectile>> SHOOT_DOWN = List.of(ModEntities.ROCKET, ModEntities.GUIDED_MISSILE,
		ModEntities.ARTILLERY_ROCKET, ModEntities.HOWITZER_SHELL, ModEntities.MORTAR_SHELL);

	/**
	 * Anti-missile defence: interceptors are fired at hostile missiles, rockets and shells that would come down on the
	 * hull, whatever the air-defence mode is.
	 */
	private void tickMissileDefense(ServerLevel level) {
		if (interceptCooldown > 0) {
			interceptCooldown--;
			return;
		}
		if (interceptors() <= 0 || this.tickCount % 2 != 0) {
			return;
		}
		engaged.keySet().removeIf(id -> {
			Entity e = level.getEntity(id);
			return e == null || !e.isAlive();
		});
		Vec3 center = this.position();
		double radius = type().length / 2.0 + 14.0;
		Entity threat = null;
		double soonest = Double.MAX_VALUE;
		List<? extends LongRangeMissile> missiles = level.getEntities(ModEntities.LONG_RANGE_MISSILE, m -> engaged.getOrDefault(m.getId(), 0) < m.missileType().interceptorsPerThreat()
			&& (m.phase() == LongRangeMissile.DESCENT || m.phase() == LongRangeMissile.DIRECT && m.tickCount > 10)
			&& horizontalDistance(m.position(), center) < INTERCEPT_RANGE && horizontalDistance(m.target(), center) < radius);
		for (LongRangeMissile m : missiles) {
			double ticks = m.phase() == LongRangeMissile.DIRECT ? horizontalDistance(m.position(), m.target()) / LongRangeMissile.DIRECT_SPEED : (m.getY() - m.target().y) / 3.0;
			if (ticks < soonest) {
				soonest = ticks;
				threat = m;
			}
		}
		for (EntityType<ExplosiveProjectile> shellType : SHOOT_DOWN) {
			for (ExplosiveProjectile p : level.getEntities(shellType, p -> engaged.getOrDefault(p.getId(), 0) < 1 && !friendlyShot(p))) {
				double ticks = ticksToHull(p, center, radius);
				if (ticks >= 0 && ticks < soonest) {
					soonest = ticks;
					threat = p;
				}
			}
		}
		if (threat == null) {
			// nothing is coming down: an armed drone that is flown at the ship
			threat = MissileDefenses.pickDrone(level, center, engaged, d -> AirTargeting.friendlyDrone(level, owner, team(), this.getPassengers(), d));
		}
		if (threat == null) {
			return;
		}
		Vec3 site = toWorld(type().samLauncher.x, type().samLauncher.y + 1.0, type().samLauncher.z);
		level.addFreshEntity(InterceptorMissile.launch(level, site, threat));
		this.entityData.set(DATA_INTERCEPT, interceptors() - 1);
		interceptCooldown = INTERCEPT_RELOAD;
		if (engaged.merge(threat.getId(), 1, Integer::sum) == 1) {
			for (Entity crew : this.getPassengers()) {
				if (crew instanceof ServerPlayer player) {
					player.sendOverlayMessage(Component.translatable("message.militarymod.ship_intercept", interceptors(), type().interceptorCapacity()).withStyle(ChatFormatting.RED));
				}
			}
		}
		level.playSound(null, site.x, site.y, site.z, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.NEUTRAL, 4.0F, 1.2F);
		level.sendParticles(ParticleTypes.CLOUD, site.x, site.y, site.z, 10, 0.3, 0.1, 0.3, 0.05);
		level.sendParticles(ParticleTypes.FLAME, site.x, site.y, site.z, 6, 0.1, 0.1, 0.1, 0.05);
	}

	/** Ticks until the shell would be over the hull and low enough to hit it, or -1 when it passes by. */
	private double ticksToHull(ExplosiveProjectile p, Vec3 center, double radius) {
		if (horizontalDistance(p.position(), center) > INTERCEPT_RANGE) {
			return -1.0;
		}
		Vec3 pos = p.position();
		Vec3 v = p.getDeltaMovement();
		if (v.lengthSqr() < 0.04) {
			return -1.0;
		}
		double gravity = p.kind().gravity;
		for (int t = 1; t <= INTERCEPT_LOOKAHEAD; t++) {
			pos = pos.add(v);
			v = new Vec3(v.x * ExplosiveProjectile.SHELL_DRAG, v.y * ExplosiveProjectile.SHELL_DRAG - gravity, v.z * ExplosiveProjectile.SHELL_DRAG);
			if (pos.y < center.y + 25.0 && pos.y > center.y - 6.0 && horizontalDistance(pos, center) < radius) {
				return t;
			}
			if (pos.y < center.y - 6.0 && v.y < 0.0) {
				return -1.0;
			}
		}
		return -1.0;
	}

	/** Fired by the crew, the owner or their team. */
	private boolean friendlyShot(ExplosiveProjectile p) {
		return p.getOwner() instanceof Player shooter
			&& (shooter.getUUID().equals(owner) || this.getPassengers().contains(shooter) || Teams.isFriend(team(), shooter));
	}

	private static double horizontalDistance(Vec3 a, Vec3 b) {
		double dx = a.x - b.x;
		double dz = a.z - b.z;
		return Math.sqrt(dx * dx + dz * dz);
	}

	private @Nullable UUID firstCrew() {
		return this.getFirstPassenger() != null ? this.getFirstPassenger().getUUID() : null;
	}

	/** The same rules as the SAM site: aircraft, flying players and flying monsters, depending on the mode. */
	private boolean validAirTarget(ServerLevel level, Vec3 site, Entity e) {
		int mode = aaMode();
		if (mode == SamSiteBlockEntity.MODE_OFF || !e.isAlive() || e.isRemoved() || Stealth.invisible(e)) {
			return false;
		}
		Vec3 c = Guidance.center(e);
		double dx = c.x - site.x;
		double dz = c.z - site.z;
		double range = Stealth.detectionRange(e, SAM_RANGE);
		if (dx * dx + dz * dz > range * range || c.y < site.y + (e instanceof DroneEntity ? 2.0 : 4.0)) {
			return false;
		}
		double height = e.getY() - level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(e.getX()), Mth.floor(e.getZ()));
		if (e instanceof DroneEntity drone) {
			// drones are small: engaged lower than aircraft, and spared when the crew, the owner or their team flies them
			if (height < 2.0 || mode == SamSiteBlockEntity.MODE_MONSTERS
				|| mode == SamSiteBlockEntity.MODE_FOREIGN && AirTargeting.friendlyDrone(level, owner, team(), this.getPassengers(), drone)) {
				return false;
			}
		} else if (SamSiteBlockEntity.isAircraft(e)) {
			// only flown aircraft that are really in the air
			if (!(e.getFirstPassenger() instanceof Player) || height < 3.0 || mode == SamSiteBlockEntity.MODE_MONSTERS
				|| mode == SamSiteBlockEntity.MODE_FOREIGN && friendly(level, e)) {
				return false;
			}
		} else if (e instanceof Player p) {
			if (mode == SamSiteBlockEntity.MODE_MONSTERS || !p.isFallFlying() || p.isCreative() || p.isSpectator() || p.getVehicle() != null
				|| mode == SamSiteBlockEntity.MODE_FOREIGN && friendly(level, p)) {
				return false;
			}
		} else if (!SamSiteBlockEntity.isFlyingMonster(e) || height < 4.0) {
			return false;
		}
		return level.clip(new ClipContext(site, c, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()))
			.getType() == HitResult.Type.MISS;
	}

	/** The crew or the owner (or their team) is flying it, or is it. */
	private boolean friendly(ServerLevel level, Entity aircraft) {
		Team mine = team();
		List<Entity> people = new java.util.ArrayList<>();
		people.add(aircraft);
		aircraft.getIndirectPassengers().forEach(people::add);
		for (Entity p : people) {
			if (p instanceof Player player && (player.getUUID().equals(owner) || this.getPassengers().contains(player) || Teams.isFriend(mine, player))) {
				return true;
			}
			if (p instanceof SoldierEntity soldier && (owner != null && owner.equals(soldier.owner()) || Teams.isFriend(mine, soldier))) {
				return true;
			}
		}
		return false;
	}

	// ------------------------------------------------------------------ tick

	@Override
	public void tick() {
		super.tick();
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

	// ------------------------------------------------------------------ hull boxes

	@Override
	public Piece[] hullPieces() {
		return type().pieces();
	}

	@Override
	public double hullDatum() {
		return DRAFT;
	}

	/** Client: a box of the hull found its ship. */
	@Override
	public void registerPart(int index, ShipPart part) {
		if (index >= 0 && index < parts.length) {
			parts[index] = part;
		}
	}

	/** The boxes follow the ship, on the server and on the client, right after the ship has moved. */
	private void placeParts() {
		for (ShipPart part : parts) {
			if (part != null && !part.isRemoved()) {
				part.place();
			}
		}
	}

	/** Creates the boxes that are missing (first tick, or a box that was lost with an unloaded chunk). */
	private void ensureParts(ServerLevel level) {
		Piece[] pieces = type().pieces();
		for (int i = 0; i < parts.length; i++) {
			if (parts[i] != null && !parts[i].isRemoved()) {
				continue;
			}
			parts[i] = null;
			Vec3 at = toWorld(pieces[i].x(), 0.0, pieces[i].z());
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
		if (!packing && interiorId > 0 && (reason == Entity.RemovalReason.KILLED || reason == Entity.RemovalReason.DISCARDED)) {
			de.militarymod.ship.ShipInterior.shipLost(this);
		}
		for (int i = 0; i < parts.length; i++) {
			if (parts[i] != null) {
				parts[i].discard();
				parts[i] = null;
			}
		}
		super.remove(reason);
	}

	/** A crewed ship pings every two seconds; the nearest foreign submarine, mines and torpedoes go to the crew's HUD. */
	private void tickSonar(ServerLevel level) {
		if (this.tickCount % Sonar.PING_INTERVAL != 11) {
			return;
		}
		if (this.getPassengers().isEmpty()) {
			if (this.entityData.get(DATA_SONAR_DIST) != -1) {
				this.entityData.set(DATA_SONAR_DIST, -1);
			}
			if (this.entityData.get(DATA_SONAR_FLAGS) != 0) {
				this.entityData.set(DATA_SONAR_FLAGS, 0);
			}
			sonarContact = null;
			return;
		}
		List<Sonar.Contact> contacts = Sonar.ping(level, this.position(), sonarRange(), owner, team(), this);
		Sonar.Contact nearest = Sonar.nearestSubmarine(contacts);
		Sonar.Contact shown = Sonar.shown(contacts);
		int distance = shown == null ? -1 : (int) shown.distance();
		if (this.entityData.get(DATA_SONAR_DIST) != distance) {
			this.entityData.set(DATA_SONAR_DIST, distance);
		}
		if (shown != null) {
			this.entityData.set(DATA_SONAR_YAW, shown.bearing());
		}
		if (nearest != null) {
			this.playSound(SoundEvents.NOTE_BLOCK_BIT.value(), 0.5F, 1.0F + (float) Math.max(0.0, 1.0 - nearest.distance() / sonarRange()));
			if (sonarContact == null || !sonarContact.equals(nearest.entity().getUUID())) {
				sonarContact = nearest.entity().getUUID();
				Sonar.warn(this, Sonar.contactMessage(nearest));
			}
		} else {
			sonarContact = null;
		}
		int flags = Sonar.flags(contacts, shown);
		int before = this.entityData.get(DATA_SONAR_FLAGS);
		if (before != flags) {
			this.entityData.set(DATA_SONAR_FLAGS, flags);
			if ((flags & (Sonar.FLAG_MINE | Sonar.FLAG_TORPEDO)) != 0 && (flags & (Sonar.FLAG_MINE | Sonar.FLAG_TORPEDO)) != (before & (Sonar.FLAG_MINE | Sonar.FLAG_TORPEDO))) {
				Sonar.warn(this, Sonar.flagMessage(flags));
			}
		}
	}

	private void serverTick(ServerLevel level) {
		if (interiorId > 0 && this.tickCount % 20 == 7) {
			var plots = de.militarymod.ship.ShipInteriors.get(level.getServer());
			var plot = plots.plot(interiorId);
			if (plot != null) {
				plots.track(plot, level.dimension(), this.position(), this.getYRot());
			}
		}
		tickSonar(level);
		if (gunCooldown > 0) {
			gunCooldown--;
		}
		if (aaCooldown > 0) {
			aaCooldown--;
		}
		if (vlsTimer > 0) {
			vlsTimer--;
		}
		int shown = type() == Type.DESTROYER ? gunCooldown : vlsTimer;
		if (this.entityData.get(DATA_RELOAD) != shown) {
			this.entityData.set(DATA_RELOAD, shown);
		}
		// the turrets follow the view of their gunner; the sensors sweep by themselves
		if (type() == Type.DESTROYER) {
			// each gun follows the view of whoever stands at it, and stays put when its station is empty
			Entity gunner = occupant(STATION_GUN);
			if (gunner instanceof SoldierEntity soldier) {
				soldierGunnery(level, soldier);
			} else if (gunner != null) {
				setIfChanged(DATA_TURRET_YAW, Mth.wrapDegrees(gunner.getYRot() - this.getYRot()));
				setIfChanged(DATA_TURRET_PITCH, Mth.clamp(gunner.getXRot(), -45.0F, 8.0F));
			}
			Entity flak = occupant(STATION_FLAK);
			if (flak != null) {
				setIfChanged(DATA_AA_YAW, Mth.wrapDegrees(flak.getYRot() - this.getYRot()));
				setIfChanged(DATA_AA_PITCH, Mth.clamp(flak.getXRot(), -85.0F, 20.0F));
			}
		} else {
			Entity captain = this.getPassengers().isEmpty() ? null : this.getPassengers().get(0);
			if (captain != null) {
				setIfChanged(DATA_TURRET_YAW, Mth.wrapDegrees(captain.getYRot() - this.getYRot()));
				setIfChanged(DATA_TURRET_PITCH, Mth.clamp(captain.getXRot(), -45.0F, 8.0F));
			}
			Entity gunner = this.getPassengers().size() > 1 ? this.getPassengers().get(1) : captain;
			if (gunner != null) {
				setIfChanged(DATA_AA_YAW, Mth.wrapDegrees(gunner.getYRot() - this.getYRot()));
				setIfChanged(DATA_AA_PITCH, Mth.clamp(gunner.getXRot(), -85.0F, 20.0F));
			}
		}
		tickAirDefense(level);
		tickMissileDefense(level);
		if (type() == Type.CARRIER && this.tickCount % 4 == 0) {
			recoverAircraft(level);
		}
		if (this.isVehicle() && ++engineSound >= 24) {
			engineSound = 0;
			SoundEvent sound = speed() > 0.05 ? SoundEvents.MINECART_RIDING : SoundEvents.BEACON_AMBIENT;
			this.playSound(sound, type() == Type.CARRIER ? 1.2F : 0.8F, 0.35F);
		}
	}

	private void setIfChanged(EntityDataAccessor<Float> accessor, float value) {
		if (Math.abs(this.entityData.get(accessor) - value) > 0.5F) {
			this.entityData.set(accessor, value);
		}
	}

	private void clientTick() {
		double moved = this.position().subtract(new Vec3(this.xo, this.yo, this.zo)).horizontalDistance();
		if (moved <= 0.03) {
			return;
		}
		// wake: a bow wave along both flanks and a foamy trail behind the stern, thicker the faster the ship goes
		Type type = type();
		double power = Mth.clamp(moved / (type.maxSpeed * 0.6), 0.2, 1.0);
		double sea = this.getY() + DRAFT + 0.05;
		for (int side = -1; side <= 1; side += 2) {
			for (double z = type.length * 0.42; z > type.length * 0.1; z -= type.length * 0.16) {
				Vec3 flank = this.toWorld(side * type.beam * 0.46, 0.0, z);
				if (this.random.nextDouble() < power) {
					this.level().addParticle(ParticleTypes.SPLASH, flank.x, sea, flank.z, side * 0.04, 0.2, 0.0);
					this.level().addParticle(ParticleTypes.CLOUD, flank.x, sea + 0.15, flank.z, side * 0.03, 0.02, 0.0);
				}
			}
		}
		for (int i = 0; i < 6; i++) {
			double along = -type.length * (0.46 + this.random.nextDouble() * 0.3);
			double across = (this.random.nextDouble() - 0.5) * type.beam * 0.8;
			Vec3 trail = this.toWorld(across, 0.0, along);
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
			damage *= 0.1F;
		}
		// an explosion reaches the ship through several boxes of its hull in the same moment: it hurts once, with its largest hit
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
			de.militarymod.ship.ShipInterior.shipLost(this);
			Type type = type();
			// the ammunition goes up one after the other
			for (int i = 0; i < 5; i++) {
				Vec3 at = toWorld((this.random.nextDouble() - 0.5) * type.beam * 0.6, type.deck + 0.5, (this.random.nextDouble() - 0.5) * type.length * 0.8);
				level.explode(this, at.x, at.y, at.z, 3.0F + (cruise() + ballistic() + sam() + interceptors()) * 0.15F, true, Level.ExplosionInteraction.NONE);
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

	/** The HUD shows the hull; the vanilla heart row for a 300 HP vehicle would cover the screen. */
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
		output.putInt("Sam", sam());
		output.putInt("Interceptors", interceptors());
		output.putInt("Cruise", cruise());
		output.putInt("Ballistic", ballistic());
		output.store("Hangar", Aircraft.CODEC.listOf(), List.copyOf(bay));
		output.putInt("AaMode", aaMode());
		if (interiorId > 0) {
			output.putInt("Interior", interiorId);
		}
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		owner = input.read("Owner", UUIDUtil.CODEC).orElse(null);
		interiorId = Math.max(0, input.getIntOr("Interior", 0));
		this.entityData.set(DATA_TARGET, input.read("Target", BlockPos.CODEC).map(java.util.Optional::of).orElse(java.util.Optional.empty()));
		this.entityData.set(DATA_SAM, Mth.clamp(input.getIntOr("Sam", 0), 0, type().samCapacity));
		this.entityData.set(DATA_INTERCEPT, Mth.clamp(input.getIntOr("Interceptors", 0), 0, type().interceptorCapacity()));
		this.entityData.set(DATA_CRUISE, Mth.clamp(input.getIntOr("Cruise", 0), 0, VLS_CELLS));
		this.entityData.set(DATA_BALLISTIC, Mth.clamp(input.getIntOr("Ballistic", 0), 0, VLS_CELLS - cruise()));
		bay.clear();
		var saved = input.read("Hangar", Aircraft.CODEC.listOf());
		if (saved.isPresent()) {
			for (Aircraft aircraft : saved.get()) {
				if (bay.size() < HANGAR) {
					bay.add(new Aircraft(Mth.clamp(aircraft.kind(), 0, AIRCRAFT_KINDS - 1), aircraft.loadout()));
				}
			}
		} else {
			// older saves only counted the aircraft, without a loadout
			int[] counts = {input.getIntOr("Fighters", 0), input.getIntOr("Strikers", 0), input.getIntOr("Spies", 0)};
			for (int kind = 0; kind < 3; kind++) {
				for (int i = 0; i < counts[kind] && bay.size() < HANGAR; i++) {
					bay.add(new Aircraft(kind, FighterJetEntity.Loadout.EMPTY));
				}
			}
		}
		syncHangar();
		// older saves only knew on / off
		int mode = input.getIntOr("AaMode", input.getBooleanOr("AaAuto", true) ? SamSiteBlockEntity.MODE_FOREIGN : SamSiteBlockEntity.MODE_OFF);
		this.entityData.set(DATA_AA_MODE, Mth.clamp(mode, 0, 3));
	}
}
