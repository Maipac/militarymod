package de.militarymod.entity;

import de.militarymod.item.ModItems;
import de.militarymod.network.ModNetworking;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Transport plane in the spirit of the C-130: big, slow and tough, with no guns. Its job is to bring people and cargo where
 * they are needed.
 *
 * <ul>
 *   <li>Seats: the pilot (seat 0), a co-pilot (seat 1) and twelve troop seats along the walls of the cargo bay. Players climb in
 *       with a right click; the soldiers who follow the first player on board climb in with them.</li>
 *   <li>Rear ramp: {@code V} opens and closes it. Nobody can leave the plane in the air while it is shut. With the ramp open the
 *       soldiers on board jump one after the other, a player jumps with Shift. Whoever leaves in the air opens a parachute
 *       (see {@link ParachuteEntity}).</li>
 *   <li>Cargo hold: Shift + right click on the plane with an item in the hand loads the stack (a vehicle, a gun, a box, ...).
 *       Right click in flight with the ramp open drops the next stack on a parachute; on landing the item is put down as if a
 *       player had used it there (so a jeep or a tank simply stands there), anything else is dropped as an item.</li>
 * </ul>
 *
 * <p>Local coordinates: x = left, y = up, z = forward, origin below the middle of the hull.
 */
public class TransportPlaneEntity extends FighterJetEntity {
	/** Seat 0 flies, seat 1 is the co-pilot, 2..13 are the troop seats. */
	public static final int SEATS = 14;
	public static final int SEAT_PILOT = 0;
	public static final int SEAT_COPILOT = 1;
	public static final int FIRST_TROOP_SEAT = 2;
	/** Stacks the cargo hold takes. */
	public static final int CARGO_SLOTS = 6;
	/** Where the pilot's eye sits (above the cockpit roof, like the other aircraft). */
	private static final Vec3 PILOT_EYE = new Vec3(0.0, 6.35, 9.4);
	/** Seats in the plane's own frame: the point the passenger's vehicle attachment (about 0.6 above the feet) is put at. */
	private static final Vec3[] SEAT = new Vec3[SEATS];
	/** The rear ramp's outer edge, where people jump and cargo leaves. */
	private static final Vec3 RAMP_EXIT = new Vec3(0.0, 1.4, -14.2);
	/** Ticks between two soldiers who jump. */
	private static final int JUMP_INTERVAL = 7;
	/** Soldiers only jump when the ground is at least this far below. */
	private static final int JUMP_HEIGHT = 12;
	/** Ticks the ramp takes to open or close (the model animates over the same time). */
	public static final int RAMP_TICKS = 20;
	private static final int DROP_INTERVAL = 16;
	/** Soldiers within this distance climb in with the first player. */
	private static final double SQUAD_RANGE = 18.0;

	static {
		SEAT[SEAT_PILOT] = PILOT_EYE;
		SEAT[SEAT_COPILOT] = new Vec3(-1.3, 6.35, 9.4);
		for (int i = 0; i < 6; i++) {
			double z = -9.3 + i * 1.55;
			SEAT[FIRST_TROOP_SEAT + 2 * i] = new Vec3(1.55, 2.3, z);
			SEAT[FIRST_TROOP_SEAT + 2 * i + 1] = new Vec3(-1.55, 2.3, z);
		}
	}

	private static final EntityDataAccessor<Boolean> DATA_RAMP = SynchedEntityData.defineId(TransportPlaneEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Integer> DATA_CARGO = SynchedEntityData.defineId(TransportPlaneEntity.class, EntityDataSerializers.INT);
	/** Which entity sits in which seat, as "id,id,..." (-1 for an empty seat): both sides need it to put the passengers in the right place. */
	private static final EntityDataAccessor<String> DATA_SEATS = SynchedEntityData.defineId(TransportPlaneEntity.class, EntityDataSerializers.STRING);

	// client visuals
	public float rampPos;
	public float rampPosO;

	// server state
	private final List<ItemStack> cargo = new ArrayList<>();
	private final int[] seats = emptySeats();
	private String seatsSeen = "";
	private int jumpTimer;
	private int dropCooldown;
	private int squadTimer = -1;
	/** The last tick somebody sat at the controls (a client re-adds the pilot within the same tick when another passenger comes or goes). */
	private int lastPilotTick = -100;
	private static final int PILOT_GRACE_TICKS = 3;
	private java.util.@Nullable UUID squadLeader;
	private boolean seatingPilot;
	private int denyTimer;

	public TransportPlaneEntity(EntityType<? extends TransportPlaneEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return FighterJetEntity.createAttributes()
			.add(Attributes.MAX_HEALTH, 180.0)
			.add(Attributes.ARMOR, 6.0)
			.add(Attributes.CAMERA_DISTANCE, 30.0);
	}

	private static int[] emptySeats() {
		int[] a = new int[SEATS];
		java.util.Arrays.fill(a, -1);
		return a;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_RAMP, false);
		builder.define(DATA_CARGO, 0);
		builder.define(DATA_SEATS, "");
	}

