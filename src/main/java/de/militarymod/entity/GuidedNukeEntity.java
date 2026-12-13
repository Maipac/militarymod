package de.militarymod.entity;

import de.militarymod.ModGameRules;
import de.militarymod.item.ModItems;
import de.militarymod.missile.NuclearBlast;
import de.militarymod.network.ModNetworking;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The guided nuclear bomb of the stealth bomber. It drops away from the bomb bay in free fall for a moment, then its
 * fins take over and it flies, steering with a limited turn rate, towards the target point; the pilot can pick another
 * point on the satellite view while it is on its way (see {@link #steer}). It goes off (a nuclear blast, see
 * {@link NuclearBlast}) where it touches the ground, water or anything solid, or when it reaches the target.
 *
 * <p>Radars and air defences do not track it: it is a glide bomb, not a missile. Every other tick it reports its
 * position to the pilot ({@link ModNetworking.StealthTrackPayload}): the far-away bomb is not tracked by the pilot's client.
 */
public class GuidedNukeEntity extends ThrowableItemProjectile {
	/** Ticks of free fall after the release, so the bomb clears the aircraft before it starts to steer. */
	public static final int FREE_FALL_TICKS = 14;
	/** Cruise speed of the guided bomb (blocks per tick) and how quickly it gets there. */
	public static final double SPEED = 2.3;
	private static final double ACCELERATION = 0.06;
	/** Turn rate in radians per tick. */
	private static final double TURN_RATE = Math.toRadians(4.0);
	/** Blocks of horizontal distance the bomb covers per block of height it has above its target. */
	public static final double GLIDE_RATIO = 3.0;
	/** The bomb goes off after this many ticks wherever it is (it must never fly forever). */
	private static final int MAX_LIFE = 20 * 90;
	private static final double ARRIVAL_DISTANCE = 3.5;

	private double targetX;
	private double targetZ;
	private double targetY;
	private @Nullable UUID pilot;
	private double speed;
	private int age;
	private boolean exploded;

	public GuidedNukeEntity(EntityType<? extends GuidedNukeEntity> type, Level level) {
		super(type, level);
	}

	/** Creates a bomb at {@code pos} that falls away with the aircraft's velocity and then flies to the target point. */
	public static GuidedNukeEntity create(ServerLevel level, ServerPlayer pilot, Vec3 pos, Vec3 velocity, double x, double z) {
		GuidedNukeEntity bomb = new GuidedNukeEntity(ModEntities.GUIDED_NUKE, level);
		bomb.setOwner(pilot);
		bomb.pilot = pilot.getUUID();
		bomb.setPos(pos.x, pos.y, pos.z);
		bomb.setDeltaMovement(velocity);
		bomb.speed = velocity.length();
		bomb.setTarget(level, x, z);
		return bomb;
	}

	// ------------------------------------------------------------------ target

	/** Height of the ground at a point: the real surface where the chunk is loaded, otherwise sea level. */
	public static double groundAt(ServerLevel level, double x, double z) {
		int bx = Mth.floor(x);
		int bz = Mth.floor(z);
		return level.hasChunk(bx >> 4, bz >> 4) ? level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz) : level.getSeaLevel();
	}

	private void setTarget(ServerLevel level, double x, double z) {
		this.targetX = x;
		this.targetZ = z;
		this.targetY = groundAt(level, x, z);
		// the land around the target must be there when the bomb arrives (and for the picture on the pilot's screen)
		level.getChunkSource().addTicketWithRadius(TicketType.PORTAL, ChunkPos.containing(BlockPos.containing(x, targetY, z)), 4);
	}

	public double targetX() {
		return targetX;
	}

	public double targetZ() {
		return targetZ;
	}

	public @Nullable UUID pilotId() {
		return pilot;
	}

	/** How far from {@code pos} the bomb can still reach (horizontally) when it targets the ground at {@code groundY}. */
	public static double reach(double height) {
		return Math.max(0.0, height) * GLIDE_RATIO;
	}

	/** The pilot picks another point on the satellite view while the bomb is on its way. */
	public void steer(ServerPlayer who, int x, int z) {
		if (!(this.level() instanceof ServerLevel level) || !who.getUUID().equals(pilot)) {
			return;
		}
		if (age <= FREE_FALL_TICKS) {
			who.sendOverlayMessage(Component.translatable("message.militarymod.nuke_steer_wait").withStyle(ChatFormatting.YELLOW));
			return;
		}
		double tx = x + 0.5;
		double tz = z + 0.5;
		if (!level.getWorldBorder().isWithinBounds(tx, tz)) {
			return;
		}
		double ground = groundAt(level, tx, tz);
		double dist = Math.hypot(tx - this.getX(), tz - this.getZ());
		if (dist > reach(this.getY() - ground)) {
			who.sendOverlayMessage(Component.translatable("message.militarymod.nuke_steer_far").withStyle(ChatFormatting.RED));
			return;
		}
		setTarget(level, tx, tz);
		who.sendOverlayMessage(Component.translatable("message.militarymod.nuke_steered", x, z).withStyle(ChatFormatting.GREEN));
		sendTrack(level, 1);
	}

	// ------------------------------------------------------------------ flight

	@Override
	protected Item getDefaultItem() {
		return ModItems.GUIDED_NUKE;
	}

	@Override
	protected double getDefaultGravity() {
		return 0.0;
	}

	@Override
	protected float getAirDrag() {
		return 1.0F;
	}

	@Override
	public void tick() {
		if (this.level() instanceof ServerLevel level && !exploded) {
			age++;
			Vec3 pos = this.position();
			if (age % 4 == 1) {
				level.getChunkSource().addTicketWithRadius(TicketType.PORTAL, ChunkPos.containing(BlockPos.containing(pos)), 3);
			}
			if (age % 10 == 0) {
				// the ground at the target may only now have been generated or loaded
				targetY = groundAt(level, targetX, targetZ);
			}
			if (age > MAX_LIFE) {
				explode(level, pos);
				return;
			}
			guide(level, pos);
			if (exploded) {
				return;
			}
			if (age % 2 == 0) {
				sendTrack(level, age <= FREE_FALL_TICKS ? 0 : 1);
			}
			if (age > 2 && this.isInWater()) {
				// goes off on the water surface instead of sinking
				explode(level, pos);
				return;
			}
		} else if (this.level().isClientSide()) {
			Vec3 v = this.getDeltaMovement();
			Vec3 back = this.position().subtract(v.scale(0.6));
			this.level().addParticle(ParticleTypes.CLOUD, back.x, back.y, back.z, 0, 0, 0);
			if (this.tickCount % 2 == 0) {
				this.level().addParticle(ParticleTypes.SMOKE, back.x, back.y, back.z, 0, 0.01, 0);
			}
		}
		super.tick();
	}

	private void guide(ServerLevel level, Vec3 pos) {
		Vec3 v = this.getDeltaMovement();
		if (age <= FREE_FALL_TICKS) {
			// falls away from the bomber, nose down
			this.setDeltaMovement(v.x * 0.995, v.y - 0.045, v.z * 0.995);
			this.needsSync = true;
			return;
		}
		Vec3 aim = new Vec3(targetX, targetY + 1.0, targetZ);
		Vec3 want = aim.subtract(pos);
		double dist = want.length();
		if (dist < ARRIVAL_DISTANCE) {
			explode(level, pos);
			return;
		}
		speed = Math.min(SPEED, Math.max(v.length(), 0.8) + ACCELERATION);
		Vec3 heading = v.lengthSqr() > 1.0E-4 ? v.normalize() : want.scale(1.0 / dist);
		Vec3 dir = Guidance.turn(heading, want.scale(1.0 / dist), TURN_RATE);
		this.setDeltaMovement(dir.scale(speed));
		this.needsSync = true;
	}

	/** The pilot's screen follows the bomb: phase 0 = falling away, 1 = flying to the target, 2 = gone off. */
	private void sendTrack(ServerLevel level, int phase) {
		if (pilot == null) {
			return;
		}
		ServerPlayer who = level.getServer().getPlayerList().getPlayer(pilot);
		if (who != null && who.level() == level) {
			ServerPlayNetworking.send(who, new ModNetworking.StealthTrackPayload(this.getId(), (float) this.getX(), (float) this.getY(), (float) this.getZ(),
				Mth.floor(targetX), Mth.floor(targetZ), (int) Math.round(targetY), phase));
		}
	}

	// ------------------------------------------------------------------ detonation

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		// anything solid it runs into sets it off: see onHit
	}

	@Override
	protected void onHit(HitResult hit) {
		if (this.level() instanceof ServerLevel level && !exploded && age > 2) {
			Vec3 at = hit.getType() == HitResult.Type.MISS ? this.position() : hit.getLocation();
			explode(level, at);
		}
	}

	/** Goes off now at {@code at}: a nuclear blast and a last message to the pilot. */
	public void explode(ServerLevel level, Vec3 at) {
		if (exploded || this.isRemoved()) {
			return;
		}
		exploded = true;
		sendTrack(level, 2);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.HOSTILE, 8.0F, 0.5F);
		NuclearBlast.trigger(level, at);
		this.discard();
	}

	/** True when this world still lets a nuclear blast dig into the ground (shown to the pilot). */
	public static boolean breaksBlocks(ServerLevel level) {
		return level.getGameRules().get(ModGameRules.NUKE_BLOCK_DAMAGE);
	}

	@Override
	public boolean canHitEntity(Entity target) {
		// the bomb ignores everything but the ground: it must not be set off by the aircraft it left or by a bird
		return false;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putDouble("TargetX", targetX);
		output.putDouble("TargetZ", targetZ);
		output.putDouble("TargetY", targetY);
		output.putInt("Age", age);
		if (pilot != null) {
			output.putString("Pilot", pilot.toString());
		}
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		targetX = input.getDoubleOr("TargetX", this.getX());
		targetZ = input.getDoubleOr("TargetZ", this.getZ());
		targetY = input.getDoubleOr("TargetY", this.getY());
		age = input.getIntOr("Age", 0);
		pilot = input.getString("Pilot").map(UUID::fromString).orElse(null);
	}
}
