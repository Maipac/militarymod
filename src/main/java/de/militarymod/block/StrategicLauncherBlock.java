package de.militarymod.block;

import de.militarymod.entity.LongRangeMissile;
import de.militarymod.missile.MissileType;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Shared logic of the big launchers (ICBM launch complex, missile silo): a core block that builds its
 * structure when placed, takes one ICBM or spy satellite, has a console and a 10 second countdown.
 */
public abstract class StrategicLauncherBlock extends HorizontalDirectionalBlock implements EntityBlock {
	public static final BooleanProperty LOADED = BooleanProperty.create("loaded");
	public static final BooleanProperty SATELLITE = BooleanProperty.create("satellite");
	/** Rocket kind besides ICBM / spy satellite (flag above): 0 = those two, 1 = combat satellite, 2 = anti-satellite rocket, 3 = space station. Old worlds have no such value and read 0. */
	public static final IntegerProperty KIND = IntegerProperty.create("kind", 0, 3);
	private static final int KIND_WEAPON_SATELLITE = 1;
	private static final int KIND_ASAT = 2;
	private static final int KIND_STATION = 3;
	public static final int COUNTDOWN = 200;
	/** Distance from the missile model's origin to its tail (MissileModel spans -19..28 px). */
	public static final double MISSILE_TAIL = 19.0 / 16.0 * 1.6 * MissileType.ICBM.renderScale;

	/** One block of the launcher's structure. */
	public record Part(BlockPos pos, BlockState state) {}