	// ------------------------------------------------------------------ flight characteristics

	@Override
	protected double maxSpeed() {
		return 1.05;
	}

	@Override
	protected double takeoffSpeed() {
		return 0.45;
	}

	@Override
	public double stallSpeed() {
		return 0.3;
	}

	@Override
	protected float agility() {
		return 0.5F;
	}

	@Override
	protected float maxPitch() {
		return 30.0F;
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
		return new Vec3(0.0, 3.0, 0.0);
	}

	@Override
	protected float bulletFactor() {
		return 0.25F;
	}

	@Override
	public float engineLoudness() {
		return 1.25F;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 512.0 * 512.0;
	}

	// ------------------------------------------------------------------ the ramp

	public boolean rampOpen() {
		return this.entityData.get(DATA_RAMP);
	}

	/** How far the ramp is open (0 shut, 1 open), smoothed for the renderer. */
	public float rampAmount(float partialTick) {
		return Mth.lerp(partialTick, rampPosO, rampPos);
	}

	public int cargoCount() {
		return this.entityData.get(DATA_CARGO);
	}

	private void setRamp(boolean open, @Nullable Player by) {
		if (rampOpen() == open) {
			return;
		}
		this.entityData.set(DATA_RAMP, open);
		this.playSound(SoundEvents.PISTON_EXTEND, 1.6F, open ? 0.5F : 0.45F);
		this.playSound(SoundEvents.IRON_TRAPDOOR_OPEN, 1.2F, 0.5F);
		jumpTimer = 0;
		if (by != null) {
			by.sendOverlayMessage(Component.translatable(open ? "message.militarymod.transport_ramp_open" : "message.militarymod.transport_ramp_shut")
				.withStyle(open ? ChatFormatting.GREEN : ChatFormatting.YELLOW));
		}
		if (open && !groundBelow(3)) {
			for (Entity e : this.getPassengers()) {
				if (e instanceof Player p && p != by) {
					p.sendOverlayMessage(Component.translatable("message.militarymod.transport_green_light").withStyle(ChatFormatting.GREEN));
				}
			}
		}
	}

	/** Called by the mixin that stops a player from leaving: on the ground anybody may leave, in the air only with the ramp open. */
	public boolean mayLeave(Player player) {
		if (this.onGround() || groundBelow(3) || rampOpen()) {
			return true;
		}
		if (player instanceof net.minecraft.server.level.ServerPlayer sp && sp.tickCount - denyTimer > 40) {
			denyTimer = sp.tickCount;
			sp.sendOverlayMessage(Component.translatable("message.militarymod.transport_ramp_closed").withStyle(ChatFormatting.RED));
		}
		return false;
	}

	// ------------------------------------------------------------------ seats

	private void readSeats() {
		String raw = this.entityData.get(DATA_SEATS);
		if (raw.equals(seatsSeen)) {
			return;
		}
		seatsSeen = raw;
		java.util.Arrays.fill(seats, -1);
		if (!raw.isEmpty()) {
			String[] parts = raw.split(",");
			for (int i = 0; i < Math.min(parts.length, SEATS); i++) {
				try {
					seats[i] = Integer.parseInt(parts[i]);
				} catch (NumberFormatException ignored) {
					seats[i] = -1;
				}
			}
		}
	}

