package de.militarymod.block;

import de.militarymod.entity.FighterJetEntity;
import de.militarymod.entity.GunshipEntity;
import de.militarymod.entity.Guidance;
import de.militarymod.entity.SamMissile;
import de.militarymod.entity.Stealth;
import de.militarymod.network.ModNetworking;
import de.militarymod.team.Team;
import de.militarymod.team.Teams;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.Nullable;

/**
 * SAM site: a search radar finds aircraft, flying players and flying monsters, locks on for {@link #LOCK_TICKS}
 * (the crew of the target gets a radar warning) and then fires surface-to-air missiles, one at a time per target.
 * Target, ammunition and mode are synced so clients can turn the launcher.
 */
public class SamSiteBlockEntity extends BlockEntity {
	public static final int CAPACITY = 8;
	/** Horizontal radius of the search radar. */
	public static final int SEARCH_RANGE = 160;
	/** Targets are engaged inside this horizontal radius. */
	public static final int ENGAGE_RANGE = 144;
	/** Default: aircraft and flying players without the owner or a team mate aboard, and flying monsters. */
	public static final int MODE_FOREIGN = 0;
	public static final int MODE_MONSTERS = 1;
	/** Every aircraft and flying player, the owner's own included (for practice). */
	public static final int MODE_ALL = 2;
	public static final int MODE_OFF = 3;
	public static final int LOCK_TICKS = 30;
	private static final int RELOAD_TICKS = 50;

	private int ammo;
	private int mode = MODE_FOREIGN;
	private @Nullable UUID owner;
	/** Side of a site without a player owner (the batteries of world-generated bases): spares that team. */
	private @Nullable Team team;
	private int targetId = -1;
	private int lockTicks;
	private int cooldown;
	private int searchTimer;
	private int missileId = -1;

	// client-side aim, used by the renderer
	public float clientYaw;
	public float clientPitch = 10.0F;
	public float clientRadar;

