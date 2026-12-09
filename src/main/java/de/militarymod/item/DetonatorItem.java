package de.militarymod.item;

import de.militarymod.ModComponents;
import de.militarymod.block.C4Block;
import de.militarymod.block.ClaymoreBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Radio detonator. C4 and claymores placed while it is in the inventory are wired to it. Right-click sets off every
 * wired charge in range (they are gone from the list afterwards); sneak + right-click cuts all wires.
 */
public class DetonatorItem extends Item {
	/** Radio range in blocks. */
	public static final int RANGE = 256;

	public DetonatorItem(Item.Properties properties) {
		super(properties.stacksTo(1));
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!(level instanceof ServerLevel server)) {
			return InteractionResult.SUCCESS;
		}
		List<GlobalPos> charges = Detonators.charges(stack);
		if (player.isSecondaryUseActive()) {
			stack.remove(ModComponents.CHARGES);
			player.sendOverlayMessage(Component.translatable("message.militarymod.detonator_cleared").withStyle(ChatFormatting.YELLOW));
			return InteractionResult.SUCCESS;
		}
		if (charges.isEmpty()) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.detonator_none").withStyle(ChatFormatting.RED));
			return InteractionResult.SUCCESS;
		}
		List<GlobalPos> keep = new ArrayList<>();
		int fired = 0;
		for (GlobalPos g : charges) {
			if (!g.dimension().equals(server.dimension())) {
				keep.add(g); // in another dimension: the signal does not get through, the wire stays
				continue;
			}
			if (!server.isLoaded(g.pos()) || g.pos().distSqr(player.blockPosition()) > (double) RANGE * RANGE) {
				keep.add(g);
				continue;
			}
			BlockState state = server.getBlockState(g.pos());
			if (state.getBlock() instanceof C4Block) {
				C4Block.detonate(server, g.pos());
				fired++;
			} else if (state.getBlock() instanceof ClaymoreBlock) {
				ClaymoreBlock.fire(server, g.pos(), true);
				fired++;
			} // else: the charge is gone already (defused or destroyed): forget it
		}
		if (keep.isEmpty()) {
			stack.remove(ModComponents.CHARGES);
		} else {
			stack.set(ModComponents.CHARGES, List.copyOf(keep));
		}
		server.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.LEVER_CLICK, SoundSource.PLAYERS, 1.0F, 1.6F);
		player.getCooldowns().addCooldown(stack, 10);
		player.sendOverlayMessage(Component.translatable(fired > 0 ? "message.militarymod.detonator_fired" : "message.militarymod.detonator_out_of_range", fired, keep.size())
			.withStyle(fired > 0 ? ChatFormatting.GREEN : ChatFormatting.RED));
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		builder.accept(Component.translatable("tooltip.militarymod.detonator.linked", Detonators.charges(stack).size(), Detonators.MAX_CHARGES).withStyle(ChatFormatting.GREEN));
		builder.accept(Component.translatable("tooltip.militarymod.detonator1").withStyle(ChatFormatting.GRAY));
		builder.accept(Component.translatable("tooltip.militarymod.detonator2").withStyle(ChatFormatting.DARK_GRAY));
	}
}
