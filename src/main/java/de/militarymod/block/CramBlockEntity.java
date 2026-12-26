package de.militarymod.block;

import de.militarymod.Hits;
import de.militarymod.ModDamageTypes;
import de.militarymod.entity.AirTargeting;
import de.militarymod.entity.DroneEntity;
import de.militarymod.entity.ExplosiveProjectile;
import de.militarymod.entity.LongRangeMissile;
import de.militarymod.entity.MissileDefenses;
import de.militarymod.team.Team;
import de.militarymod.team.TeamTower;
import de.militarymod.team.Teams;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.Nullable;

/**
 * C-RAM: a rapid-fire gatling gun with its own tracking radar, the last line of defence against what the missile
 * batteries let through. It shoots at rockets, artillery and mortar shells that are about to come down on the zone
 * around it, at cruise missiles in their final approach, and at armed and reconnaissance drones (the owner's and the owner's
 * team's own are spared). A shot-down shell or drone bursts in the air. Ammunition (.50 BMG), mode and the current target are
 * synced so clients can turn the gun and spin the barrels.
 */
public class CramBlockEntity extends BlockEntity implements TeamTower {
	/** Rounds the magazine takes; one .50 BMG item is {@link #ROUNDS_PER_ITEM} rounds, like in the gunship's gatling. */
	public static final int CAPACITY = 1000;
	public static final int ROUNDS_PER_ITEM = 4;
	/** Threats closer than this are engaged. */
	public static final double RANGE = 80.0;
	/** Rockets and shells that would come down within this many blocks of the gun are shot at. */
	public static final double ZONE = 40.0;
	/** Rockets, shells, cruise missiles, armed and reconnaissance drones. */
	public static final int MODE_ALL = 0;
	/** The same without the drones. */
	public static final int MODE_PROJECTILES = 1;
	public static final int MODE_OFF = 2;
	/** Rounds fired per tick while it is on a target: 40 a second. */
	private static final int ROUNDS_PER_TICK = 2;
	/** Ticks the gun needs to turn onto a new target. */
	private static final int SLEW_TICKS = 3;
	/** The threats are looked up this often (ticks). */
	private static final int SEARCH_INTERVAL = 4;
	/** A cruise missile is tougher than a rocket: this many hits bring it down. */
	private static final int HITS_CRUISE_MISSILE = 3;

	private int ammo;
	private int mode = MODE_ALL;
	/** Whoever placed the gun; its and its team's drones and shots are not shot at. Null for guns without an owner. */
	private @Nullable UUID owner;
	/** Fixed side given with the team badge: the gun then spares that team's drones and shots instead of its owner's. Null follows the owner. */
	private @Nullable Team team;
	private int targetId = -1;
	private int cooldown;
	private int searchTimer;
	/** Hits taken by a threat that survives its first one (entity id). Never saved. */
	private final Map<Integer, Integer> hits = new HashMap<>();

	/** Client-side smoothed aim and barrel rotation, used by the renderer. */
	public float clientYaw;
	public float clientPitch = 20.0F;
	public float clientSpin;
	private float clientSpinSpeed;
	private float clientTime = -1.0F;

