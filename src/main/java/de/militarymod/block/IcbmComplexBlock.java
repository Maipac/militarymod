package de.militarymod.block;

import de.militarymod.entity.LongRangeMissile;
import de.militarymod.item.ModItems;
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
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Core of the giant ICBM launch complex. Placing it builds a 9x9 steel deck and a 25 block service tower
 * with access arms around it. Load an ICBM, enter a target at the console, confirm – 10 second countdown.
 */
public class IcbmComplexBlock extends HorizontalDirectionalBlock implements EntityBlock {
	public static final BooleanProperty LOADED = BooleanProperty.create("loaded");
	public static final int COUNTDOWN = 200;
	public static final int DECK = 4;
	public static final int TOWER_HEIGHT = 25;
	private static final int[] ARM_LEVELS = {8, 14, 20};
	/** Height of the missile's tail above the core block's bottom; the ICBM model is huge. */
	public static final double MISSILE_BASE = 1.0 + 19.0 / 16.0 * 1.6 * MissileType.ICBM.renderScale;

	public IcbmComplexBlock(Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LOADED, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, LOADED);
	}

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
		return (BlockEntityTicker<T>) (BlockEntityTicker<IcbmComplexBlockEntity>) IcbmComplexBlock::serverTick;
	}

	// ------------------------------------------------------------------ structure

	private record Part(BlockPos pos, LaunchFrameBlock.Part part) {}

	/** Every frame block of the complex for a core at {@code core} with the tower in direction {@code facing}. */
	private static List<Part> structure(BlockPos core, Direction facing) {
		Direction right = facing.getClockWise();
		List<Part> parts = new ArrayList<>();
		for (int a = -DECK; a <= DECK; a++) {
			for (int b = -DECK; b <= DECK; b++) {
				if (a != 0 || b != 0) {
					parts.add(new Part(local(core, facing, right, a, 0, b), LaunchFrameBlock.Part.DECK));
				}
			}
		}
		for (int y = 1; y <= TOWER_HEIGHT; y++) {
			parts.add(new Part(local(core, facing, right, DECK, y, -1), LaunchFrameBlock.Part.TOWER));
			parts.add(new Part(local(core, facing, right, DECK, y, 1), LaunchFrameBlock.Part.TOWER));
			if (y % 4 == 0 || y == TOWER_HEIGHT) {
				parts.add(new Part(local(core, facing, right, DECK, y, 0), LaunchFrameBlock.Part.TOWER));
			}
		}
		for (int y : ARM_LEVELS) {
			parts.add(new Part(local(core, facing, right, 2, y, 0), LaunchFrameBlock.Part.ARM));
			parts.add(new Part(local(core, facing, right, 3, y, 0), LaunchFrameBlock.Part.ARM));
		}
		return parts;
	}

	private static BlockPos local(BlockPos core, Direction forward, Direction right, int f, int y, int r) {
		return core.relative(forward, f).relative(right, r).above(y);
	}

	@Override
	public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
		Direction facing = context.getHorizontalDirection();
		BlockPos core = context.getClickedPos();
		Level level = context.getLevel();
		List<BlockPos> needed = new ArrayList<>();
		for (Part p : structure(core, facing)) {
			needed.add(p.pos());
		}
		// room for the missile itself
		for (BlockPos p : BlockPos.betweenClosed(core.offset(-1, 1, -1), core.offset(1, 23, 1))) {
			needed.add(p.immutable());
		}
		for (BlockPos p : needed) {
			if (!level.getBlockState(p).canBeReplaced() || !level.isInWorldBounds(p)) {
				if (context.getPlayer() != null && !level.isClientSide()) {
					context.getPlayer().sendOverlayMessage(Component.translatable("message.militarymod.complex_no_space", DECK * 2 + 1, TOWER_HEIGHT + 1)
						.withStyle(ChatFormatting.RED));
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
		for (Part p : structure(pos, state.getValue(FACING))) {
			level.setBlock(p.pos(), ModBlocks.LAUNCH_FRAME.defaultBlockState().setValue(LaunchFrameBlock.PART, p.part()), Block.UPDATE_ALL);
		}
		level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 1.0F, 0.6F);
	}

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (!level.isClientSide()) {
			for (Part p : structure(pos, state.getValue(FACING))) {
				if (level.getBlockState(p.pos()).getBlock() instanceof LaunchFrameBlock) {
					level.setBlock(p.pos(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
				}
			}
			if (state.getValue(LOADED) && !player.getAbilities().instabuild) {
				Block.popResource(level, pos, new ItemStack(ModItems.ICBM));
			}
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	// ------------------------------------------------------------------ interaction

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (stack.is(ModItems.ICBM)) {
			if (state.getValue(LOADED)) {
				return InteractionResult.FAIL;
			}
			if (!level.isClientSide()) {
				level.setBlockAndUpdate(pos, state.setValue(LOADED, true));
				stack.consume(1, player);
				level.playSound(null, pos, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 2.0F, 0.4F);
				level.playSound(null, pos, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 2.0F, 0.4F);
			}
			return InteractionResult.SUCCESS;
		}
		if (stack.is(ModItems.TARGET_DESIGNATOR) && stack.has(de.militarymod.ModComponents.TARGET)) {
			if (!level.isClientSide() && level.getBlockEntity(pos) instanceof IcbmComplexBlockEntity be) {
				BlockPos t = stack.get(de.militarymod.ModComponents.TARGET);
				be.setTarget(t.getX(), t.getZ());
				player.sendOverlayMessage(Component.translatable("message.militarymod.target_transferred", t.getX(), t.getZ()).withStyle(ChatFormatting.GREEN));
				CommandCenterBlock.openConsole((ServerPlayer) player, (ServerLevel) level, pos);
			}
			return InteractionResult.SUCCESS;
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
			level.setBlockAndUpdate(pos, state.setValue(LOADED, false));
			ItemStack item = new ItemStack(ModItems.ICBM);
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

	/** Starts the countdown. Returns false if the complex is empty or already counting down. */
	public static boolean startCountdown(ServerLevel level, BlockPos pos, Vec3 target) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof IcbmComplexBlock) || !state.getValue(LOADED)
			|| !(level.getBlockEntity(pos) instanceof IcbmComplexBlockEntity be) || be.countingDown()) {
			return false;
		}
		be.countdown = COUNTDOWN;
		be.launchX = target.x;
		be.launchZ = target.z;
		be.setChanged();
		level.playSound(null, pos, SoundEvents.RAID_HORN.value(), SoundSource.BLOCKS, 32.0F, 0.6F);
		return true;
	}

	private static void serverTick(Level lvl, BlockPos pos, BlockState state, IcbmComplexBlockEntity be) {
		if (!(lvl instanceof ServerLevel level) || be.countdown < 0) {
			return;
		}
		if (!state.getValue(LOADED)) {
			be.countdown = -1;
			be.setChanged();
			return;
		}
		Vec3 base = Vec3.atBottomCenterOf(pos).add(0, 1, 0);
		if (be.countdown % 20 == 0 && be.countdown > 0) {
			int seconds = be.countdown / 20;
			for (ServerPlayer p : level.players()) {
				if (p.distanceToSqr(base) < 128 * 128) {
					p.sendOverlayMessage(Component.translatable("message.militarymod.icbm_countdown", seconds).withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
				}
			}
			level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 8.0F, seconds <= 3 ? 1.0F : 0.7F);
		}
		if (be.countdown < 80) {
			// venting and ignition smoke under the missile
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
		level.setBlockAndUpdate(pos, state.setValue(LOADED, false));
		Vec3 target = new Vec3(be.launchX, level.getMinY(), be.launchZ);
		Vec3 start = Vec3.atBottomCenterOf(pos).add(0, MISSILE_BASE, 0);
		level.addFreshEntity(LongRangeMissile.ascent(level, MissileType.ICBM, start, target));
		level.playSound(null, base.x, base.y, base.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 16.0F, 0.3F);
		level.playSound(null, base.x, base.y, base.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.BLOCKS, 24.0F, 0.2F);
		level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, true, true, base.x, base.y + 0.5, base.z, 200, 7.0, 0.6, 7.0, 0.1);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, true, true, base.x, base.y + 0.5, base.z, 2, 1.5, 0.2, 1.5, 0);
		level.sendParticles(ParticleTypes.FLAME, true, true, base.x, base.y + 0.5, base.z, 120, 3.0, 0.3, 3.0, 0.3);
	}
}
