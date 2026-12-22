package de.militarymod.block;

import de.militarymod.Hits;
import de.militarymod.entity.SoldierEntity;
import de.militarymod.item.Detonators;
import de.militarymod.team.Team;
import de.militarymod.team.Teams;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Directional anti-personnel mine. It faces the way its placer looked and sprays a cone of steel balls 10 blocks into
 * that direction as soon as a foe walks into the cone (or when the wired detonator is used). Team mates are immune.
 * Sneak + empty hand picks it up; foes of its team may set it off doing so.
 */
public class ClaymoreBlock extends Block {
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	public static final double RANGE = 10.0;
	/** Half angle of the cone. */
	public static final double CONE_DEGREES = 38.0;
	public static final float CLOSE_DAMAGE = 18.0F;
	public static final float FAR_DAMAGE = 5.0F;
	public static final float VEHICLE_DAMAGE = 30.0F;
	private static final int POLL_TICKS = 4;
	private static final VoxelShape SHAPE_NS = Block.box(3, 0, 6, 13, 6, 10);
	private static final VoxelShape SHAPE_EW = Block.box(6, 0, 3, 10, 6, 13);

	public ClaymoreBlock(Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LandmineBlock.TEAM, LandmineBlock.Marking.NONE));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, LandmineBlock.TEAM);
	}

	@Override
	public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
		Player player = context.getPlayer();
		BlockState state = this.defaultBlockState()
			.setValue(FACING, context.getHorizontalDirection())
			.setValue(LandmineBlock.TEAM, LandmineBlock.Marking.of(player == null ? null : Teams.of(player)));
		return state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
		if (!level.isClientSide() && placer instanceof Player player) {
			if (Detonators.link(player, GlobalPos.of(level.dimension(), pos))) {
				player.sendOverlayMessage(Component.translatable("message.militarymod.charge_linked").withStyle(ChatFormatting.GREEN));
			}
		}
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return state.getValue(FACING).getAxis() == Direction.Axis.Z ? SHAPE_NS : SHAPE_EW;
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
			? Blocks.AIR.defaultBlockState()
			: super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbourState, random);
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		if (!level.isClientSide() && !oldState.is(this)) {
			level.scheduleTick(pos, this, POLL_TICKS * 5); // a short arming delay
		}
	}

	// ------------------------------------------------------------------ triggering

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (!targets(level, pos, state, false).isEmpty()) {
			fire(level, pos, false);
			return;
		}
		level.scheduleTick(pos, this, POLL_TICKS);
	}

	private static Vec3 origin(BlockPos pos) {
		return Vec3.atBottomCenterOf(pos).add(0, 0.3, 0);
	}

	/** Who is in the cone? {@code remote}: everybody but friends (the claymore was set off by hand), otherwise only what triggers it. */
	private static List<LivingEntity> targets(ServerLevel level, BlockPos pos, BlockState state, boolean remote) {
		Direction f = state.getValue(FACING);
		Vec3 dir = new Vec3(f.getStepX(), 0, f.getStepZ());
		Vec3 o = origin(pos);
		Team team = state.getValue(LandmineBlock.TEAM).team();
		double cos = Math.cos(Math.toRadians(CONE_DEGREES));
		AABB box = new AABB(o, o).inflate(RANGE, 3.0, RANGE);
		return level.getEntitiesOfClass(LivingEntity.class, box, e -> {
			if (!e.isAlive() || e.isSpectator() || e instanceof Player p && (p.isCreative() || p.isSpectator())) {
				return false;
			}
			if (team != null && Teams.isFriend(team, e)) {
				return false;
			}
			if (!remote && !(team != null ? Teams.isFoe(team, e) : e instanceof Player || e instanceof Enemy || e instanceof SoldierEntity)) {
				return false;
			}
			Vec3 to = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(o);
			Vec3 flat = new Vec3(to.x, 0, to.z);
			double len = flat.length();
			if (len > RANGE || Math.abs(to.y) > 3.0) {
				return false;
			}
			if (len > 0.7 && flat.normalize().dot(dir) < cos) {
				return false;
			}
			return level.clip(new ClipContext(o, o.add(to), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty())).getType() == HitResult.Type.MISS;
		});
	}

	/** The claymore goes off. {@code remote}: set off by the detonator (hits everybody who is not a friend). */
	public static void fire(ServerLevel level, BlockPos pos, boolean remote) {
		BlockState state = level.getBlockState(pos);
		if (!state.is(ModBlocks.CLAYMORE)) {
			return;
		}
		Direction f = state.getValue(FACING);
		Vec3 dir = new Vec3(f.getStepX(), 0, f.getStepZ());
		Vec3 o = origin(pos);
		List<LivingEntity> victims = targets(level, pos, state, remote);
		level.removeBlock(pos, false);
		DamageSource source = level.damageSources().explosion(null, null);
		for (LivingEntity e : victims) {
			double d = Mth.clamp(e.position().distanceTo(o) / RANGE, 0.0, 1.0);
			boolean vehicle = e instanceof Mob m && m.isVehicle() || e instanceof de.militarymod.entity.TankEntity || e instanceof de.militarymod.entity.MissileTruckEntity
				|| e instanceof de.militarymod.entity.ConvoyVehicleEntity;
			float damage = vehicle ? VEHICLE_DAMAGE : (float) Mth.lerp(d, CLOSE_DAMAGE, FAR_DAMAGE);
			Hits.clearPause(e);
			e.hurtServer(level, source, damage);
			e.push(dir.x * 0.7, 0.2, dir.z * 0.7);
			e.needsSync = true;
		}
		// a fan of steel balls and smoke
		for (int i = 0; i < 70; i++) {
			double a = Math.toRadians((level.getRandom().nextDouble() * 2.0 - 1.0) * CONE_DEGREES);
			double speed = 0.6 + level.getRandom().nextDouble() * 1.6;
			Vec3 v = dir.yRot((float) -a).scale(speed);
			level.sendParticles(ParticleTypes.CRIT, o.x, o.y, o.z, 0, v.x, (level.getRandom().nextDouble() - 0.5) * 0.3, v.z, 1.0);
		}
		level.sendParticles(ParticleTypes.LARGE_SMOKE, o.x + dir.x * 0.5, o.y, o.z + dir.z * 0.5, 16, 0.3, 0.2, 0.3, 0.05);
		level.sendParticles(ParticleTypes.FLAME, o.x + dir.x * 0.4, o.y, o.z + dir.z * 0.4, 8, 0.2, 0.1, 0.2, 0.04);
		level.playSound(null, o.x, o.y, o.z, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, 2.5F, 1.5F);
		level.playSound(null, o.x, o.y, o.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.BLOCKS, 2.0F, 0.7F);
	}

	@Override
	protected void onExplosionHit(BlockState state, ServerLevel level, BlockPos pos, Explosion explosion, BiConsumer<ItemStack, BlockPos> onHit) {
		if (explosion.getBlockInteraction() != Explosion.BlockInteraction.TRIGGER_BLOCK) {
			fire(level, pos, true);
		}
	}

	// ------------------------------------------------------------------ defusing

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!player.isSecondaryUseActive() || !player.getMainHandItem().isEmpty()) {
			return InteractionResult.PASS;
		}
		if (level instanceof ServerLevel server) {
			Team team = state.getValue(LandmineBlock.TEAM).team();
			boolean foe = team != null && !Teams.isFriend(team, player);
			if (foe && !player.isCreative() && server.getRandom().nextFloat() < LandmineBlock.DEFUSE_FAIL_CHANCE) {
				player.sendOverlayMessage(Component.translatable("message.militarymod.mine_boom").withStyle(ChatFormatting.RED));
				fire(server, pos, true);
				return InteractionResult.SUCCESS;
			}
			server.removeBlock(pos, false);
			ItemStack stack = new ItemStack(ModBlocks.CLAYMORE);
			if (!player.getInventory().add(stack)) {
				player.spawnAtLocation(server, stack);
			}
			server.playSound(null, pos, SoundEvents.TRIPWIRE_DETACH, SoundSource.BLOCKS, 1.0F, 1.2F);
			player.sendOverlayMessage(Component.translatable("message.militarymod.mine_defused").withStyle(ChatFormatting.GREEN));
		}
		return InteractionResult.SUCCESS;
	}
}