	public SamSiteBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlocks.SAM_SITE_ENTITY, pos, state);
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

	public boolean active() {
		return ammo > 0 && mode != MODE_OFF;
	}

	public void setOwner(UUID owner) {
		this.owner = owner;
		this.setChanged();
	}

	/** Sets up the battery of a world-generated base: it fights for {@code team} and comes loaded. */
	public void setupBase(Team team, int missiles) {
		this.team = team;
		this.ammo = Math.min(missiles, CAPACITY);
		this.setChanged();
	}

	public boolean isOwner(Player player) {
		return owner == null || owner.equals(player.getUUID()) || player.getAbilities().instabuild;
	}

	public int load(int count) {
		int taken = Math.min(count, CAPACITY - ammo);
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
		mode = (mode + 1) % 4;
		setTarget(-1);
		sync();
	}

	/** Where the missiles leave the launcher. */
	public Vec3 launcher() {
		return Vec3.atBottomCenterOf(this.worldPosition).add(0, 1.3, 0);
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
			lockTicks = 0;
			sync();
		}
	}

	// ------------------------------------------------------------------ server logic

	public static void serverTick(Level level, BlockPos pos, BlockState state, SamSiteBlockEntity be) {
		if (!(level instanceof ServerLevel server)) {
			return;
		}
		if (be.cooldown > 0) {
			be.cooldown--;
		}
		if (!be.active()) {
			be.setTarget(-1);
			return;
		}
		Entity current = be.targetId >= 0 ? server.getEntity(be.targetId) : null;
		if (current != null && !be.valid(server, current)) {
			current = null;
		}
		if (current == null) {
			be.setTarget(-1);
			if (--be.searchTimer > 0) {
				return;
			}
			be.searchTimer = 10;
			current = be.findTarget(server);
			if (current == null) {
				return;
			}
			be.setTarget(current.getId());
			server.playSound(null, pos, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 1.5F, 0.6F);
		}
		be.lockTicks++;
		if (be.lockTicks % 20 == 1) {
			warnCrew(current, pos);
		}
		Entity missile = be.missileId >= 0 ? server.getEntity(be.missileId) : null;
		if (missile instanceof SamMissile sam && sam.isAlive() && sam.trackedTarget() == current.getId()) {
			return; // one missile at a time per target
		}
		be.missileId = -1;
		Vec3 site = be.launcher();
		double dx = current.getX() - site.x;
		double dz = current.getZ() - site.z;
		double engage = Stealth.detectionRange(current, ENGAGE_RANGE);
		if (be.lockTicks >= Stealth.lockTicks(current, LOCK_TICKS) && be.cooldown <= 0 && dx * dx + dz * dz <= engage * engage) {
			be.fire(server, current);
		}
	}

	/** Radar warning for whoever sits in (or is) the target. */
	private static void warnCrew(Entity target, BlockPos site) {
		List<ServerPlayer> crew = new ArrayList<>();
		if (target instanceof ServerPlayer p) {
			crew.add(p);
		}
		for (Entity e : target.getIndirectPassengers()) {
			if (e instanceof ServerPlayer p) {
				crew.add(p);
			}
		}
		for (ServerPlayer p : crew) {
			ServerPlayNetworking.send(p, new ModNetworking.SamLockPayload(site));
		}
	}

	private @Nullable Entity findTarget(ServerLevel level) {
		Vec3 c = launcher();
		AABB box = new AABB(c.x - SEARCH_RANGE, c.y + 3, c.z - SEARCH_RANGE, c.x + SEARCH_RANGE, c.y + 420, c.z + SEARCH_RANGE);
		List<Entity> found = level.getEntities((Entity) null, box, e -> valid(level, e));
		// aircraft and flying players first, then monsters; nearest first
		return found.stream().min(Comparator.<Entity>comparingInt(e -> isFlyingMonster(e) ? 1 : 0)
			.thenComparingDouble(e -> e.distanceToSqr(c))).orElse(null);
	}

	private boolean valid(ServerLevel level, Entity e) {
		if (!e.isAlive() || e.isRemoved()) {
			return false;
		}
		Vec3 site = launcher();
		Vec3 c = Guidance.center(e);
		double dx = c.x - site.x;
		double dz = c.z - site.z;
		double search = Stealth.detectionRange(e, SEARCH_RANGE);
		if (dx * dx + dz * dz > search * search || c.y < site.y + 4) {
			return false;
		}
		if (isAircraft(e)) {
			if (mode == MODE_MONSTERS || heightAboveGround(level, e) < 3.0 || mode == MODE_FOREIGN && friendly(level, e)) {
				return false;
			}
		} else if (e instanceof Player p) {
			if (mode == MODE_MONSTERS || !p.isFallFlying() || p.isCreative() || p.isSpectator() || p.getVehicle() != null
				|| mode == MODE_FOREIGN && friendly(level, p)) {
				return false;
			}
		} else if (!isFlyingMonster(e) || heightAboveGround(level, e) < 4.0) {
			return false;
		}
		return level.clip(new ClipContext(site, c, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty())).getType() == HitResult.Type.MISS;
	}

	public static boolean isAircraft(Entity e) {
		return e instanceof FighterJetEntity || e instanceof GunshipEntity;
	}

	public static boolean isFlyingMonster(Entity e) {
		return e instanceof Phantom || e instanceof Ghast || e instanceof Blaze || e instanceof Vex || e instanceof WitherBoss || e instanceof EnderDragon;
	}

	private static double heightAboveGround(ServerLevel level, Entity e) {
		return e.getY() - level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(e.getX()), Mth.floor(e.getZ()));
	}

	/** The owner or a team mate is flying it (or is it). */
	private boolean friendly(ServerLevel level, Entity e) {
		if (owner == null && team == null) {
			return false;
		}
		Player ownerPlayer = owner == null ? null : level.getPlayerByUUID(owner);
		Team ownerTeam = team != null ? team : Teams.ofPlayer(level.getServer(), owner);
		List<Entity> people = new ArrayList<>();
		people.add(e);
		e.getIndirectPassengers().forEach(people::add);
		for (Entity p : people) {
			if (p instanceof Player player && (player.getUUID().equals(owner) || ownerPlayer != null && player.isAlliedTo(ownerPlayer)
				|| Teams.isFriend(ownerTeam, player))) {
				return true;
			}
		}
		return false;
	}

	private void fire(ServerLevel level, Entity target) {
		Vec3 start = launcher();
		Vec3 to = Guidance.center(target).subtract(start);
		// the launcher is raised at least 30 degrees: the missile climbs out of the tube first
		double h = Math.max(1.0E-3, to.horizontalDistance());
		double elevation = Math.max(Math.toRadians(30.0), Math.atan2(to.y, h));
		Vec3 flat = new Vec3(to.x / h, 0, to.z / h);
		Vec3 dir = flat.scale(Math.cos(elevation)).add(0, Math.sin(elevation), 0);
		int tube = (CAPACITY - ammo) % 4;
		Vec3 side = new Vec3(-flat.z, 0, flat.x).scale(tube % 2 == 0 ? -0.15 : 0.15);
		start = start.add(side).add(0, tube / 2 * 0.2, 0).add(dir.scale(0.6));
		SamMissile missile = SamMissile.launch(level, start, dir, target, owner);
		level.addFreshEntity(missile);
		missileId = missile.getId();
		ammo--;
		cooldown = RELOAD_TICKS;
		sync();
		BlockPos p = this.worldPosition;
		level.playSound(null, p, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.BLOCKS, 4.0F, 0.6F);
		level.playSound(null, p, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 1.5F, 1.5F);
		Vec3 blast = start.subtract(dir.scale(1.5));
		level.sendParticles(ParticleTypes.CLOUD, blast.x, blast.y, blast.z, 25, 0.8, 0.3, 0.8, 0.08);
		level.sendParticles(ParticleTypes.FLAME, start.x, start.y, start.z, 8, 0.1, 0.1, 0.1, 0.05);
	}

	// ------------------------------------------------------------------ client aim

	/** Called by the renderer every frame: turn the launcher towards the synced target, otherwise scan. */
	public void clientAim(Level level, float partialTicks) {
		float time = level.getGameTime() + partialTicks;
		Entity t = targetId >= 0 ? level.getEntity(targetId) : null;
		if (t == null) {
			if (active()) {
				clientRadar = time * 6.0F;
				float sweep = Mth.sin(time / 40.0F) * 90.0F;
				clientYaw += Mth.wrapDegrees(sweep - clientYaw) * 0.03F;
			}
			clientPitch += (10.0F - clientPitch) * 0.05F;
			return;
		}
		Vec3 m = launcher();
		Vec3 p = t.getPosition(partialTicks).add(0, t.getBbHeight() * 0.5, 0).subtract(m);
		float yaw = (float) (Mth.atan2(p.x, p.z) * Mth.RAD_TO_DEG);
		float pitch = (float) Math.max(30.0, Mth.atan2(p.y, p.horizontalDistance()) * Mth.RAD_TO_DEG);
		clientYaw += Mth.wrapDegrees(yaw - clientYaw) * 0.12F;
		clientPitch += (pitch - clientPitch) * 0.12F;
		clientRadar += Mth.wrapDegrees(yaw - clientRadar) * 0.3F;
	}

	// ------------------------------------------------------------------ persistence + sync

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("Missiles", ammo);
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
		ammo = input.getIntOr("Missiles", 0);
		mode = input.getIntOr("Mode", MODE_FOREIGN);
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
