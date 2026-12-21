package de.militarymod.item;

import de.militarymod.entity.SeaMineEntity;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Right-click on the water to lay a sea mine there; it hangs just below the surface and arms itself after a few seconds. */
public class SeaMineItem extends Item {
	public SeaMineItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
		if (hit.getType() != HitResult.Type.BLOCK || !level.getFluidState(hit.getBlockPos()).is(FluidTags.WATER)) {
			if (!level.isClientSide()) {
				player.sendOverlayMessage(Component.translatable("message.militarymod.mine_needs_water").withStyle(ChatFormatting.RED));
			}
			return InteractionResult.FAIL;
		}
		if (!(level instanceof ServerLevel server)) {
			return InteractionResult.SUCCESS;
		}
		BlockPos water = hit.getBlockPos();
		while (level.getFluidState(water.above()).is(FluidTags.WATER) && water.getY() < level.getMaxY()) {
			water = water.above();
		}
		double sea = water.getY() + level.getFluidState(water).getHeight(level, water);
		SeaMineEntity mine = SeaMineEntity.place(server, water.getX() + 0.5, sea, water.getZ() + 0.5, player.getUUID());
		if (mine == null) {
			return InteractionResult.FAIL;
		}
		player.getItemInHand(hand).consume(1, player);
		player.sendOverlayMessage(Component.translatable("message.militarymod.mine_laid").withStyle(ChatFormatting.GREEN));
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		ModTooltips.add(builder, ModTooltips.brief("sea_mine"), out -> ModTooltips.numbered(out, "sea_mine.", 4));
	}
}
