package de.militarymod.entity;

import de.militarymod.block.RadarStationBlockEntity;
import de.militarymod.item.ModItems;
import de.militarymod.missile.Emitters;
import de.militarymod.network.ModNetworking;
import java.util.ArrayDeque;
import java.util.Deque;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Two-seat strike fighter: flies like the fighter jet, carries four air-launched cruise missiles and a strong
 * ground-mapping radar. The pilot marks targets on the radar or with the crosshair; each missile flies to its
 * marked target on its own and follows vehicles and creatures.
 */
public class StrikeJetEntity extends FighterJetEntity {
	public static final int MAX_MISSILES = 4;
	/** Radius of the radar picture sent to the pilot. */
	public static final int RADAR_RANGE = 256;
	/** The radar warning receiver hears SAM sites and other radars a bit further out. */
	public static final int EMITTER_RANGE = 320;
	public static final double MIN_TARGET_RANGE = 24.0;
	public static final double MAX_TARGET_RANGE = 640.0;
	private static final int LAUNCH_INTERVAL = 12;

	private static final EntityDataAccessor<Integer> DATA_MISSILES = SynchedEntityData.defineId(StrikeJetEntity.class, EntityDataSerializers.INT);

	private record Strike(int entityId, Vec3 point) {}

	private final Deque<Strike> queue = new ArrayDeque<>();
	private int launchCooldown;
	private int radarTimer;

	public StrikeJetEntity(EntityType<? extends StrikeJetEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return FighterJetEntity.createAttributes()
			.add(Attributes.MAX_HEALTH, 100.0)
			.add(Attributes.ARMOR, 6.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_MISSILES, 0);
	}

	public int missiles() {
		return this.entityData.get(DATA_MISSILES);
	}

	// ------------------------------------------------------------------ stores

	@Override
	public Loadout loadout() {
		return new Loadout(0, 0, missiles(), weapon());
	}

	@Override
	public void setLoadout(Loadout loadout) {
		this.entityData.set(DATA_MISSILES, Mth.clamp(loadout.missiles(), 0, MAX_MISSILES));
	}

	@Override
	protected boolean loadStores(Player player, ItemStack held) {
		if (held.is(ModItems.ROCKET) || held.is(ModItems.AIRCRAFT_BOMB)) {
			if (!this.level().isClientSide()) {
				player.sendOverlayMessage(Component.translatable("message.militarymod.strike_only_missiles").withStyle(ChatFormatting.RED));
			}
			return true;
		}
		if (!held.is(ModItems.CRUISE_MISSILE)) {
			return false;
		}
		if (!this.level().isClientSide()) {
			int taken = Math.min(held.getCount(), MAX_MISSILES - missiles());
			if (taken > 0) {
				this.entityData.set(DATA_MISSILES, missiles() + taken);
				if (!player.getAbilities().instabuild) {
					held.shrink(taken);
				}
				this.playSound(SoundEvents.IRON_DOOR_CLOSE, 1.0F, 0.9F);
			}
			player.sendOverlayMessage(Component.translatable("message.militarymod.strike_stores", missiles(), MAX_MISSILES).withStyle(ChatFormatting.GREEN));
		}
		return true;
	}

	@Override
	protected void packUp(Player player, ServerLevel level) {
		give(player, level, new ItemStack(ModItems.STRIKE_JET));
		give(player, level, new ItemStack(ModItems.CRUISE_MISSILE, missiles()));
	}

	// ------------------------------------------------------------------ weapons (server)

	@Override
	public void control(Player pilot, int action) {
		// right click and V are handled by the pilot's radar on the client; the rest is the fighter's
		if (action != ModNetworking.JET_SECONDARY && action != ModNetworking.JET_SWITCH) {
			super.control(pilot, action);
		}
	}

