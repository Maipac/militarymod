package de.militarymod.block;

import de.militarymod.Hits;
import de.militarymod.repair.Damage;
import de.militarymod.team.Team;
import de.militarymod.team.Teams;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Pressure mine. One kind for everybody: it goes off under people (players, soldiers, monsters, animals of some size)
 * and under ground vehicles. The mine carries the colour of the team of whoever laid it, and that team (and its
 * vehicles) can walk over it safely. Sneak + empty hand defuses it; foes of the mine's team may set it off doing so.
 */
public class LandmineBlock extends Block {
	/** Team colour marking on the mine. */
	public enum Marking implements StringRepresentable {
		NONE("none", null), RED("red", Team.RED), BLUE("blue", Team.BLUE), GREEN("green", Team.GREEN), YELLOW("yellow", Team.YELLOW);

		private final String name;
		private final @Nullable Team team;

		Marking(String name, @Nullable Team team) {
			this.name = name;
			this.team = team;
		}

		@Override
		public String getSerializedName() {
			return name;
		}

		public @Nullable Team team() {
			return team;
		}

		public static Marking of(@Nullable Team team) {
			for (Marking m : values()) {
				if (m.team == team) {
					return m;
				}
			}
			return NONE;
		}
	}

	public static final EnumProperty<Marking> TEAM = EnumProperty.create("team", Marking.class);
	private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 2.5, 14);
	/** Block position only counts as "stepped on" inside the plate's footprint. */
	private static final double POLL_HEIGHT = 0.5;
	private static final int POLL_TICKS = 4;
	public static final float BLAST_POWER = 1.5F;
	public static final float PERSON_DAMAGE = 6.0F;
	public static final float VEHICLE_DAMAGE = 60.0F;
	/** Chance that a foe of the mine's team blows it up while trying to defuse it. */
	public static final float DEFUSE_FAIL_CHANCE = 0.2F;

	public LandmineBlock(Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(TEAM, Marking.NONE));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(TEAM);
	}

	@Override
	public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockState state = this.defaultBlockState().setValue(TEAM, Marking.of(Teams.of(context.getPlayer())));
		return state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected VoxelShape getEntityInsideCollisionShape(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
		return SHAPE;
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		BlockPos below = pos.below();
		return canSupportRigidBlock(level, below) || canSupportCenter(level, below, Direction.UP);
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
		BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
		return direction == Direction.DOWN && !state.canSurvive(level, pos)
			? net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()
			: super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbourState, random);
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		if (!level.isClientSide() && !oldState.is(this)) {
			level.scheduleTick(pos, this, POLL_TICKS);
		}
	}

	// ------------------------------------------------------------------ triggering

	@Override
	protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effectApplier, boolean isPrecise) {
		if (level instanceof ServerLevel server && triggers(state, entity)) {
			detonate(server, pos, entity);
		}
	}

	/** Standing still on the mine never calls {@link #entityInside}, so the mine also looks for feet by itself. */
	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		AABB plate = new AABB(pos.getX() + 0.125, pos.getY(), pos.getZ() + 0.125, pos.getX() + 0.875, pos.getY() + POLL_HEIGHT, pos.getZ() + 0.875);
		List<Entity> inside = level.getEntitiesOfClass(Entity.class, plate, e -> triggers(state, e));
		if (!inside.isEmpty()) {
			detonate(level, pos, inside.getFirst());
			return;
		}
		level.scheduleTick(pos, this, POLL_TICKS);
	}

	/** Does this entity set the mine off? People and ground vehicles that are on the ground, unless they are friends. */
	public static boolean triggers(BlockState state, Entity entity) {
		if (!entity.onGround() || entity.isSpectator() || entity.getVehicle() != null) {
			return false;
		}
		if (entity instanceof Player player && (player.isCreative() || player.isSpectator())) {
			return false;
		}
		if (!isHeavy(entity)) {
			return false;
		}
		Team team = state.getValue(TEAM).team();
		return team == null || !Teams.isFriend(team, entity);
	}

	/** Heavy enough to press the plate: people, larger animals, and vehicles. Items, projectiles and small critters are too light. */
	private static boolean isHeavy(Entity e) {
		if (e instanceof ItemEntity || e.isFlyingVehicle()) {
			return false;
		}
		if (e instanceof AbstractMinecart || e instanceof Mob && e.isVehicle()) {
			return true;
		}
		if (e instanceof de.militarymod.entity.TankEntity || e instanceof de.militarymod.entity.MissileTruckEntity
			|| e instanceof de.militarymod.entity.ConvoyVehicleEntity) {
			return true;
		}
		return e instanceof LivingEntity && e.getBbWidth() * e.getBbHeight() >= 0.45F && !e.isFlyingVehicle();
	}

	/** Is this victim a vehicle (the mine hits those much harder)? */
	private static boolean isVehicle(Entity e) {
		return e instanceof de.militarymod.entity.TankEntity || e instanceof de.militarymod.entity.MissileTruckEntity
			|| e instanceof de.militarymod.entity.ConvoyVehicleEntity || e instanceof AbstractMinecart || e instanceof Mob && e.isVehicle();
	}

	/** The mine blows up. {@code victim} is the entity that set it off (may be null for chain reactions). */
	public static void detonate(ServerLevel level, BlockPos pos, @Nullable Entity victim) {
		detonate(level, pos, victim, 0);
	}

	private static void detonate(ServerLevel level, BlockPos pos, @Nullable Entity victim, int depth) {
		if (!level.getBlockState(pos).is(ModBlocks.LANDMINE)) {
			return;
		}
		Damage.run(() -> level.removeBlock(pos, false));
		Vec3 c = Vec3.atBottomCenterOf(pos).add(0, 0.2, 0);
		DamageSource source = level.damageSources().explosion(null, null);
		if (victim != null && victim.isAlive()) {
			Hits.clearPause(victim);
			victim.hurtServer(level, source, isVehicle(victim) ? VEHICLE_DAMAGE : PERSON_DAMAGE);
		}
		level.explode(null, source, null, c.x, c.y, c.z, BLAST_POWER, false, Level.ExplosionInteraction.NONE);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y + 0.4, c.z, 14, 0.25, 0.4, 0.25, 0.03);
		level.sendParticles(ParticleTypes.FLAME, c.x, c.y + 0.2, c.z, 12, 0.2, 0.2, 0.2, 0.06);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, 1.4F, 1.3F);
		// neighbouring mines go off in sympathy (the depth limit keeps huge minefields from overflowing the stack)
		if (depth < 16) {
			for (BlockPos other : BlockPos.betweenClosed(pos.offset(-2, -1, -2), pos.offset(2, 1, 2))) {
				if (!other.equals(pos) && level.getBlockState(other).is(ModBlocks.LANDMINE)) {
					detonate(level, other.immutable(), null, depth + 1);
				}
			}
		}
	}

	@Override
	protected void onExplosionHit(BlockState state, ServerLevel level, BlockPos pos, Explosion explosion, BiConsumer<ItemStack, BlockPos> onHit) {
		if (explosion.getBlockInteraction() != Explosion.BlockInteraction.TRIGGER_BLOCK) {
			detonate(level, pos, null);
		}
	}

	// ------------------------------------------------------------------ defusing

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!player.isSecondaryUseActive() || !player.getMainHandItem().isEmpty()) {
			return InteractionResult.PASS;
		}
		if (level instanceof ServerLevel server) {
			Team team = state.getValue(TEAM).team();
			boolean foe = team != null && !Teams.isFriend(team, player);
			if (foe && !player.isCreative() && server.getRandom().nextFloat() < DEFUSE_FAIL_CHANCE) {
				player.sendOverlayMessage(Component.translatable("message.militarymod.mine_boom").withStyle(ChatFormatting.RED));
				detonate(server, pos, player);
				return InteractionResult.SUCCESS;
			}
			server.removeBlock(pos, false);
			ItemStack mine = new ItemStack(ModBlocks.LANDMINE);
			if (!player.getInventory().add(mine)) {
				player.spawnAtLocation(server, mine);
			}
			server.playSound(null, pos, SoundEvents.TRIPWIRE_DETACH, SoundSource.BLOCKS, 1.0F, 1.2F);
			player.sendOverlayMessage(Component.translatable("message.militarymod.mine_defused").withStyle(ChatFormatting.GREEN));
		}
		return InteractionResult.SUCCESS;
	}
}
