package de.militarymod.block;

import de.militarymod.entity.LongRangeMissile;
import de.militarymod.missile.MissileStrikes;
import de.militarymod.missile.MissileType;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Launch pad for long-range missiles. Load it with a missile, fire it from a command center nearby. */
public class LaunchPadBlock extends Block {
	public static final EnumProperty<MissileType> MISSILE = EnumProperty.create("missile", MissileType.class, t -> t != MissileType.ICBM);
	private static final VoxelShape BASE = Block.box(0, 0, 0, 16, 6, 16);
	private static final VoxelShape LOADED = Shapes.or(BASE, Block.column(8, 6, 16));

	public LaunchPadBlock(Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(MISSILE, MissileType.NONE));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(MISSILE);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return state.getValue(MISSILE) == MissileType.NONE ? BASE : LOADED;
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		MissileType type = MissileType.fromStack(stack);
		if (type == MissileType.NONE) {
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}
		if (!type.tactical()) {
			if (!level.isClientSide()) {
				player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("message.militarymod.needs_icbm_complex").withStyle(net.minecraft.ChatFormatting.RED));
			}
			return InteractionResult.FAIL;
		}
		if (state.getValue(MISSILE) != MissileType.NONE) {
			return InteractionResult.FAIL;
		}
		if (!level.isClientSide()) {
			level.setBlockAndUpdate(pos, state.setValue(MISSILE, type));
			stack.consume(1, player);
			level.playSound(null, pos, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1.0F, 0.6F);
			level.playSound(null, pos, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.8F, 0.7F);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		MissileType type = state.getValue(MISSILE);
		if (type == MissileType.NONE || !player.isSecondaryUseActive()) {
			return InteractionResult.PASS;
		}
		if (!level.isClientSide()) {
			level.setBlockAndUpdate(pos, state.setValue(MISSILE, MissileType.NONE));
			ItemStack item = new ItemStack(type.item());
			if (!player.getInventory().add(item)) {
				player.spawnAtLocation((ServerLevel) level, item);
			}
			level.playSound(null, pos, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.8F, 0.7F);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		MissileType type = state.getValue(MISSILE);
		if (!level.isClientSide() && type != MissileType.NONE && !player.getAbilities().instabuild) {
			Block.popResource(level, pos, new ItemStack(type.item()));
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	@Override
	protected void onExplosionHit(BlockState state, ServerLevel level, BlockPos pos, Explosion explosion, BiConsumer<ItemStack, BlockPos> onHit) {
		MissileType type = state.getValue(MISSILE);
		super.onExplosionHit(state, level, pos, explosion, onHit);
		if (type != MissileType.NONE && level.getBlockState(pos).isAir()) {
			// a loaded missile cooks off when its pad is destroyed
			MissileStrikes.scheduleBlast(level, Vec3.atCenterOf(pos).add(0, 0.5, 0), type.power * 0.6F, 4);
		}
	}

	/** Fires the loaded missile at the target. Returns false if the pad was empty. */
	public static boolean launch(ServerLevel level, BlockPos pos, Vec3 target) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof LaunchPadBlock) || state.getValue(MISSILE) == MissileType.NONE) {
			return false;
		}
		MissileType type = state.getValue(MISSILE);
		level.setBlockAndUpdate(pos, state.setValue(MISSILE, MissileType.NONE));
		Vec3 start = Vec3.atBottomCenterOf(pos).add(0, 1.2 * type.renderScale, 0);
		level.addFreshEntity(LongRangeMissile.ascent(level, type, start, target));
		Vec3 c = Vec3.atBottomCenterOf(pos);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 3.0F, 0.5F);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.BLOCKS, 6.0F, 0.4F);
		level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, c.x, c.y + 0.5, c.z, 40, 1.5, 0.2, 1.5, 0.05);
		level.sendParticles(ParticleTypes.FLAME, c.x, c.y + 0.5, c.z, 30, 0.6, 0.1, 0.6, 0.15);
		return true;
	}
}
