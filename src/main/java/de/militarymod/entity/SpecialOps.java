package de.militarymod.entity;

import de.militarymod.Hits;
import de.militarymod.ModDamageTypes;
import de.militarymod.repair.Damage;
import de.militarymod.team.Team;
import de.militarymod.team.Teams;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * What the special forces can do on top of an ordinary soldier: the grenade launcher of the commando, the breacher's
 * flashbangs and breaching charges, the heavy's armour, the railgun, and how they take an objective and hold it.
 */
public final class SpecialOps {
	/** How far around an objective the squad looks for hidden defenders before it reports the place secured. */
	private static final double CLEAR_RADIUS = 32.0;
	/** Blocks harder than this withstand the breaching charge (obsidian, ender chests and the like). */
	private static final float BREACH_HARDNESS = 6.0F;

	/** Cooldowns and bookkeeping of one soldier; not saved. */
	static final class State {
		int ability = 15;
		int stuckCheck;
		int breachCooldown;
		Vec3 stuckAt = Vec3.ZERO;
		@Nullable LivingEntity hidden;
		int hiddenCheck;
	}

	/** Owner and objective to the game time of the last "secured" report, so that a squad reports once. */
	private static final Map<String, Long> REPORTS = new HashMap<>();

	private SpecialOps() {}

	public static boolean isVehicle(Entity e) {
		return e instanceof Mob && !(e instanceof SoldierEntity) && !(e instanceof Enemy) && Teams.of(e) != null;
	}

