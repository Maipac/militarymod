package de.militarymod.block;

import de.militarymod.entity.AirTargeting;
import de.militarymod.entity.ExplosiveProjectile;
import de.militarymod.entity.InterceptorMissile;
import de.militarymod.entity.LongRangeMissile;
import de.militarymod.entity.MissileDefenses;
import de.militarymod.entity.ModEntities;
import de.militarymod.team.Team;
import de.militarymod.team.TeamTower;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Air defense battery: watches the sky and fires interceptors at incoming long-range missiles whose impact
 * point lies inside the protected zone, at artillery rockets coming down nearby, and at armed drones that are
 * flown at it (the owner's and the owner's team's own drones are spared).
 */
public class AirDefenseBlockEntity extends BlockEntity implements TeamTower {
	public static final int CAPACITY = 16;
	/** Missiles aimed inside this horizontal radius are engaged. */
	public static final int PROTECTED_RADIUS = 100;
	private static final int SEARCH_RADIUS = 220;
	/** Air-launched cruise missiles fly low and are picked up later. */
	private static final int DIRECT_RADIUS = 160;
	private static final int ARTILLERY_RADIUS = 64;
	private static final int RIPPLE_TICKS = 5;

	private int ammo;
	private int cooldown;
	/** Whoever placed the battery; its drones are not shot at. Null for batteries without an owner (world generation, old saves). */
	private @Nullable UUID owner;
	/** Fixed side given with the team badge: the battery then spares that team's drones instead of its owner's. Null follows the owner. */
	private @Nullable Team team;
	/** Interceptors already sent at each threat (entity id). */
	private final Map<Integer, Integer> engaged = new HashMap<>();

	public AirDefenseBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlocks.AIR_DEFENSE_ENTITY, pos, state);
	}

	public int ammo() {
		return ammo;
	}

	@Override
	public void setOwner(@Nullable UUID owner) {
		this.owner = owner;
		this.setChanged();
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

	/** Adds up to {@code count} interceptors, returns how many were taken. */
	public int load(int count) {
		int taken = Math.min(count, CAPACITY - ammo);
		if (taken > 0) {
			ammo += taken;
			this.setChanged();
		}
		return taken;
	}

	public int unloadAll() {
		int n = ammo;
		ammo = 0;
		this.setChanged();
		return n;
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, AirDefenseBlockEntity be) {
		if (!(level instanceof ServerLevel server)) {
			return;
		}
		if (be.cooldown > 0) {
			be.cooldown--;
			return;
		}
		if (be.ammo <= 0 || server.getGameTime() % 2 != 0) {
			return;
		}
		Vec3 center = Vec3.atCenterOf(pos);
		be.engaged.keySet().removeIf(id -> {
			Entity e = server.getEntity(id);
			return e == null || !e.isAlive();
		});

		// iterate by entity type: much cheaper than scanning a huge box of chunk sections
		Entity threat = null;
		List<? extends LongRangeMissile> missiles = server.getEntities(ModEntities.LONG_RANGE_MISSILE, m -> (m.phase() == LongRangeMissile.DESCENT
				&& horizontalDistance(m.position(), center) < SEARCH_RADIUS
				|| m.phase() == LongRangeMissile.DIRECT && m.tickCount > 10 && horizontalDistance(m.position(), center) < DIRECT_RADIUS)
			&& horizontalDistance(m.target(), center) < PROTECTED_RADIUS
			&& be.engaged.getOrDefault(m.getId(), 0) < m.missileType().interceptorsPerThreat());
		if (!missiles.isEmpty()) {
			// the one that hits first
			threat = missiles.stream().min(Comparator.comparingDouble(AirDefenseBlockEntity::ticksToImpact)).orElse(null);
		} else {
			List<? extends ExplosiveProjectile> rockets = server.getEntities(ModEntities.ARTILLERY_ROCKET, p -> p.getDeltaMovement().y < -0.2
				&& p.getY() > center.y + 12 && horizontalDistance(p.position(), center) < ARTILLERY_RADIUS
				&& be.engaged.getOrDefault(p.getId(), 0) < 1);
			threat = rockets.stream().min(Comparator.comparingDouble(Entity::getY)).orElse(null);
		}
		if (threat == null) {
			// nothing is coming down: an armed drone that is flown at the battery
			threat = MissileDefenses.pickDrone(server, center, be.engaged, d -> AirTargeting.friendlyDrone(server, be.sparedOwner(), be.team, List.of(), d));
		}
		if (threat == null) {
			return;
		}
		be.fire(server, pos, threat);
	}

	private void fire(ServerLevel level, BlockPos pos, Entity threat) {
		// alternate between the launch tubes for a ripple salvo
		int tube = (CAPACITY - ammo) % 4;
		double ox = 0.25 + (tube % 2) * 0.25;
		double oz = 0.2 + (tube / 2) * 0.25;
		Vec3 start = new Vec3(pos.getX() + ox + 0.125, pos.getY() + 1.1, pos.getZ() + oz + 0.1);
		level.addFreshEntity(InterceptorMissile.launch(level, start, threat));
		ammo--;
		cooldown = RIPPLE_TICKS;
		engaged.merge(threat.getId(), 1, Integer::sum);
		this.setChanged();
		level.playSound(null, pos, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.BLOCKS, 3.0F, 1.2F);
		level.sendParticles(ParticleTypes.CLOUD, start.x, start.y, start.z, 10, 0.3, 0.1, 0.3, 0.05);
		level.sendParticles(ParticleTypes.FLAME, start.x, start.y, start.z, 6, 0.1, 0.1, 0.1, 0.05);
	}

	private static double ticksToImpact(LongRangeMissile m) {
		if (m.phase() == LongRangeMissile.DIRECT) {
			return horizontalDistance(m.position(), m.target()) / LongRangeMissile.DIRECT_SPEED;
		}
		return (m.getY() - m.target().y) / 3.0;
	}

	private static double horizontalDistance(Vec3 a, Vec3 b) {
		double dx = a.x - b.x;
		double dz = a.z - b.z;
		return Math.sqrt(dx * dx + dz * dz);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("Interceptors", ammo);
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
		ammo = input.getIntOr("Interceptors", 0);
		owner = input.read("Owner", UUIDUtil.CODEC).orElse(null);
		team = Team.byName(input.getStringOr("Team", ""));
	}
}
