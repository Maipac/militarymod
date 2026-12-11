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
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** SAM site. Load it with SAM missiles; right-click switches the target mode, sneak-right-click unloads. */
public class SamSiteBlock extends Block implements EntityBlock {
	private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 0, 0, 16, 5, 16), Block.box(3, 5, 3, 13, 16, 13));

	public SamSiteBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new SamSiteBlockEntity(pos, state);
	}

	@Override
	@SuppressWarnings("unchecked")
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		if (level.isClientSide() || type != ModBlocks.SAM_SITE_ENTITY) {
			return null;
		}
		return (BlockEntityTicker<T>) (BlockEntityTicker<SamSiteBlockEntity>) SamSiteBlockEntity::serverTick;
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
		super.setPlacedBy(level, pos, state, by, stack);
		if (!level.isClientSide() && by instanceof Player player && level.getBlockEntity(pos) instanceof SamSiteBlockEntity be) {
			be.setOwner(player.getUUID());
		}
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (stack.is(ModItems.TEAM_BADGE)) {
			// the badge gives the block a team: the item does that, see TeamBadgeItem.useOn
			return InteractionResult.PASS;
		}
		if (!stack.is(ModItems.SAM_MISSILE)) {
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}
		if (!level.isClientSide() && level.getBlockEntity(pos) instanceof SamSiteBlockEntity be) {
			int taken = be.load(stack.getCount());
			if (taken > 0) {
				if (!player.getAbilities().instabuild) {
					stack.shrink(taken);
				}
				level.playSound(null, pos, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1.0F, 0.9F);
			}
			status(player, be);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide() && level.getBlockEntity(pos) instanceof SamSiteBlockEntity be) {
			if (!be.isOwner(player)) {
				player.sendOverlayMessage(Component.translatable("message.militarymod.turret_not_owner").withStyle(ChatFormatting.RED));
				return InteractionResult.SUCCESS;
			}
			if (player.isSecondaryUseActive()) {
				int n = be.unloadAll();
				if (n > 0) {
					ItemStack items = new ItemStack(ModItems.SAM_MISSILE, n);
					if (!player.getInventory().add(items)) {
						player.spawnAtLocation((ServerLevel) level, items);
					}
					level.playSound(null, pos, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.8F, 1.0F);
				}
			} else {
				be.cycleMode();
				level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.8F, 1.2F);
			}
			status(player, be);
		}
		return InteractionResult.SUCCESS;
	}

	private static void status(Player player, SamSiteBlockEntity be) {
		player.sendOverlayMessage(Component.translatable("message.militarymod.sam_status", be.ammo(), SamSiteBlockEntity.CAPACITY,
			Component.translatable("message.militarymod.sam_mode." + be.mode()), SamSiteBlockEntity.ENGAGE_RANGE)
			.withStyle(be.active() ? ChatFormatting.GREEN : ChatFormatting.YELLOW));
	}

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (!level.isClientSide() && !player.getAbilities().instabuild && level.getBlockEntity(pos) instanceof SamSiteBlockEntity be && be.ammo() > 0) {
			Block.popResource(level, pos, new ItemStack(ModItems.SAM_MISSILE, be.unloadAll()));
		}
		return super.playerWillDestroy(level, pos, state, player);
	}
}
