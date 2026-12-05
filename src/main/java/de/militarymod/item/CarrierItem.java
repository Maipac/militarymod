package de.militarymod.item;

import de.militarymod.structure.CarrierBuilder;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Right-click on open water: an aircraft carrier is launched in front of you. */
public class CarrierItem extends Item {
	public CarrierItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
		if (hit.getType() != HitResult.Type.BLOCK || !level.getFluidState(hit.getBlockPos()).is(FluidTags.WATER)) {
			if (!level.isClientSide()) {
				player.sendOverlayMessage(Component.translatable("message.militarymod.carrier_needs_water").withStyle(ChatFormatting.RED));
			}
			return InteractionResult.FAIL;
		}
		if (!(level instanceof ServerLevel server)) {
			return InteractionResult.SUCCESS;
		}
		Direction facing = player.getDirection();
		// the stern starts a few blocks in front of the player
		BlockPos origin = hit.getBlockPos().above().relative(facing, -CarrierBuilder.STERN + 6);
		if (!enoughWater(server, origin, facing)) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.carrier_needs_water").withStyle(ChatFormatting.RED));
			return InteractionResult.FAIL;
		}
		CarrierBuilder.build(origin, facing, (pos, state) -> server.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
		server.playSound(null, origin, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 3.0F, 0.5F);
		server.playSound(null, player.blockPosition(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.BLOCKS, 2.0F, 0.6F);
		player.sendOverlayMessage(Component.translatable("message.militarymod.carrier_launched").withStyle(ChatFormatting.GREEN));
		player.getItemInHand(hand).consume(1, player);
		return InteractionResult.SUCCESS;
	}

	/** The whole hull outline needs water at least 4 blocks deep, and no land sticking out. */
	private static boolean enoughWater(ServerLevel level, BlockPos origin, Direction facing) {
		for (int f = CarrierBuilder.STERN; f <= CarrierBuilder.BOW; f += 4) {
			for (int r = -8; r <= 8; r += 4) {
				BlockPos surface = CarrierBuilder.local(origin, facing, f, -1, r);
				if (!level.isLoaded(surface)) {
					return false;
				}
				for (int d = 0; d < 4; d++) {
					if (!level.getFluidState(surface.below(d)).is(FluidTags.WATER)) {
						return false;
					}
				}
				for (int y = 1; y <= 8; y++) {
					if (level.getBlockState(surface.above(y)).isSolid()) {
						return false;
					}
				}
			}
		}
		return true;
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		builder.accept(Component.translatable("tooltip.militarymod.carrier_hint1").withStyle(ChatFormatting.GRAY));
		builder.accept(Component.translatable("tooltip.militarymod.carrier_hint2").withStyle(ChatFormatting.DARK_GRAY));
	}
}
