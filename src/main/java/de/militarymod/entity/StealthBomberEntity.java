package de.militarymod.entity;

import de.militarymod.item.ModItems;
import de.militarymod.missile.SatelliteScanner;
import de.militarymod.network.ModNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Stealth bomber in the spirit of the B-2 Spirit: a flying wing that cruises high and quietly. Nothing picks it up:
 * radar stations, SAM sites, ship and vehicle air defences and enemy fighters do not see it ({@link Stealth#STEALTH_BOMBER}).
 * It has no guns and no flares, only a bomb bay for {@link #BAY_CAPACITY} guided nuclear bombs.
 *
 * <p>V opens the satellite view (a reconnaissance picture of the land below and around, like the satellite terminal's)
 * to pick the target and release a bomb; the picture then follows the bomb until it goes off, and the pilot can point
 * the bomb at another place on the way. While the picture is open the aircraft holds its heading and a level nose.
 */
public class StealthBomberEntity extends FighterJetEntity {
	/** Guided nuclear bombs in the bay. */
	public static final int BAY_CAPACITY = 2;
	/** The bomb is only released this far above the ground (the glide bomb needs room to steer). */
	public static final double MIN_RELEASE_HEIGHT = 60.0;
	/** Blast wave and fireball: the target must be this far away from the aircraft at the moment of release. */
	public static final double MIN_TARGET_DISTANCE = 150.0;
	/** How far from the aircraft the satellite link looks. */
	public static final int SCAN_RANGE = 1600;
	/** The longest glide the satellite view offers, however high the aircraft flies. */
	public static final double MAX_REACH = 1500.0;
	private static final int RELEASE_COOLDOWN = 60;
	/** Pilot's eye on top of the wing, up front at the cockpit bubbles. */
	private static final Vec3 BOMBER_EYE = new Vec3(0.0, 2.3, 3.4);

	private static final EntityDataAccessor<Integer> DATA_NUKES = SynchedEntityData.defineId(StealthBomberEntity.class, EntityDataSerializers.INT);

	/** Set by the client while the satellite view is open: the aircraft then holds heading and a level nose by itself. */
	public static boolean clientHoldLevel;

	private int releaseCooldown;

	public StealthBomberEntity(EntityType<? extends StealthBomberEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return FighterJetEntity.createAttributes()
			.add(Attributes.MAX_HEALTH, 120.0)
			.add(Attributes.ARMOR, 6.0)
			.add(Attributes.CAMERA_DISTANCE, 24.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_NUKES, 0);
	}

	public int nukes() {
		return this.entityData.get(DATA_NUKES);
	}

	// ------------------------------------------------------------------ flight characteristics

	@Override
	protected double maxSpeed() {
		return 1.5;
	}

	@Override
	protected double takeoffSpeed() {
		return 0.55;
	}

	@Override
	public double stallSpeed() {
		return 0.4;
	}

	@Override
	protected float agility() {
		return 0.5F;
	}

	@Override
	protected float maxPitch() {
		return 38.0F;
	}

	@Override
	protected boolean leavesContrails() {
		return false;
	}

	@Override
	protected Vec3 pilotEye() {
		return BOMBER_EYE;
	}

	@Override
	protected Vec3 modelPivot() {
		return new Vec3(0.0, 1.2, 0.0);
	}

	@Override
	protected float bulletFactor() {
		return 0.3F;
	}

	@Override
	public float engineLoudness() {
		return 0.4F;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 512.0 * 512.0;
	}

	/** With the satellite view open the pilot's client holds the heading and a level nose instead of reading the mouse. */
	@Override
	public void travel(Vec3 input) {
		if (clientHoldLevel && this.level().isClientSide() && this.getControllingPassenger() instanceof Player player && player.isLocalPlayer()) {
			flightStep(this.getYRot(), 0.0F, false, false);
			return;
		}
		super.travel(input);
	}

	// ------------------------------------------------------------------ stores

	@Override
	protected boolean loadStores(Player player, ItemStack held) {
		if (held.is(ModItems.GUIDED_NUKE)) {
			if (!this.level().isClientSide()) {
				int taken = Math.min(held.getCount(), BAY_CAPACITY - nukes());
				if (taken > 0) {
					this.entityData.set(DATA_NUKES, nukes() + taken);
					if (!player.getAbilities().instabuild) {
						held.shrink(taken);
					}
					this.playSound(SoundEvents.IRON_DOOR_CLOSE, 1.2F, 0.6F);
				}
				player.sendOverlayMessage(Component.translatable("message.militarymod.stealth_stores", nukes(), BAY_CAPACITY)
					.withStyle(taken > 0 ? ChatFormatting.GREEN : ChatFormatting.YELLOW));
			}
			return true;
		}
		if (held.is(ModItems.ROCKET) || held.is(ModItems.AIRCRAFT_BOMB) || held.is(ModItems.CRUISE_MISSILE) || held.is(ModItems.GIANT_BOMB)
			|| held.is(ModItems.INCENDIARY_BOMB) || held.is(ModItems.BUNKER_BUSTER)) {
			if (!this.level().isClientSide()) {
				player.sendOverlayMessage(Component.translatable("message.militarymod.stealth_only_nukes").withStyle(ChatFormatting.RED));
			}
			return true;
		}
		return false;
	}

	@Override
	protected void packUp(Player player, ServerLevel level) {
		give(player, level, new ItemStack(ModItems.STEALTH_BOMBER));
		give(player, level, new ItemStack(ModItems.GUIDED_NUKE, nukes()));
	}

	@Override
	public boolean aiHasCannon() {
		return false;
	}

	@Override
	public int aiOrdnance() {
		return 0;
	}

	// ------------------------------------------------------------------ controls (server)

	@Override
	public void control(Player pilot, int action) {
		// no guns, no flares (nothing sees it): the only thing the client reports is a crash
		if (action == ModNetworking.JET_CRASH) {
			super.control(pilot, action);
		}
	}

	/** Messages that explain why a release did not work (also shown inside the satellite view). */
	private static void say(ServerPlayer pilot, String key, boolean ok, Object... args) {
		Component text = Component.translatable(key, args);
		pilot.sendOverlayMessage(text.copy().withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.RED));
		ServerPlayNetworking.send(pilot, new ModNetworking.SatelliteStatusPayload(text, ok));
	}

	/** The pilot asks the satellite link for a picture of {@code (x, z)}: the same service the satellite terminal gives. */
	public void scan(ServerPlayer pilot, int x, int z, int scale) {
		if (pilot != this.getControllingPassenger()) {
			return;
		}
		if (Math.abs(x - this.getX()) > SCAN_RANGE || Math.abs(z - this.getZ()) > SCAN_RANGE) {
			say(pilot, "message.militarymod.stealth_scan_far", false, SCAN_RANGE);
			return;
		}
		if (SatelliteScanner.busy(pilot)) {
			say(pilot, "message.militarymod.satellite_busy", false);
			return;
		}
		SatelliteScanner.start(pilot, x, z, scale);
	}

	/** Releases a guided nuclear bomb at the point {@code (x, z)} on the ground. */
	public void release(ServerPlayer pilot, int x, int z) {
		if (!(this.level() instanceof ServerLevel level) || pilot != this.getControllingPassenger()) {
			return;
		}
		if (nukes() <= 0) {
			say(pilot, "message.militarymod.stealth_empty", false);
			return;
		}
		if (releaseCooldown > 0) {
			return;
		}
		double tx = x + 0.5;
		double tz = z + 0.5;
		if (!level.getWorldBorder().isWithinBounds(tx, tz)) {
			say(pilot, "message.militarymod.stealth_border", false);
			return;
		}
		double ground = GuidedNukeEntity.groundAt(level, tx, tz);
		double height = this.getY() - ground;
		double distance = Math.hypot(tx - this.getX(), tz - this.getZ());
		if (this.onGround() || groundBelow(2) || this.getY() - GuidedNukeEntity.groundAt(level, this.getX(), this.getZ()) < MIN_RELEASE_HEIGHT || height < MIN_RELEASE_HEIGHT) {
			say(pilot, "message.militarymod.stealth_too_low", false, (int) MIN_RELEASE_HEIGHT);
			return;
		}
		if (distance < MIN_TARGET_DISTANCE) {
			say(pilot, "message.militarymod.stealth_too_near", false, (int) MIN_TARGET_DISTANCE);
			return;
		}
		double reach = Math.min(MAX_REACH, GuidedNukeEntity.reach(height));
		if (distance > reach) {
			say(pilot, "message.militarymod.stealth_out_of_reach", false, (int) distance, (int) reach);
			return;
		}
		this.entityData.set(DATA_NUKES, nukes() - 1);
		releaseCooldown = RELEASE_COOLDOWN;
		Vec3 start = this.position().add(0.0, -1.6, 0.0);
		GuidedNukeEntity bomb = GuidedNukeEntity.create(level, pilot, start, serverVelocity(), tx, tz);
		level.addFreshEntity(bomb);
		level.playSound(null, start.x, start.y, start.z, SoundEvents.PISTON_CONTRACT, SoundSource.PLAYERS, 2.0F, 0.4F);
		level.playSound(null, start.x, start.y, start.z, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.PLAYERS, 2.0F, 0.6F);
		say(pilot, "message.militarymod.stealth_away", true, x, z, nukes());
	}

	@Override
	public void tick() {
		super.tick();
		if (releaseCooldown > 0) {
			releaseCooldown--;
		}
	}

	/** The bomb in the bay goes off with the aircraft, but not as a nuclear blast: a big ordinary explosion. */
	@Override
	public void crash(ServerLevel level) {
		if (this.isRemoved()) {
			return;
		}
		Vec3 p = this.position();
		int nukes = nukes();
		super.crash(level);
		if (nukes > 0) {
			level.explode(null, p.x, p.y + 1.0, p.z, 6.0F, false, Level.ExplosionInteraction.TNT);
		}
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("Nukes", nukes());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.entityData.set(DATA_NUKES, Mth.clamp(input.getIntOr("Nukes", 0), 0, BAY_CAPACITY));
	}
}
