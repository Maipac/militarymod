package de.militarymod.block;

import de.militarymod.Hits;
import de.militarymod.ModDamageTypes;
import de.militarymod.team.Team;
import de.militarymod.team.TeamTower;
import de.militarymod.team.Teams;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Automatic sentry gun: finds hostile mobs (and, if set, foreign players) within {@link #RANGE} blocks,
 * turns towards them and fires 5.56 rounds. The current target is synced so clients can aim the gun.
 */
public class SentryTurretBlockEntity extends BlockEntity implements TeamTower {
	public static final int CAPACITY = 512;
	public static final double RANGE = 28.0;
	public static final int MODE_MONSTERS = 0;
	public static final int MODE_ALL = 1;
	public static final int MODE_OFF = 2;
	private static final int FIRE_INTERVAL = 4;
	/** Every round counts (see {@link Hits}), so this is 10 damage a second: an unarmoured player lasts two seconds. */
	private static final float DAMAGE = 2.0F;

	private int ammo;
	private int mode = MODE_MONSTERS;
	private @Nullable UUID owner;
	/** Fixed side: the guns of world-generated outposts, or a gun given a team with the team badge. Null follows the owner. */
	private @Nullable Team team;
	private int targetId = -1;
	private int cooldown;
	private int searchTimer;

	/** Client-side smoothed aim, used by the renderer. */
	public float clientYaw;
	public float clientPitch;
	public float clientYawO;
	public float clientPitchO;
	public int clientFlash;

	public SentryTurretBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlocks.SENTRY_TURRET_ENTITY, pos, state);
	}

	public int ammo() {
		return ammo;
	}

	public int mode() {
		return mode;
	}

	public int targetId() {
		return targetId;
	}

	@Override
	public @Nullable UUID owner() {
		return owner;
	}

	@Override
	public void setOwner(UUID owner) {
		this.owner = owner;
		this.setChanged();
	}

	@Override
	public @Nullable Team team() {
		return team;
	}

	@Override
	public void setTeam(@Nullable Team team) {
		this.team = team;
		this.setChanged();
	}

	@Override
	public boolean canBeTakenOver() {
		return true;
	}

	/** Sets up the gun of a world-generated outpost: it fights for {@code team}, shoots at everyone foreign and comes loaded. */
	public void setupOutpost(Team team, int rounds) {
		this.team = team;
		this.mode = MODE_ALL;
		this.ammo = Math.min(rounds, CAPACITY);
		this.setChanged();
	}

	/** The side this gun fights for: its own team if it has one, otherwise the team of its owner. */
	private @Nullable Team side(ServerLevel level) {
		return team != null ? team : Teams.ofPlayer(level.getServer(), owner);
	}

	public boolean isOwner(Player player) {
		return owner == null || owner.equals(player.getUUID()) || player.getAbilities().instabuild;
	}

	public int load(int rounds) {
		int taken = Math.min(rounds, CAPACITY - ammo);
		if (taken > 0) {
			ammo += taken;
			sync();
		}
		return taken;
	}

	public int unloadAll() {
		int n = ammo;
		ammo = 0;
		setTarget(-1);
		sync();
		return n;
	}

	public void cycleMode() {
		mode = (mode + 1) % 3;
		setTarget(-1);
		sync();
	}

	public Vec3 muzzle() {
		return Vec3.atBottomCenterOf(this.worldPosition).add(0, 1.05, 0);
	}

	private void sync() {
		this.setChanged();
		if (this.level != null) {
			this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	private void setTarget(int id) {
		if (id != targetId) {
			targetId = id;
			sync();
		}
	}

	// ------------------------------------------------------------------ server logic

	public static void serverTick(Level level, BlockPos pos, BlockState state, SentryTurretBlockEntity be) {
		if (!(level instanceof ServerLevel server)) {
			return;
		}
		if (be.cooldown > 0) {
			be.cooldown--;
		}
		if (be.mode == MODE_OFF || be.ammo <= 0) {
			be.setTarget(-1);
			return;
		}
		Entity current = be.targetId >= 0 ? server.getEntity(be.targetId) : null;
		if (current instanceof LivingEntity living && !be.valid(server, living)) {
			current = null;
		}
		if (current == null) {
			if (--be.searchTimer > 0) {
				be.setTarget(-1);
				return;
			}
			be.searchTimer = 10;
			current = be.findTarget(server);
			be.setTarget(current == null ? -1 : current.getId());
			if (current == null) {
				return;
			}
			// short delay to turn before the first burst
			be.cooldown = Math.max(be.cooldown, 6);
			server.playSound(null, pos, SoundEvents.DISPENSER_DISPENSE, SoundSource.BLOCKS, 0.6F, 1.8F);
		}
		if (be.cooldown <= 0) {
			be.fire(server, (LivingEntity) current);
		}
	}

	private @Nullable LivingEntity findTarget(ServerLevel level) {
		Vec3 m = muzzle();
		List<LivingEntity> candidates = level.getEntitiesOfClass(LivingEntity.class, new AABB(m, m).inflate(RANGE), e -> valid(level, e));
		return candidates.stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(m))).orElse(null);
	}

	private boolean valid(ServerLevel level, LivingEntity e) {
		if (!e.isAlive() || e.isInvisible() || e.distanceToSqr(muzzle()) > RANGE * RANGE) {
			return false;
		}
		boolean hostile = e instanceof Enemy;
		if (!hostile) {
			if (mode != MODE_ALL) {
				return false;
			}
			Team ownerTeam = side(level);
			if (e instanceof de.militarymod.entity.SoldierEntity soldier) {
				if (soldier.team() == null || soldier.team() == ownerTeam) {
					return false;
				}
			} else if (!(e instanceof Player p) || p.isCreative() || p.isSpectator() || p.getUUID().equals(sparedOwner())
				|| Teams.isFriend(ownerTeam, p)) {
				return false;
			}
		}
		return canSee(level, aimPoint(e));
	}

	private static Vec3 aimPoint(LivingEntity e) {
		return e.position().add(0, e.getBbHeight() * 0.6, 0);
	}

	private boolean canSee(ServerLevel level, Vec3 point) {
		Vec3 from = muzzle();
		return level.clip(new ClipContext(from, point, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty())).getType() == HitResult.Type.MISS
			&& !de.militarymod.entity.SmokeScreens.obscures(level, from, point);
	}

	private void fire(ServerLevel level, LivingEntity target) {
		cooldown = FIRE_INTERVAL;
		ammo--;
		this.setChanged();
		Vec3 from = muzzle();
		Vec3 aim = aimPoint(target).subtract(from);
		Vec3 dir = aim.normalize();
		double spread = Math.toRadians(1.2);
		dir = dir.add(level.getRandom().nextGaussian() * spread * 0.5, level.getRandom().nextGaussian() * spread * 0.5, level.getRandom().nextGaussian() * spread * 0.5).normalize();
		Vec3 end = from.add(dir.scale(aim.length() + 1.0));
		AABB hitBox = target.getBoundingBox().inflate(0.15);
		boolean hit = hitBox.clip(from, end).isPresent();
		if (hit) {
			// a gun of another team that shoots its own owner: nobody gets the credit
			Player shooter = owner == null || target.getUUID().equals(owner) ? null : level.getPlayerByUUID(owner);
			// the guns of an outpost have a team but no owner: their shots still count as bullets
			DamageSource source = shooter != null || team != null ? ModDamageTypes.bullet(level, shooter) : level.damageSources().generic();
			Hits.clearPause(target);
			target.hurtServer(level, source, DAMAGE);
			level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, target.getX(), target.getY(0.6), target.getZ(), 1, 0.1, 0.1, 0.1, 0.1);
		}
		Vec3 muzzleTip = from.add(dir.scale(0.9));
		level.sendParticles(ParticleTypes.SMOKE, muzzleTip.x, muzzleTip.y, muzzleTip.z, 1, 0.02, 0.02, 0.02, 0.01);
		level.sendParticles(ParticleTypes.FLAME, muzzleTip.x, muzzleTip.y, muzzleTip.z, 1, 0, 0, 0, 0);
		int steps = (int) Math.min(aim.length() / 2.5, 12);
		for (int i = 1; i <= steps; i++) {
			Vec3 p = from.add(dir.scale(i * 2.5));
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 1, 0, 0, 0, 0);
		}
		level.playSound(null, from.x, from.y, from.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.BLOCKS, 1.2F, 1.5F + level.getRandom().nextFloat() * 0.2F);
		level.playSound(null, from.x, from.y, from.z, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, 0.2F, 2.0F);
		if (ammo <= 0) {
			setTarget(-1);
			sync();
		}
	}

	// ------------------------------------------------------------------ client aim

	/** Called by the renderer every frame on the client: smoothly turn towards the synced target. */
	public void clientAim(Level level, float partialTicks) {
		clientYawO = clientYaw;
		clientPitchO = clientPitch;
		Entity t = targetId >= 0 ? level.getEntity(targetId) : null;
		if (t == null) {
			if (ammo > 0 && mode != MODE_OFF) {
				// idle: sweep slowly left and right
				float sweep = Mth.sin((level.getGameTime() + partialTicks) / 30.0F) * 70.0F;
				clientYaw = clientYaw + Mth.wrapDegrees(sweep - clientYaw) * 0.08F;
			}
			clientPitch = clientPitch * 0.92F;
			return;
		}
		Vec3 m = muzzle();
		Vec3 p = t.getPosition(partialTicks).add(0, t.getBbHeight() * 0.6, 0).subtract(m);
		float yaw = (float) (Mth.atan2(p.x, p.z) * Mth.RAD_TO_DEG);
		float pitch = (float) (Mth.atan2(p.y, p.horizontalDistance()) * Mth.RAD_TO_DEG);
		clientYaw = clientYaw + Mth.wrapDegrees(yaw - clientYaw) * 0.35F;
		clientPitch = clientPitch + (pitch - clientPitch) * 0.35F;
	}

	// ------------------------------------------------------------------ persistence + sync

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("Ammo", ammo);
		output.putInt("Mode", mode);
		output.putInt("Target", targetId);
		if (owner != null) {
			output.store("Owner", UUIDUtil.CODEC, owner);
		}
		if (team != null) {
			output.putString("Team", team.getSerializedName());
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		ammo = input.getIntOr("Ammo", 0);
		mode = input.getIntOr("Mode", MODE_MONSTERS);
		targetId = input.getIntOr("Target", -1);
		owner = input.read("Owner", UUIDUtil.CODEC).orElse(null);
		team = Team.byName(input.getStringOr("Team", ""));
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return this.saveCustomOnly(registries);
	}
}
