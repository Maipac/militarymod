package de.militarymod.block;

import de.militarymod.item.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** Missile defense battery ("Iron Dome"): load it with interceptors, it defends the area on its own. */
public class AirDefenseBlock extends Block implements EntityBlock {
	private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 0, 0, 16, 6, 16), Block.box(1, 6, 1, 15, 14, 10), Block.box(3, 6, 11, 13, 16, 14));

	public AirDefenseBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new AirDefenseBlockEntity(pos, state);
	}

	@Override
	@SuppressWarnings("unchecked")
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		if (level.isClientSide() || type != ModBlocks.AIR_DEFENSE_ENTITY) {
			return null;
		}
		return (BlockEntityTicker<T>) (BlockEntityTicker<AirDefenseBlockEntity>) AirDefenseBlockEntity::serverTick;
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
		super.setPlacedBy(level, pos, state, by, stack);
		if (!level.isClientSide() && by instanceof Player player && level.getBlockEntity(pos) instanceof AirDefenseBlockEntity be) {
			be.setOwner(player.getUUID());
		}
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (stack.is(ModItems.TEAM_BADGE)) {
			// the badge gives the block a team: the item does that, see TeamBadgeItem.useOn
			return InteractionResult.PASS;
		}
		if (!stack.is(ModItems.INTERCEPTOR)) {
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}
		if (!level.isClientSide() && level.getBlockEntity(pos) instanceof AirDefenseBlockEntity be) {
			int taken = be.load(stack.getCount());
			if (taken > 0) {
				if (!player.getAbilities().instabuild) {
					stack.shrink(taken);
				}
				level.playSound(null, pos, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1.0F, 1.1F);
			}
			status(player, be);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide() && level.getBlockEntity(pos) instanceof AirDefenseBlockEntity be) {
			if (player.isSecondaryUseActive() && be.ammo() > 0) {
				int n = be.unloadAll();
				ItemStack items = new ItemStack(ModItems.INTERCEPTOR, n);
				if (!player.getInventory().add(items)) {
					player.spawnAtLocation((ServerLevel) level, items);
				}
				level.playSound(null, pos, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.8F, 1.0F);
			}
			status(player, be);
		}
		return InteractionResult.SUCCESS;
	}

	private static void status(Player player, AirDefenseBlockEntity be) {
		player.sendOverlayMessage(Component.translatable("message.militarymod.air_defense_status", be.ammo(), AirDefenseBlockEntity.CAPACITY, AirDefenseBlockEntity.PROTECTED_RADIUS)
			.withStyle(be.ammo() > 0 ? ChatFormatting.GREEN : ChatFormatting.RED));
	}

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (!level.isClientSide() && !player.getAbilities().instabuild && level.getBlockEntity(pos) instanceof AirDefenseBlockEntity be && be.ammo() > 0) {
			Block.popResource(level, pos, new ItemStack(ModItems.INTERCEPTOR, be.unloadAll()));
		}
		return super.playerWillDestroy(level, pos, state, player);
	}
}