	/** Server: the pilot fires a cruise missile at a marked target (entity id, or -1 for a point on the ground). */
	public void queueStrike(ServerPlayer pilot, int entityId, Vec3 point) {
		if (!(this.level() instanceof ServerLevel level) || pilot != this.getControllingPassenger()) {
			return;
		}
		if (missiles() - queue.size() <= 0) {
			pilot.sendOverlayMessage(Component.translatable("message.militarymod.strike_empty").withStyle(ChatFormatting.RED));
			return;
		}
		if (this.onGround() || groundBelow(2)) {
			pilot.sendOverlayMessage(Component.translatable("message.militarymod.strike_airborne").withStyle(ChatFormatting.RED));
			return;
		}
		Entity e = entityId >= 0 ? level.getEntity(entityId) : null;
		Vec3 aim = point;
		if (e != null && e.isAlive() && e != this && e.getRootVehicle() != this) {
			aim = Guidance.center(e);
		} else {
			entityId = -1;
		}
		if (!Double.isFinite(aim.x) || !Double.isFinite(aim.z)) {
			return;
		}
		if (!Double.isFinite(aim.y)) {
			aim = new Vec3(aim.x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(aim.x), Mth.floor(aim.z)), aim.z);
		}
		double d = Math.sqrt(Mth.square(aim.x - this.getX()) + Mth.square(aim.z - this.getZ()));
		if (d < MIN_TARGET_RANGE || d > MAX_TARGET_RANGE) {
			pilot.sendOverlayMessage(Component.translatable(d < MIN_TARGET_RANGE ? "message.militarymod.strike_too_close" : "message.militarymod.strike_too_far",
				(int) MIN_TARGET_RANGE, (int) MAX_TARGET_RANGE).withStyle(ChatFormatting.RED));
			return;
		}
		if (queue.size() < MAX_MISSILES) {
			queue.add(new Strike(entityId, aim));
		}
	}

	@Override
	public int aiOrdnance() {
		return missiles();
	}

	/** A soldier at the controls fires a cruise missile at a point or creature (no queue: one at a time). */
	@Override
	public boolean aiMissile(ServerLevel level, SoldierEntity pilot, Vec3 point, int entityId) {
		if (missiles() <= 0 || launchCooldown > 0 || this.onGround() || groundBelow(2)) {
			return false;
		}
		double d = Math.sqrt(Mth.square(point.x - this.getX()) + Mth.square(point.z - this.getZ()));
		if (d < MIN_TARGET_RANGE || d > MAX_TARGET_RANGE) {
			return false;
		}
		launch(level, new Strike(entityId, point), null);
		launchCooldown = LAUNCH_INTERVAL;
		return true;
	}

	private void launch(ServerLevel level, Strike strike, @Nullable ServerPlayer pilot) {
		int left = missiles();
		this.entityData.set(DATA_MISSILES, left - 1);
		// outer pylons first, alternating left and right
		double side = (left % 2 == 0 ? 1.0 : -1.0) * (left > 2 ? 1.8 : 1.15);
		Vec3 offset = new Vec3(side, 0.15, 0.3).yRot(-this.getYRot() * Mth.DEG_TO_RAD);
		Vec3 pos = this.position().add(offset);
		Vec3 velocity = serverVelocity().add(0, -0.12, 0);
		level.addFreshEntity(LongRangeMissile.airLaunch(level, pos, velocity, strike.point(), strike.entityId()));
		level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.PISTON_CONTRACT, SoundSource.PLAYERS, 1.5F, 0.6F);
		if (pilot != null) {
			double d = Math.sqrt(Mth.square(strike.point().x - this.getX()) + Mth.square(strike.point().z - this.getZ()));
			int seconds = (int) Math.ceil(d / (LongRangeMissile.DIRECT_SPEED * 20.0)) + 1;
			pilot.sendOverlayMessage(Component.translatable("message.militarymod.strike_away", (int) d, seconds, left - 1, MAX_MISSILES)
				.withStyle(ChatFormatting.YELLOW));
		}
	}

	// ------------------------------------------------------------------ ticking

	@Override
	public void tick() {
		super.tick();
		if (this.level() instanceof ServerLevel level) {
			ServerPlayer pilot = this.getControllingPassenger() instanceof ServerPlayer p ? p : null;
			if (launchCooldown > 0) {
				launchCooldown--;
			} else if (!queue.isEmpty()) {
				Strike strike = queue.poll();
				if (missiles() > 0) {
					launch(level, strike, pilot);
					launchCooldown = LAUNCH_INTERVAL;
				}
			}
			if (pilot == null) {
				queue.clear();
			} else if (++radarTimer >= 10) {
				radarTimer = 0;
				Vec3 c = this.position();
				ServerPlayNetworking.send(pilot, new ModNetworking.StrikeRadarPayload(this.getId(), c.x, c.y, c.z,
					RadarStationBlockEntity.scanTracks(level, c, this, RADAR_RANGE, 160), Emitters.around(level, c, EMITTER_RANGE)));
			}
		}
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("CruiseMissiles", missiles());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.entityData.set(DATA_MISSILES, Mth.clamp(input.getIntOr("CruiseMissiles", 0), 0, MAX_MISSILES));
	}
}