	public CramBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlocks.CRAM_ENTITY, pos, state);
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
	public @Nullable Team team() {
		return team;
	}

	@Override
	public void setTeam(@Nullable Team team) {
		this.team = team;
		this.setChanged();
	}

	@Override
	public void setOwner(UUID owner) {
		this.owner = owner;
		this.setChanged();
	}

	public boolean isOwner(Player player) {
		return owner == null || owner.equals(player.getUUID()) || player.getAbilities().instabuild;
	}

	/** Loads up to {@code items} .50 BMG items, returns how many were taken. */
	public int load(int items) {
		int taken = Math.min(items, (CAPACITY - ammo) / ROUNDS_PER_ITEM);
		if (taken > 0) {
			ammo += taken * ROUNDS_PER_ITEM;
			sync();
		}
		return taken;
	}

	/** Empties the magazine and returns the number of .50 BMG items that make up what was in it. */
	public int unloadAll() {
		int items = ammo / ROUNDS_PER_ITEM;
		ammo = 0;
		setTarget(-1);
		sync();
		return items;
	}

	public void cycleMode() {
		mode = (mode + 1) % 3;
		setTarget(-1);
		sync();
	}

	/** The trunnions of the gun: the pivot of its aim. */
	public Vec3 pivot() {
		return Vec3.atBottomCenterOf(this.worldPosition).add(0, 1.0, 0);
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

	public static void serverTick(Level level, BlockPos pos, BlockState state, CramBlockEntity be) {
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
		if (current != null && !be.stillThreat(server, current)) {
			be.hits.remove(current.getId());
			current = null;
		}
		if (current == null && be.targetId >= 0) {
			// the target is gone: look for the next one on this very tick
			be.setTarget(-1);
			be.searchTimer = 0;
		}
		if (--be.searchTimer <= 0) {
			be.searchTimer = SEARCH_INTERVAL;
			Entity best = be.findThreat(server, current);
			if (best != current) {
				current = best;
				be.setTarget(best == null ? -1 : best.getId());
				if (best != null) {
					// the gun turns onto the new target first
					be.cooldown = Math.max(be.cooldown, SLEW_TICKS);
					server.playSound(null, pos, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 1.2F, 2.0F);
				}
			}
		}
		if (current != null && be.cooldown <= 0) {
			be.fire(server, current);
		}
		if (server.getGameTime() % 100 == 0) {
			be.hits.keySet().removeIf(id -> {
				Entity e = server.getEntity(id);
				return e == null || !e.isAlive();
			});
		}
	}

	private @Nullable Entity findThreat(ServerLevel level, @Nullable Entity keep) {
		Vec3 center = pivot();
		return MissileDefenses.pickClose(level, center, RANGE, ZONE, mode == MODE_ALL, keep, e -> canSee(level, e.getBoundingBox().getCenter()),
			p -> friendlyShot(level, p), d -> AirTargeting.friendlyDrone(level, sparedOwner(), team, List.of(), d));
	}

	/** Alive, still in range and not behind a hill. */
	private boolean stillThreat(ServerLevel level, Entity e) {
		if (!e.isAlive() || e.isRemoved() || e.position().distanceToSqr(pivot()) > (RANGE + 8.0) * (RANGE + 8.0)) {
			return false;
		}
		if (e instanceof DroneEntity drone && (mode != MODE_ALL || !drone.piloted())) {
			return false;
		}
		return canSee(level, e.getBoundingBox().getCenter());
	}

	private boolean canSee(ServerLevel level, Vec3 point) {
		Vec3 from = pivot().add(0, 0.1, 0);
		return level.clip(new ClipContext(from, point, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty())).getType() == HitResult.Type.MISS;
	}

	/** Shot by the owner (while the gun follows him) or by somebody on the gun's side: it is not a threat. */
	private boolean friendlyShot(ServerLevel level, ExplosiveProjectile p) {
		Entity shooter = p.getOwner();
		if (shooter == null) {
			return false;
		}
		return shooter.getUUID().equals(sparedOwner()) || Teams.isFriend(team != null ? team : Teams.ofPlayer(level.getServer(), owner), shooter);
	}

	private void fire(ServerLevel level, Entity target) {
		int rounds = Math.min(ROUNDS_PER_TICK, ammo);
		ammo -= rounds;
		this.setChanged();
		Vec3 from = pivot();
		Vec3 aim = target.getBoundingBox().getCenter();
		Vec3 to = aim.subtract(from);
		double distance = to.length();
		Vec3 dir = to.scale(1.0 / Math.max(distance, 1.0E-3));
		double chance = Mth.clamp(0.55 - distance / 180.0, 0.18, 0.5);
		int landed = 0;
		for (int i = 0; i < rounds; i++) {
			if (level.getRandom().nextDouble() < chance) {
				landed++;
			}
		}
		Vec3 tip = from.add(dir.scale(1.1));
		long time = level.getGameTime();
		level.sendParticles(ParticleTypes.FLAME, tip.x, tip.y, tip.z, 1, 0.03, 0.03, 0.03, 0.0);
		if (time % 2 == 0) {
			// a tracer line towards the target
			int steps = (int) Math.min(distance / 5.0, 14.0);
			for (int i = 1; i <= steps; i++) {
				Vec3 p = from.add(dir.scale(i * 5.0));
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 1, 0, 0, 0, 0);
			}
			level.sendParticles(ParticleTypes.SMOKE, tip.x, tip.y, tip.z, 1, 0.04, 0.04, 0.04, 0.01);
			level.playSound(null, tip.x, tip.y, tip.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.BLOCKS, 2.0F, 1.7F + level.getRandom().nextFloat() * 0.3F);
		}
		if (time % 4 == 0) {
			level.playSound(null, tip.x, tip.y, tip.z, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, 0.35F, 2.0F);
		}
		if (landed > 0) {
			int taken = hits.merge(target.getId(), landed, Integer::sum);
			if (taken >= hitsNeeded(target)) {
				hits.remove(target.getId());
				shootDown(level, target);
				setTarget(-1);
				// the next threat is picked on the very next tick
				searchTimer = 0;
			}
		}
		if (ammo <= 0) {
			setTarget(-1);
			sync();
		}
	}

	private static int hitsNeeded(Entity target) {
		return target instanceof LongRangeMissile ? HITS_CRUISE_MISSILE : 1;
	}

	/** The threat bursts in the air: no warhead goes off, except in a drone that carries one. */
	private void shootDown(ServerLevel level, Entity target) {
		Vec3 p = target.getBoundingBox().getCenter();
		if (target instanceof LongRangeMissile missile) {
			missile.intercept(level);
		} else if (target instanceof DroneEntity) {
			level.sendParticles(ParticleTypes.EXPLOSION, true, true, p.x, p.y, p.z, 2, 0.4, 0.4, 0.4, 0);
			Player shooter = owner == null ? null : level.getPlayerByUUID(owner);
			Hits.clearPause(target);
			target.hurtServer(level, ModDamageTypes.bullet(level, shooter), 100.0F);
		} else {
			level.sendParticles(ParticleTypes.EXPLOSION, true, true, p.x, p.y, p.z, 3, 0.5, 0.5, 0.5, 0);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, true, true, p.x, p.y, p.z, 8, 0.6, 0.6, 0.6, 0.02);
			level.playSound(null, p.x, p.y, p.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 4.0F, 1.3F);
			target.discard();
		}
	}

	// ------------------------------------------------------------------ client aim

	/** Called by the renderer every frame on the client: smoothly turn towards the synced target and spin up the barrels. */
	public void clientAim(Level level, float partialTicks) {
		float time = level.getGameTime() + partialTicks;
		float dt = clientTime < 0.0F ? 0.0F : Mth.clamp(time - clientTime, 0.0F, 5.0F);
		clientTime = time;
		Entity t = targetId >= 0 ? level.getEntity(targetId) : null;
		boolean firing = t != null && ammo > 0;
		// the barrel cluster spins up to 45 degrees a tick and runs down after the burst
		clientSpinSpeed = firing ? Math.min(45.0F, clientSpinSpeed + 8.0F * dt) : clientSpinSpeed * (float) Math.pow(0.9, dt);
		clientSpin = (clientSpin + clientSpinSpeed * dt) % 360.0F;
		if (t == null) {
			if (ammo > 0 && mode != MODE_OFF) {
				// idle: sweep slowly left and right
				float sweep = Mth.sin(time / 45.0F) * 80.0F;
				clientYaw += Mth.wrapDegrees(sweep - clientYaw) * 0.05F;
			}
			clientPitch += (20.0F - clientPitch) * 0.05F;
			return;
		}
		Vec3 p = t.getPosition(partialTicks).add(0, t.getBbHeight() * 0.5, 0).subtract(pivot());
		float yaw = (float) (Mth.atan2(p.x, p.z) * Mth.RAD_TO_DEG);
		float pitch = (float) (Mth.atan2(p.y, p.horizontalDistance()) * Mth.RAD_TO_DEG);
		clientYaw += Mth.wrapDegrees(yaw - clientYaw) * 0.5F;
		clientPitch += (pitch - clientPitch) * 0.5F;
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
		mode = input.getIntOr("Mode", MODE_ALL);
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