	protected StrategicLauncherBlock(Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LOADED, false).setValue(SATELLITE, false).setValue(KIND, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, LOADED, SATELLITE, KIND);
	}

	// ------------------------------------------------------------------ to implement

	/** Every structure block for a core at {@code core} facing {@code facing}. */
	protected abstract List<Part> structure(BlockPos core, Direction facing);

	/** Positions that have to be free (or diggable) besides the structure itself. */
	protected abstract List<BlockPos> clearance(BlockPos core, Direction facing);

	/** Whether the block at a structure position may be replaced while building. */
	protected abstract boolean canBuildAt(Level level, BlockPos pos);

	/** Missile model origin relative to the core block's corner. */
	public abstract Vec3 missileOrigin(BlockState state);

	/** Where countdown smoke and launch blast happen (absolute). */
	protected abstract Vec3 exhaust(BlockPos pos, BlockState state);

	protected abstract Component noSpaceMessage();

	protected void onCountdownStarted(ServerLevel level, BlockPos pos, BlockState state, IcbmComplexBlockEntity be) {}

	protected void onLaunched(ServerLevel level, BlockPos pos, BlockState state, IcbmComplexBlockEntity be) {}

	protected void extraTick(ServerLevel level, BlockPos pos, BlockState state, IcbmComplexBlockEntity be) {}

	/** Missile currently loaded. */
	public static MissileType payload(BlockState state) {
		if (!(state.getBlock() instanceof StrategicLauncherBlock) || !state.getValue(LOADED)) {
			return MissileType.NONE;
		}
		return switch (state.getValue(KIND)) {
			case KIND_WEAPON_SATELLITE -> MissileType.WEAPON_SATELLITE;
			case KIND_ASAT -> MissileType.ASAT;
			case KIND_STATION -> MissileType.STATION;
			default -> state.getValue(SATELLITE) ? MissileType.SATELLITE : MissileType.ICBM;
		};
	}

	/** The state of a launcher with {@code type} loaded. */
	public static BlockState loaded(BlockState state, MissileType type) {
		return state.setValue(LOADED, true).setValue(SATELLITE, type == MissileType.SATELLITE)
			.setValue(KIND, type == MissileType.WEAPON_SATELLITE ? KIND_WEAPON_SATELLITE : type == MissileType.ASAT ? KIND_ASAT : type == MissileType.STATION ? KIND_STATION : 0);
	}

	/** The state of an empty launcher. */
	public static BlockState empty(BlockState state) {
		return state.setValue(LOADED, false).setValue(SATELLITE, false).setValue(KIND, 0);
	}

	// ------------------------------------------------------------------ block entity

	@Override
	public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new IcbmComplexBlockEntity(pos, state);
	}

	@Override
	@SuppressWarnings("unchecked")
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		if (level.isClientSide() || type != ModBlocks.ICBM_COMPLEX_ENTITY) {
			return null;
		}
		return (BlockEntityTicker<T>) (BlockEntityTicker<IcbmComplexBlockEntity>) StrategicLauncherBlock::serverTick;
	}

	// ------------------------------------------------------------------ placement

	@Override
	public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
		Direction facing = context.getHorizontalDirection();
		BlockPos core = context.getClickedPos();
		Level level = context.getLevel();
		List<BlockPos> needed = new ArrayList<>();
		for (Part p : structure(core, facing)) {
			needed.add(p.pos());
		}
		needed.addAll(clearance(core, facing));
		for (BlockPos p : needed) {
			if (!level.isInWorldBounds(p) || !canBuildAt(level, p)) {
				if (context.getPlayer() != null && !level.isClientSide()) {
					context.getPlayer().sendOverlayMessage(noSpaceMessage().copy().withStyle(ChatFormatting.RED));
				}
				return null;
			}
		}
		return this.defaultBlockState().setValue(FACING, facing);
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
		super.setPlacedBy(level, pos, state, by, stack);
		if (level.isClientSide()) {
			return;
		}
		Direction facing = state.getValue(FACING);
		for (BlockPos p : clearance(pos, facing)) {
			if (!level.getBlockState(p).isAir()) {
				level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
			}
		}
		for (Part p : structure(pos, facing)) {
			level.setBlock(p.pos(), p.state(), Block.UPDATE_ALL);
		}
		level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 1.0F, 0.6F);
	}

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (!level.isClientSide()) {
			for (Part p : structure(pos, state.getValue(FACING))) {
				Block b = level.getBlockState(p.pos()).getBlock();
				if (b instanceof LaunchFrameBlock || b instanceof SiloPartBlock) {
					level.setBlock(p.pos(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
				}
			}
			if (state.getValue(LOADED) && !player.getAbilities().instabuild) {
				Block.popResource(level, pos, new ItemStack(payload(state).item()));
			}
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	// ------------------------------------------------------------------ interaction

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		MissileType type = MissileType.fromStack(stack);
		if (type.strategic()) {
			if (state.getValue(LOADED)) {
				return InteractionResult.FAIL;
			}
			if (!level.isClientSide()) {
				level.setBlockAndUpdate(pos, loaded(state, type));
				stack.consume(1, player);
				level.playSound(null, pos, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 2.0F, 0.4F);
				level.playSound(null, pos, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 2.0F, 0.4F);
			}
			return InteractionResult.SUCCESS;
		}
		if (type.tactical()) {
			if (!level.isClientSide()) {
				player.sendOverlayMessage(Component.translatable("message.militarymod.needs_launch_pad").withStyle(ChatFormatting.RED));
			}
			return InteractionResult.FAIL;
		}
		return InteractionResult.TRY_WITH_EMPTY_HAND;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (player.isSecondaryUseActive() && state.getValue(LOADED)
			&& !(level.getBlockEntity(pos) instanceof IcbmComplexBlockEntity be && be.countingDown())) {
			ItemStack item = new ItemStack(payload(state).item());
			level.setBlockAndUpdate(pos, empty(state));
			if (!player.getInventory().add(item)) {
				player.spawnAtLocation((ServerLevel) level, item);
			}
			level.playSound(null, pos, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 2.0F, 0.4F);
			return InteractionResult.SUCCESS;
		}
		CommandCenterBlock.openConsole((ServerPlayer) player, (ServerLevel) level, pos);
		return InteractionResult.SUCCESS;
	}

	// ------------------------------------------------------------------ launch

	/** Starts the countdown. Returns false if the launcher is empty or already counting down. */
	public static boolean startCountdown(ServerLevel level, BlockPos pos, Vec3 target) {
		return startCountdown(level, pos, target, -1, -1);
	}

	/**
	 * Starts the countdown for a launch on behalf of a team ({@code -1}: none). {@code satellite} is the satellite an
	 * anti-satellite rocket goes after, {@code -1} for every other rocket.
	 */
	public static boolean startCountdown(ServerLevel level, BlockPos pos, Vec3 target, int team, int satellite) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof StrategicLauncherBlock launcher) || !state.getValue(LOADED)
			|| !(level.getBlockEntity(pos) instanceof IcbmComplexBlockEntity be) || be.countingDown()) {
			return false;
		}
		be.countdown = COUNTDOWN;
		be.launchX = target.x;
		be.launchZ = target.z;
		be.launchTeam = team;
		be.launchSatellite = satellite;
		be.setChanged();
		level.playSound(null, pos, SoundEvents.RAID_HORN.value(), SoundSource.BLOCKS, 32.0F, 0.6F);
		launcher.onCountdownStarted(level, pos, state, be);
		return true;
	}

	private static void serverTick(Level lvl, BlockPos pos, BlockState state, IcbmComplexBlockEntity be) {
		if (!(lvl instanceof ServerLevel level) || !(state.getBlock() instanceof StrategicLauncherBlock launcher)) {
			return;
		}
		launcher.extraTick(level, pos, state, be);
		if (be.countdown < 0) {
			return;
		}
		if (!state.getValue(LOADED)) {
			be.countdown = -1;
			be.setChanged();
			return;
		}
		MissileType loadedType = payload(state);
		Vec3 base = launcher.exhaust(pos, state);
		if (be.countdown % 20 == 0 && be.countdown > 0) {
			int seconds = be.countdown / 20;
			for (ServerPlayer p : level.players()) {
				if (p.distanceToSqr(base) < 128 * 128) {
					String key = loadedType.satellite() ? "message.militarymod.satellite_countdown" : loadedType == MissileType.ASAT ? "message.militarymod.asat_countdown" : "message.militarymod.icbm_countdown";
					p.sendOverlayMessage(Component.translatable(key, seconds).withStyle(loadedType.orbital() ? ChatFormatting.AQUA : ChatFormatting.RED, ChatFormatting.BOLD));
				}
			}
			level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 8.0F, seconds <= 3 ? 1.0F : 0.7F);
		}
		if (be.countdown < 80) {
			// venting and ignition smoke
			level.sendParticles(ParticleTypes.CLOUD, base.x, base.y + 1, base.z, 6, 2.5, 0.5, 2.5, 0.08);
			if (be.countdown < 30) {
				level.sendParticles(ParticleTypes.FLAME, base.x, base.y + 0.3, base.z, 10, 1.2, 0.2, 1.2, 0.15);
				level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, base.x, base.y + 0.5, base.z, 6, 4.0, 0.3, 4.0, 0.08);
			}
		}
		if (be.countdown-- > 0) {
			return;
		}
		be.setChanged();
		MissileType type = payload(state);
		level.setBlockAndUpdate(pos, empty(state));
		Vec3 target = new Vec3(be.launchX, level.getMinY(), be.launchZ);
		Vec3 start = Vec3.atLowerCornerOf(pos).add(launcher.missileOrigin(state));
		LongRangeMissile rocket = LongRangeMissile.ascent(level, type, start, target);
		rocket.setPayload(be.launchTeam, be.launchSatellite);
		level.addFreshEntity(rocket);
		level.playSound(null, base.x, base.y, base.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 16.0F, 0.3F);
		level.playSound(null, base.x, base.y, base.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.BLOCKS, 24.0F, 0.2F);
		level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, true, true, base.x, base.y + 0.5, base.z, 200, 7.0, 0.6, 7.0, 0.1);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, true, true, base.x, base.y + 0.5, base.z, 2, 1.5, 0.2, 1.5, 0);
		level.sendParticles(ParticleTypes.FLAME, true, true, base.x, base.y + 0.5, base.z, 120, 3.0, 0.3, 3.0, 0.3);
		launcher.onLaunched(level, pos, state, be);
	}
}
