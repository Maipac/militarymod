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

/** C-RAM close-in defence gun. Load it with .50 BMG rounds; right-click switches the target mode, sneak-right-click unloads. */
public class CramBlock extends Block implements EntityBlock {
	private static final VoxelShape SHAPE = Shapes.or(Block.box(1, 0, 1, 15, 3, 15), Block.box(4, 3, 4, 12, 8, 12), Block.box(2, 8, 2, 14, 16, 14));

	public CramBlock(Properties properties) {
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
		return new CramBlockEntity(pos, state);
	}

	@Override
	@SuppressWarnings("unchecked")
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		if (level.isClientSide() || type != ModBlocks.CRAM_ENTITY) {
			return null;
		}
		return (BlockEntityTicker<T>) (BlockEntityTicker<CramBlockEntity>) CramBlockEntity::serverTick;
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
		super.setPlacedBy(level, pos, state, by, stack);
		if (!level.isClientSide() && by instanceof Player player && level.getBlockEntity(pos) instanceof CramBlockEntity be) {
			be.setOwner(player.getUUID());
		}
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (stack.is(ModItems.TEAM_BADGE)) {
			// the badge gives the block a team: the item does that, see TeamBadgeItem.useOn
			return InteractionResult.PASS;
		}
		if (!stack.is(ModItems.BULLET_50BMG)) {
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}
		if (!level.isClientSide() && level.getBlockEntity(pos) instanceof CramBlockEntity be) {
			int taken = be.load(stack.getCount());
			if (taken > 0) {
				if (!player.getAbilities().instabuild) {
					stack.shrink(taken);
				}
				level.playSound(null, pos, SoundEvents.CROSSBOW_LOADING_END.value(), SoundSource.BLOCKS, 1.0F, 1.2F);
			}
			status(player, be);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide() && level.getBlockEntity(pos) instanceof CramBlockEntity be) {
			if (!be.isOwner(player)) {
				player.sendOverlayMessage(Component.translatable("message.militarymod.cram_not_owner").withStyle(ChatFormatting.RED));
				return InteractionResult.SUCCESS;
			}
			if (player.isSecondaryUseActive()) {
				int n = be.unloadAll();
				giveRounds(player, (ServerLevel) level, n);
				level.playSound(null, pos, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.6F, 1.4F);
			} else {
				be.cycleMode();
				level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.8F, 1.2F);
			}
			status(player, be);
		}
		return InteractionResult.SUCCESS;
	}

	private static void giveRounds(Player player, ServerLevel level, int n) {
		while (n > 0) {
			ItemStack items = new ItemStack(ModItems.BULLET_50BMG, Math.min(64, n));
			n -= items.getCount();
			if (!player.getInventory().add(items)) {
				player.spawnAtLocation(level, items);
			}
		}
	}

	private static void status(Player player, CramBlockEntity be) {
		player.sendOverlayMessage(Component.translatable("message.militarymod.cram_status", be.ammo(), CramBlockEntity.CAPACITY,
			Component.translatable("message.militarymod.cram_mode." + be.mode())).withStyle(be.ammo() > 0 && be.mode() != CramBlockEntity.MODE_OFF ? ChatFormatting.GREEN : ChatFormatting.YELLOW));
	}

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (!level.isClientSide() && !player.getAbilities().instabuild && level.getBlockEntity(pos) instanceof CramBlockEntity be) {
			int n = be.unloadAll();
			while (n > 0) {
				int c = Math.min(64, n);
				Block.popResource(level, pos, new ItemStack(ModItems.BULLET_50BMG, c));
				n -= c;
			}
		}
		return super.playerWillDestroy(level, pos, state, player);
	}
}