	private void writeSeats() {
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < SEATS; i++) {
			if (i > 0) {
				sb.append(',');
			}
			sb.append(seats[i]);
		}
		seatsSeen = sb.toString();
		this.entityData.set(DATA_SEATS, seatsSeen);
	}

	/** The seat a passenger sits in (0 pilot, 1 co-pilot), or the boarding order while the seat list has not arrived yet. */
	public int seatOf(Entity passenger) {
		if (!this.level().isClientSide()) {
			for (int i = 0; i < SEATS; i++) {
				if (seats[i] == passenger.getId()) {
					return i;
				}
			}
		} else {
			readSeats();
			for (int i = 0; i < SEATS; i++) {
				if (seats[i] == passenger.getId()) {
					return i;
				}
			}
		}
		return Math.min(this.getPassengers().indexOf(passenger), SEATS - 1);
	}

	public @Nullable Entity passengerAt(int seat) {
		for (Entity e : this.getPassengers()) {
			if (seatOf(e) == seat) {
				return e;
			}
		}
		return null;
	}

	private int freeSeat(Entity passenger) {
		boolean person = passenger instanceof Player;
		// the pilot's seat belongs to a player (or to the soldier the pilot is seated as), the troops start behind the cockpit
		int first = person || seatingPilot ? 0 : FIRST_TROOP_SEAT;
		for (int i = first; i < SEATS; i++) {
			if (seats[i] < 0) {
				return i;
			}
		}
		return -1;
	}

	@Override
	protected boolean canAddPassenger(Entity passenger) {
		// (a client just follows what the server decided)
		return this.level().isClientSide() || freeSeat(passenger) >= 0;
	}

	@Override
	protected void addPassenger(Entity passenger) {
		if (!this.level().isClientSide()) {
			int seat = freeSeat(passenger);
			if (seat >= 0) {
				seats[seat] = passenger.getId();
				writeSeats();
			}
		}
		super.addPassenger(passenger);
		if (this.level() instanceof ServerLevel && passenger instanceof Player player && squadTimer < 0 && !(this.getPassengers().stream().anyMatch(e -> e instanceof SoldierEntity))) {
			// the soldiers that follow the player climb in a moment later
			squadTimer = 6;
			squadLeader = player.getUUID();
		}
	}

	@Override
	protected boolean takesControls(Entity passenger) {
		if (seatOf(passenger) != SEAT_PILOT) {
			return false;
		}
		// A client takes all passengers off and puts them back whenever the passenger list changes (a soldier jumps, the squad
		// climbs in): that is not the pilot sitting down, and it must not reset his speed and throttle (the plane would stall).
		return this.tickCount - lastPilotTick > PILOT_GRACE_TICKS;
	}

	@Override
	protected void removePassenger(Entity passenger) {
		if (!this.level().isClientSide()) {
			for (int i = 0; i < SEATS; i++) {
				if (seats[i] == passenger.getId()) {
					seats[i] = -1;
				}
			}
			writeSeats();
		}
		super.removePassenger(passenger);
	}

	@Override
	public @Nullable LivingEntity getControllingPassenger() {
		return passengerAt(SEAT_PILOT) instanceof Player p ? p : null;
	}

	@Override
	public @Nullable SoldierEntity aiPilot() {
		return passengerAt(SEAT_PILOT) instanceof SoldierEntity s ? s : null;
	}

	@Override
	public boolean pilotSeatFree() {
		return passengerAt(SEAT_PILOT) == null;
	}

	/** The HUD shows the hull; the vanilla heart rows for a 180 HP vehicle would cover the screen. */
	@Override
	public boolean showVehicleHealth() {
		return false;
	}

	@Override
	public boolean seatPilot(SoldierEntity soldier) {
		// the pilot's seat is the first one: the soldier takes it even when troops sit in the back already
		seatingPilot = true;
		try {
			return super.seatPilot(soldier);
		} finally {
			seatingPilot = false;
		}
	}

	@Override
	protected boolean unmanned() {
		return getControllingPassenger() == null && aiPilot() == null;
	}

	@Override
	protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
		int seat = Mth.clamp(seatOf(passenger), 0, SEATS - 1);
		if (seat == SEAT_PILOT) {
			return super.getPassengerAttachmentPoint(passenger, dimensions, scale);
		}
		// the seat turns with the plane the way the model does (pitch and roll around the pivot)
		Vec3 pivot = modelPivot();
		Vec3 pos = SEAT[seat].subtract(pivot)
			.zRot(roll * Mth.DEG_TO_RAD)
			.xRot(-this.getXRot() * Mth.DEG_TO_RAD)
			.add(pivot);
		if (seat == SEAT_COPILOT) {
			// like the pilot, the co-pilot's eye is above the roof: the seat point is the eye
			double eyeAboveSeat = passenger.getEyeHeight() - passenger.getVehicleAttachmentPoint(this).y;
			pos = pos.subtract(0.0, eyeAboveSeat, 0.0);
		}
		return pos.yRot(-this.getYRot() * Mth.DEG_TO_RAD);
	}

	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
		float yaw = -this.getYRot() * Mth.DEG_TO_RAD;
		if (!this.level().isClientSide() && rampOpen()) {
			// out of the open ramp, straight into the slipstream (on the ground: down the ramp)
			Vec3 exit = groundBelow(2) ? new Vec3(0.0, 0.1, RAMP_EXIT.z) : RAMP_EXIT;
			return this.position().add(exit.yRot(yaw));
		}
		double side = seatOf(passenger) % 2 == 0 ? 4.2 : -4.2;
		return this.position().add(new Vec3(side, 0, -1.0).yRot(yaw));
	}

	// ------------------------------------------------------------------ people leave the plane

	/** Whoever leaves the plane in the air gets a parachute (the pilot's ejection seat of the fighters is not for this aircraft). */
	@Override
	protected void bailOut(LivingEntity crew) {
		if (!rampOpen() || !(this.level() instanceof ServerLevel)) {
			// plane shot down or crashing: no time to think, the chute opens at once
			ParachuteEntity.deployLater(crew, 6, serverVelocity().scale(0.5));
			return;
		}
		crew.setDeltaMovement(serverVelocity().scale(0.55).add(0.0, -0.1, 0.0));
		crew.needsSync = true;
		ParachuteEntity.deployLater(crew, 14, crew.getDeltaMovement());
		this.playSound(SoundEvents.WIND_CHARGE_BURST.value(), 1.5F, 0.6F);
	}

	/** The distance to the ground below the plane in blocks (max 80). */
	public int heightAboveGround() {
		Vec3 from = this.position();
		BlockHitResult hit = this.level().clip(new ClipContext(from, from.add(0, -80, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this));
		return hit.getType() == HitResult.Type.MISS ? 80 : (int) (from.y - hit.getLocation().y);
	}

	// ------------------------------------------------------------------ boarding and loading

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		ItemStack held = player.getItemInHand(hand);
		if (held.is(Items.IRON_BLOCK) && this.getHealth() < this.getMaxHealth()) {
			if (!this.level().isClientSide()) {
				this.heal(25.0F);
				held.consume(1, player);
				this.playSound(SoundEvents.ANVIL_USE, 0.8F, 1.2F);
			}
			return InteractionResult.SUCCESS;
		}
		if (player.isSecondaryUseActive() && held.getItem() instanceof de.militarymod.item.SoldierItem) {
			// like on the jets: sneaking with a soldier puts him in the pilot's seat (the item does that)
			return InteractionResult.PASS;
		}
		if (player.isSecondaryUseActive()) {
			if (!this.level().isClientSide()) {
				if (!held.isEmpty()) {
					loadCargo(player, held);
				} else if (!cargo.isEmpty()) {
					unloadCargo(player);
				} else if (this.getPassengers().isEmpty()) {
					if (this.getHealth() >= this.getMaxHealth() * 0.5F) {
						if (this.level() instanceof ServerLevel level) {
							packUp(player, level);
							this.discard();
						}
					} else {
						player.sendOverlayMessage(Component.translatable("message.militarymod.tank_too_damaged").withStyle(ChatFormatting.RED));
					}
				} else {
					player.sendOverlayMessage(Component.translatable("message.militarymod.transport_occupied").withStyle(ChatFormatting.RED));
				}
			}
			return InteractionResult.SUCCESS;
		}
		if (!this.level().isClientSide()) {
			if (freeSeat(player) < 0) {
				player.sendOverlayMessage(Component.translatable("message.militarymod.transport_full").withStyle(ChatFormatting.RED));
			} else if (player.startRiding(this)) {
				int seat = seatOf(player);
				player.sendOverlayMessage(Component.translatable("message.militarymod.transport_boarded",
					Component.translatable(seat == SEAT_PILOT ? "message.militarymod.transport_seat.pilot" : seat == SEAT_COPILOT ? "message.militarymod.transport_seat.copilot"
						: "message.militarymod.transport_seat.troop")).withStyle(ChatFormatting.GREEN));
			}
		}
		return InteractionResult.SUCCESS;
	}

	private void loadCargo(Player player, ItemStack held) {
		if (cargo.size() >= CARGO_SLOTS) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.transport_cargo_full", CARGO_SLOTS).withStyle(ChatFormatting.RED));
			return;
		}
		ItemStack taken = held.copy();
		if (!player.getAbilities().instabuild) {
			held.setCount(0);
		}
		cargo.add(taken);
		syncCargo();
		this.playSound(SoundEvents.IRON_DOOR_CLOSE, 1.0F, 0.8F);
		player.sendOverlayMessage(Component.translatable("message.militarymod.transport_cargo_loaded", taken.getCount(), taken.getHoverName(), cargo.size(), CARGO_SLOTS)
			.withStyle(ChatFormatting.GREEN));
	}

	private void unloadCargo(Player player) {
		ItemStack last = cargo.remove(cargo.size() - 1);
		syncCargo();
		if (!player.getInventory().add(last) && this.level() instanceof ServerLevel level) {
			player.spawnAtLocation(level, last);
		}
		this.playSound(SoundEvents.IRON_DOOR_OPEN, 1.0F, 0.9F);
		player.sendOverlayMessage(Component.translatable("message.militarymod.transport_cargo_unloaded", last.getHoverName(), cargo.size(), CARGO_SLOTS)
			.withStyle(ChatFormatting.YELLOW));
	}

	private void syncCargo() {
		this.entityData.set(DATA_CARGO, cargo.size());
	}

	@Override
	protected void packUp(Player player, ServerLevel level) {
		give(player, level, new ItemStack(ModItems.TRANSPORT_PLANE));
	}

	// ------------------------------------------------------------------ controls (server)

	@Override
	public void control(Player pilot, int action) {
		if (!(this.level() instanceof ServerLevel level) || pilot != this.getControllingPassenger()) {
			return;
		}
		switch (action) {
			case ModNetworking.JET_SWITCH -> setRamp(!rampOpen(), pilot);
			case ModNetworking.JET_SECONDARY -> dropCargo(level, pilot);
			case ModNetworking.JET_CANNON -> {
			}
			default -> super.control(pilot, action); // crash report, flares
		}
	}

	@Override
	public boolean aiHasCannon() {
		return false;
	}

	@Override
	public int aiOrdnance() {
		return 0;
	}

	@Override
	public int aiBombsLeft() {
		return 0;
	}

	/** Pushes the next stack of the hold out of the open ramp on a parachute. */
	private void dropCargo(ServerLevel level, Player pilot) {
		if (dropCooldown > 0) {
			return;
		}
		dropCooldown = DROP_INTERVAL;
		if (cargo.isEmpty()) {
			pilot.sendOverlayMessage(Component.translatable("message.militarymod.transport_cargo_empty").withStyle(ChatFormatting.RED));
			return;
		}
		if (!rampOpen()) {
			pilot.sendOverlayMessage(Component.translatable("message.militarymod.transport_drop_ramp").withStyle(ChatFormatting.RED));
			return;
		}
		if (groundBelow(3) || this.onGround()) {
			pilot.sendOverlayMessage(Component.translatable("message.militarymod.transport_drop_ground").withStyle(ChatFormatting.RED));
			return;
		}
		ItemStack stack = cargo.remove(0);
		syncCargo();
		Vec3 at = this.position().add(RAMP_EXIT.yRot(-this.getYRot() * Mth.DEG_TO_RAD)).add(0, -1.0, 0);
		ParachuteEntity.dropCargo(level, at, this.getYRot(), serverVelocity().scale(0.5), stack, pilot.getUUID());
		this.playSound(SoundEvents.PISTON_CONTRACT, 1.6F, 0.5F);
		pilot.sendOverlayMessage(Component.translatable("message.militarymod.transport_cargo_away", stack.getHoverName(), cargo.size()).withStyle(ChatFormatting.YELLOW));
	}

	// ------------------------------------------------------------------ ticking

	@Override
	public void tick() {
		super.tick();
		if (this.getControllingPassenger() != null || this.aiPilot() != null) {
			lastPilotTick = this.tickCount;
		}
		if (this.level().isClientSide()) {
			rampPosO = rampPos;
			float target = rampOpen() ? 1.0F : 0.0F;
			rampPos = Mth.approach(rampPos, target, 1.0F / RAMP_TICKS);
			return;
		}
		if (dropCooldown > 0) {
			dropCooldown--;
		}
		if (this.level() instanceof ServerLevel level) {
			if (squadTimer >= 0 && --squadTimer < 0) {
				callSquad(level);
			}
			jumpMaster(level);
		}
	}

	/** With the ramp open the soldiers go out one after the other: they jump in the air, and walk out on the ground. */
	private void jumpMaster(ServerLevel level) {
		if (!rampOpen()) {
			return;
		}
		if (++jumpTimer < JUMP_INTERVAL) {
			return;
		}
		jumpTimer = 0;
		boolean ground = this.onGround() || groundBelow(2);
		if (ground ? serverVelocity().horizontalDistance() > 0.15 : heightAboveGround() < JUMP_HEIGHT) {
			return;
		}
		// the one at the back of the cargo bay goes first (the troop seats are numbered from the ramp towards the cockpit)
		SoldierEntity next = null;
		int best = Integer.MAX_VALUE;
		for (Entity e : this.getPassengers()) {
			if (e instanceof SoldierEntity s) {
				int seat = seatOf(s);
				if (seat >= FIRST_TROOP_SEAT && seat < best) {
					best = seat;
					next = s;
				}
			}
		}
		if (next != null) {
			next.stopRiding();
		}
	}

	/** The soldiers who follow the player that just got in climb in after them. */
	private void callSquad(ServerLevel level) {
		Player leader = squadLeader == null ? null : level.getPlayerByUUID(squadLeader);
		squadLeader = null;
		if (leader == null || leader.getVehicle() != this || rampOpen() || !(this.onGround() || groundBelow(3))) {
			return;
		}
		List<SoldierEntity> followers = level.getEntitiesOfClass(SoldierEntity.class, this.getBoundingBox().inflate(SQUAD_RANGE, 8.0, SQUAD_RANGE),
			s -> s.isAlive() && !s.isPassenger() && s.canCommand(leader) && s.order() == SoldierEntity.Order.FOLLOW);
		int boarded = 0;
		for (SoldierEntity s : followers) {
			if (freeSeat(s) >= 0 && s.startRiding(this, true, false)) {
				boarded++;
			}
		}
		if (boarded > 0) {
			this.playSound(SoundEvents.ARMOR_EQUIP_IRON.value(), 1.2F, 0.8F);
			leader.sendOverlayMessage(Component.translatable("message.militarymod.transport_squad", boarded).withStyle(ChatFormatting.GREEN));
		}
	}

	// ------------------------------------------------------------------ damage, saving

	/** The cargo is lost with the aircraft: it lands on the ground around the wreck. */
	private void spillCargo(ServerLevel level) {
		Vec3 p = this.position();
		for (ItemStack stack : cargo) {
			level.addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(level, p.x, p.y + 1.0, p.z, stack.copy()));
		}
		cargo.clear();
		syncCargo();
	}

	@Override
	public void crash(ServerLevel level) {
		if (!this.isRemoved()) {
			spillCargo(level);
		}
		super.crash(level);
	}

	@Override
	public void die(DamageSource source) {
		if (this.level() instanceof ServerLevel level) {
			spillCargo(level);
		}
		super.die(source);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("Ramp", rampOpen());
		ValueOutput.TypedOutputList<ItemStack> list = output.list("Cargo", ItemStack.OPTIONAL_CODEC);
		for (ItemStack stack : cargo) {
			list.add(stack);
		}
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.entityData.set(DATA_RAMP, input.getBooleanOr("Ramp", false));
		rampPos = rampPosO = rampOpen() ? 1.0F : 0.0F;
		cargo.clear();
		for (ItemStack stack : input.listOrEmpty("Cargo", ItemStack.OPTIONAL_CODEC)) {
			if (!stack.isEmpty() && cargo.size() < CARGO_SLOTS) {
				cargo.add(stack);
			}
		}
		syncCargo();
	}
}