	/** Is somebody of the team (or the soldier itself) or a civilian within {@code radius} of the point? Then no explosives there. */
	private static boolean friendNear(SoldierEntity soldier, ServerLevel level, Vec3 at, double radius) {
		return !level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(at, radius * 2, radius * 2, radius * 2),
			e -> e.isAlive() && (e == soldier || e instanceof CivilianEntity || Teams.isFriend(soldier.team(), e)) && e.position().distanceToSqr(at) < radius * radius).isEmpty();
	}

	private static int foesNear(SoldierEntity soldier, ServerLevel level, Vec3 at, double radius) {
		return level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(at, radius * 2, radius * 2, radius * 2),
			e -> soldier.validTarget(e) && e.position().distanceToSqr(at) < radius * radius).size();
	}

	// ------------------------------------------------------------------ grenades

	/** Uses the grenade launcher or a flashbang when it is worth it. Called every tick. */
	static void abilities(SoldierEntity soldier, ServerLevel level, @Nullable LivingEntity target, boolean seen) {
		State state = soldier.special;
		if (state.ability > 0) {
			state.ability--;
			return;
		}
		if (target == null || !seen) {
			return;
		}
		SoldierEntity.Role role = soldier.role();
		double dist = soldier.distanceTo(target);
		if (role == SoldierEntity.Role.COMMANDO) {
			state.ability = 10;
			if (dist >= 9 && dist <= 34 && (isVehicle(target) || foesNear(soldier, level, target.position(), 5.0) >= 2)
					&& !friendNear(soldier, level, target.position(), 7.0)) {
				LaunchedGrenadeEntity grenade = new LaunchedGrenadeEntity(level, soldier);
				lob(level, soldier, grenade, target.position().add(0, 0.3, 0), 1.3, grenade.getGravity());
				level.playSound(null, soldier.getX(), soldier.getY(), soldier.getZ(), SoundEvents.PISTON_EXTEND, SoundSource.NEUTRAL, 1.0F, 1.8F);
				state.ability = 260 + soldier.getRandom().nextInt(110);
			}
		} else if (role == SoldierEntity.Role.BREACHER) {
			state.ability = 10;
			boolean storming = soldier.order() == SoldierEntity.Order.ASSAULT;
			// a flashbang spares the thrower and their team, so friends standing close are no reason to hold it back
			if (dist >= 4 && dist <= 20 && (storming || foesNear(soldier, level, target.position(), 6.0) >= 2)) {
				FlashbangEntity bang = new FlashbangEntity(level, soldier);
				lob(level, soldier, bang, target.position().add(0, 0.5, 0), 0.9, bang.getGravity());
				level.playSound(null, soldier.getX(), soldier.getY(), soldier.getZ(), SoundEvents.TRIPWIRE_CLICK_ON, SoundSource.NEUTRAL, 1.0F, 1.5F);
				state.ability = 340 + soldier.getRandom().nextInt(110);
			}
		}
	}

	/** Throws the projectile so that it comes down about at {@code to} (air drag is too small to matter at these distances). */
	private static void lob(ServerLevel level, SoldierEntity soldier, GrenadeEntity grenade, Vec3 to, double speed, double gravity) {
		Vec3 from = soldier.getEyePosition();
		grenade.setPos(from.x, from.y - 0.1, from.z);
		Vec3 d = to.subtract(from);
		double time = Math.max(3.0, d.horizontalDistance() / speed);
		grenade.setDeltaMovement(d.x / time, d.y / time + gravity * time * 0.5, d.z / time);
		level.addFreshEntity(grenade);
	}

	// ------------------------------------------------------------------ armour

	/** What is left of a hit after the body armour and, for the breacher, the shield. */
	static float armored(SoldierEntity soldier, ServerLevel level, DamageSource source, float damage) {
		float left = damage * soldier.role().armor;
		Vec3 from = source.getSourcePosition();
		if (soldier.role() == SoldierEntity.Role.BREACHER && from != null && !soldier.isStunned()) {
			Vec3 to = from.subtract(soldier.position()).multiply(1, 0, 1);
			Vec3 facing = Vec3.directionFromRotation(0.0F, soldier.getYHeadRot());
			if (to.lengthSqr() > 0.01 && to.normalize().dot(facing) > 0.35) { // within about 70 degrees of where they look
				level.playSound(null, soldier.getX(), soldier.getY(), soldier.getZ(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.NEUTRAL, 0.8F, 1.2F);
				level.sendParticles(ParticleTypes.CRIT, soldier.getX() + facing.x * 0.5, soldier.getY(0.6), soldier.getZ() + facing.z * 0.5,
					4, 0.15, 0.3, 0.15, 0.1);
				left *= 0.25F;
			}
		}
		return left;
	}

	// ------------------------------------------------------------------ breaching

	/**
	 * Keeps an assault going: a breacher who has not moved for a while blows a hole through whatever is in front of them on
	 * the way to {@code goal}, if mobs may change the world.
	 */
	static void pushThrough(SoldierEntity soldier, ServerLevel level, BlockPos goal) {
		State state = soldier.special;
		if (state.breachCooldown > 0) {
			state.breachCooldown--;
		}
		if (soldier.role() != SoldierEntity.Role.BREACHER || ++state.stuckCheck < 30) {
			return;
		}
		state.stuckCheck = 0;
		boolean stuck = soldier.position().distanceToSqr(state.stuckAt) < 1.5;
		state.stuckAt = soldier.position();
		if (!stuck || state.breachCooldown > 0 || !level.getGameRules().get(GameRules.MOB_GRIEFING)) {
			return;
		}
		double dx = goal.getX() + 0.5 - soldier.getX();
		double dz = goal.getZ() + 0.5 - soldier.getZ();
		Direction alongX = dx > 0 ? Direction.EAST : Direction.WEST;
		Direction alongZ = dz > 0 ? Direction.SOUTH : Direction.NORTH;
		boolean xFirst = Math.abs(dx) > Math.abs(dz);
		if (breach(soldier, level, xFirst ? alongX : alongZ) || breach(soldier, level, xFirst ? alongZ : alongX)) {
			state.breachCooldown = 60;
		}
	}

	private static boolean breach(SoldierEntity soldier, ServerLevel level, Direction direction) {
		BlockPos feet = soldier.blockPosition();
		// a single step with room above is no obstacle: only a wall or a door at head height is
		BlockPos head = feet.above().relative(direction);
		if (!breachable(level, head) && !breachable(level, head.relative(direction))) {
			return false;
		}
		boolean broke = false;
		for (int depth = 1; depth <= 2; depth++) {
			for (int up = 0; up <= 1; up++) {
				BlockPos pos = feet.relative(direction, depth).above(up);
				if (breachable(level, pos)) {
					broke |= Damage.call(() -> level.destroyBlock(pos, false, soldier));
				}
			}
		}
		if (broke) {
			BlockPos at = feet.above().relative(direction);
			level.sendParticles(ParticleTypes.EXPLOSION, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 3, 0.4, 0.4, 0.4, 0.0);
			level.playSound(null, at, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 1.6F, 1.3F);
		}
		return broke;
	}

	private static boolean breachable(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (state.isAir() || state.hasBlockEntity() || !state.getFluidState().isEmpty() || state.getCollisionShape(level, pos).isEmpty()) {
			return false;
		}
		float hardness = state.getDestroySpeed(level, pos);
		return hardness >= 0 && hardness <= BREACH_HARDNESS;
	}

	// ------------------------------------------------------------------ taking and holding

	/** A defender of another team (not a monster) still around the objective, whether or not it can be seen from here. */
	static @Nullable LivingEntity nearestHidden(SoldierEntity soldier, ServerLevel level, BlockPos objective) {
		State state = soldier.special;
		if (state.hidden != null && (!state.hidden.isAlive() || !soldier.validTarget(state.hidden))) {
			state.hidden = null;
			state.hiddenCheck = 0;
		}
		if (--state.hiddenCheck > 0) {
			return state.hidden;
		}
		state.hiddenCheck = 20;
		Vec3 centre = Vec3.atBottomCenterOf(objective);
		state.hidden = level.getEntitiesOfClass(LivingEntity.class, new AABB(objective).inflate(CLEAR_RADIUS, 24.0, CLEAR_RADIUS),
				e -> !(e instanceof Enemy) && soldier.validTarget(e) && e.position().subtract(centre).horizontalDistance() <= CLEAR_RADIUS)
			.stream().min(Comparator.comparingDouble(soldier::distanceToSqr)).orElse(null);
		return state.hidden;
	}

	/** A free spot of its own around the post, preferably with some cover next to it. */
	static BlockPos holdingSpot(SoldierEntity soldier, BlockPos post) {
		// while the world is being generated blocks must not be asked from the worker thread (it would wait for itself)
		if (!(soldier.level() instanceof ServerLevel level) || !level.getServer().isSameThread() || !level.isLoaded(post)) {
			return post;
		}
		BlockPos best = post;
		int bestScore = -1;
		for (int tries = 0; tries < 16; tries++) {
			double angle = soldier.getRandom().nextDouble() * Math.PI * 2.0;
			double r = 3.0 + soldier.getRandom().nextDouble() * 5.0;
			int x = Mth.floor(post.getX() + 0.5 + Math.cos(angle) * r);
			int z = Mth.floor(post.getZ() + 0.5 + Math.sin(angle) * r);
			for (int up = 3; up >= -3; up--) {
				BlockPos p = new BlockPos(x, post.getY() + up, z);
				if (!standable(level, p)) {
					continue;
				}
				int score = 0;
				for (Direction side : Direction.Plane.HORIZONTAL) {
					BlockPos next = p.relative(side);
					if (!level.getBlockState(next).getCollisionShape(level, next).isEmpty()) {
						score = 2; // something to crouch behind
						break;
					}
				}
				score -= Math.abs(up) > 1 ? 1 : 0;
				if (score > bestScore) {
					bestScore = score;
					best = p;
				}
				break;
			}
		}
		return best;
	}

	public static boolean standable(ServerLevel level, BlockPos p) {
		BlockPos below = p.below();
		return !level.getBlockState(below).getCollisionShape(level, below).isEmpty()
			&& level.getBlockState(p).getCollisionShape(level, p).isEmpty()
			&& level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()
			&& level.getBlockState(p).getFluidState().isEmpty();
	}

	/** Tells the commander, once per squad and objective, that the place is theirs. */
	static void reportSecured(SoldierEntity soldier, ServerLevel level, BlockPos objective) {
		if (!(soldier.ownerPlayer() instanceof ServerPlayer owner)) {
			return;
		}
		String key = owner.getUUID() + "/" + (objective.getX() >> 3) + "/" + (objective.getZ() >> 3);
		long now = level.getGameTime();
		Long last = REPORTS.put(key, now);
		if (last != null && now >= last && now - last < 1200) {
			return;
		}
		owner.sendSystemMessage(Component.translatable("message.militarymod.objective_secured", objective.getX(), objective.getY(), objective.getZ())
			.withStyle(ChatFormatting.GREEN));
		level.playSound(null, owner.getX(), owner.getY(), owner.getZ(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 1.0F, 1.2F);
	}

	public static void clear() {
		REPORTS.clear();
	}

	/** Elite soldiers of the player within {@code radius} of the post: they can hold a command post on their own. */
	public static int eliteAround(ServerLevel level, UUID owner, BlockPos post, double radius) {
		return level.getEntitiesOfClass(SoldierEntity.class, new AABB(post).inflate(radius, 8.0, radius),
			s -> s.isAlive() && s.role().elite && owner.equals(s.owner())
				&& s.position().subtract(Vec3.atBottomCenterOf(post)).horizontalDistance() <= radius).size();
	}

	// ------------------------------------------------------------------ railgun

	/** The soldier's shot: holds fire if a friend stands in the line. */
	static void fireRailgun(SoldierEntity soldier, ServerLevel level, Vec3 dir, float damage) {
		Vec3 from = soldier.getEyePosition().add(dir.scale(0.8)).add(0, -0.25, 0);
		double range = soldier.role().range + 8.0;
		Team team = soldier.team();
		Vec3 end = rayEnd(level, soldier, from, dir, range);
		for (Entity e : onLine(level, soldier, from, end)) {
			if (Teams.isFriend(team, e) || e instanceof CivilianEntity) {
				return;
			}
		}
		railShot(level, soldier, from, dir, range, damage, e -> e instanceof LivingEntity living && soldier.validTarget(living)
			|| !(e instanceof LivingEntity) && Teams.isFoe(team, e));
	}

	private static Vec3 rayEnd(ServerLevel level, Entity shooter, Vec3 from, Vec3 dir, double range) {
		Vec3 to = from.add(dir.scale(range));
		HitResult block = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shooter));
		return block.getType() == HitResult.Type.MISS ? to : block.getLocation();
	}

	/** Everything that stands in the line, ships counted once. */
	private static Set<Entity> onLine(ServerLevel level, Entity shooter, Vec3 from, Vec3 to) {
		Set<Entity> hit = new HashSet<>();
		List<Entity> near = level.getEntities(shooter, new AABB(from, to).inflate(1.0),
			e -> e.isAlive() && e.isPickable() && !e.isSpectator() && e.getRootVehicle() != shooter.getRootVehicle());
		for (Entity e : near) {
			if (e.getBoundingBox().inflate(0.25).clip(from, to).isPresent()) {
				hit.add(ShipPart.resolve(e));
			}
		}
		return hit;
	}

	/**
	 * A railgun shot from {@code from} along {@code dir}: it goes through everyone in its way up to the first solid block.
	 * Vehicles take double damage.
	 */
	public static void railShot(ServerLevel level, LivingEntity shooter, Vec3 from, Vec3 dir, double range, float damage, Predicate<Entity> hits) {
		Vec3 end = rayEnd(level, shooter, from, dir, range);
		for (Entity e : onLine(level, shooter, from, end)) {
			if (!hits.test(e)) {
				continue;
			}
			boolean armour = !(e instanceof LivingEntity) || isVehicle(e) || e instanceof Mob m && m.getMaxHealth() > 100.0F && !(e instanceof Enemy);
			Hits.clearPause(e);
			e.hurtServer(level, ModDamageTypes.cannon(level, shooter), armour ? damage * 2.0F : damage);
			level.sendParticles(ParticleTypes.CRIT, e.getX(), e.getY(0.6), e.getZ(), 8, 0.2, 0.3, 0.2, 0.2);
		}
		double length = from.distanceTo(end);
		for (double d = 1.0; d < length; d += 1.0) {
			Vec3 p = from.add(dir.scale(d));
			level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 1, 0.0, 0.0, 0.0, 0.0);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 1, 0.12, 0.12, 0.12, 0.05);
		}
		level.sendParticles(ParticleTypes.EXPLOSION, end.x, end.y, end.z, 1, 0.0, 0.0, 0.0, 0.0);
		level.playSound(null, from.x, from.y, from.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 1.6F, 1.7F);
		level.playSound(null, from.x, from.y, from.z, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.PLAYERS, 2.0F, 0.6F);
	}
}
