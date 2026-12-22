package de.militarymod.entity;

import de.militarymod.Hits;
import de.militarymod.item.ModItems;
import de.militarymod.team.Team;
import de.militarymod.team.Teams;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A naval mine: it hangs in the water on its anchor chain, one and a half blocks below the surface, arms itself after a few
 * seconds and goes off under any foreign ship, boat or submarine that comes within a few blocks of it. A submarine that dives
 * deeper than the mine hangs passes underneath. The owner, the team and their vehicles pass it safely.
 *
 * <p>Radar does not see it; a sonar hears it from a fraction of its range (see {@link Sonar}). Any damage sets it off (a burst
 * from a machine gun, a shell, a blast next to it, which sets off the next mine in a chain), and so does a foreign hand that
 * tries to take it out. Sneaking with an empty hand takes it back for the owner and the team.
 */
public class SeaMineEntity extends Entity implements Owned {
	/** How close a hull must come. */
	public static final double TRIGGER_RADIUS = 3.4;
	/** Ticks after laying until it is armed (the layer gets away). */
	public static final int ARM_TICKS = 80;
	public static final float DAMAGE = 160.0F;
	public static final float BLAST = 4.0F;
	/** How far below the surface the mine hangs. */
	public static final double DEPTH = 1.6;
	/** Chance that a foreign hand sets the mine off when it tries to take it out. */
	private static final float DEFUSE_FAIL = 0.25F;

	private @Nullable UUID owner;
	private int age;
	/** Ticks until it goes off after it was hit, or -1. */
	private int fuse = -1;

	public SeaMineEntity(EntityType<? extends SeaMineEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
		this.setNoGravity(true);
	}

	/** Lays a mine: it hangs {@link #DEPTH} below the surface at {@code sea} (or just above the bottom in shallow water). */
	public static @Nullable SeaMineEntity place(ServerLevel level, double x, double sea, double z, @Nullable UUID owner) {
		SeaMineEntity mine = de.militarymod.entity.ModEntities.SEA_MINE.create(level, net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
		if (mine == null) {
			return null;
		}
		double y = sea - DEPTH - 0.5;
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(y), Mth.floor(z));
		// in shallow water the mine hangs higher: it needs water around it
		while (y > level.getMinY() && !level.getFluidState(p).is(FluidTags.WATER) && y < sea - 0.3) {
			y += 0.5;
			p.setY(Mth.floor(y));
		}
		mine.setPos(x, y, z);
		mine.owner = owner;
		level.addFreshEntity(mine);
		level.playSound(null, x, sea, z, SoundEvents.PLAYER_SPLASH, SoundSource.NEUTRAL, 1.5F, 0.6F);
		level.playSound(null, x, sea, z, SoundEvents.CHAIN_PLACE, SoundSource.NEUTRAL, 2.0F, 0.7F);
		level.sendParticles(ParticleTypes.BUBBLE, x, y + 0.5, z, 20, 0.4, 0.4, 0.4, 0.05);
		return mine;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {}

	@Override
	public @Nullable UUID owner() {
		return owner;
	}

	@Override
	public @Nullable Team team() {
		return owner != null && this.level().getServer() != null ? Teams.ofPlayer(this.level().getServer(), owner) : null;
	}

	public boolean armed() {
		return age >= ARM_TICKS;
	}

	@Override
	public void tick() {
		super.tick();
		if (!(this.level() instanceof ServerLevel level)) {
			if (this.random.nextInt(40) == 0) {
				this.level().addParticle(ParticleTypes.BUBBLE, this.getX(), this.getY() + 0.6, this.getZ(), 0.0, 0.03, 0.0);
			}
			return;
		}
		age++;
		if (fuse >= 0) {
			if (--fuse <= 0) {
				blast(level, null);
			}
			return;
		}
		if (age >= ARM_TICKS && age % 4 == 0) {
			for (Entity e : level.getEntities(this, this.getBoundingBox().inflate(TRIGGER_RADIUS), this::triggersIt)) {
				blast(level, ShipPart.resolve(e));
				return;
			}
		}
	}

	private boolean triggersIt(Entity e) {
		if (!e.isAlive() || e == this || e.isSpectator()) {
			return false;
		}
		if (!(e instanceof ShipPart || e instanceof Boat || e instanceof ShipEntity || e instanceof SubmarineEntity || e instanceof AswBoatEntity)) {
			return false;
		}
		return !Sonar.friendlyTo(owner, team(), e);
	}

	/** The mine goes off, with a hit for the hull that touched it. */
	private void blast(ServerLevel level, @Nullable Entity victim) {
		if (this.isRemoved()) {
			return;
		}
		Vec3 at = this.getBoundingBox().getCenter();
		Entity ownerEntity = owner == null ? null : level.getEntity(owner);
		DamageSource source = level.damageSources().explosion(this, ownerEntity);
		if (victim != null) {
			Hits.clearPause(victim);
			victim.hurtServer(level, source, DAMAGE);
		}
		level.explode(this, at.x, at.y, at.z, BLAST, false, Level.ExplosionInteraction.NONE);
		level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, at.x, at.y, at.z, 100, 1.2, 1.2, 1.2, 0.3);
		level.sendParticles(ParticleTypes.SPLASH, at.x, at.y + 1.5, at.z, 160, 2.0, 0.8, 2.0, 0.8);
		level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 2.0, at.z, 30, 1.2, 1.2, 1.2, 0.12);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 4.0F, 0.5F);
		this.discard();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (this.isRemoved() || damage <= 0.0F) {
			return false;
		}
		// anything that hits it sets it off: a little later, so a chain of mines goes up one after the other
		if (fuse < 0) {
			fuse = 2 + this.random.nextInt(4);
		}
		return true;
	}

	@Override
	public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
		if (this.level().isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (!player.isSecondaryUseActive() || !player.getItemInHand(hand).isEmpty()) {
			return InteractionResult.PASS;
		}
		if (Sonar.friendlyTo(owner, team(), player) || owner == null) {
			ItemStack stack = new ItemStack(ModItems.SEA_MINE);
			if (!player.getInventory().add(stack)) {
				player.spawnAtLocation((ServerLevel) this.level(), stack);
			}
			player.sendOverlayMessage(Component.translatable("message.militarymod.mine_taken"));
			this.discard();
		} else if (this.random.nextFloat() < DEFUSE_FAIL) {
			fuse = 1;
		} else {
			player.sendOverlayMessage(Component.translatable("message.militarymod.mine_not_yours"));
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public boolean isPickable() {
		return true;
	}

	@Override
	public boolean isPushedByFluid() {
		return false;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 96 * 96;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		this.owner = input.read("Owner", net.minecraft.core.UUIDUtil.CODEC).orElse(null);
		this.age = input.getIntOr("Age", 0);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		if (owner != null) {
			output.store("Owner", net.minecraft.core.UUIDUtil.CODEC, owner);
		}
		output.putInt("Age", age);
	}
}
