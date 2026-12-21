package de.militarymod.item;

import de.militarymod.entity.ParachuteEntity;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** A parachute pack: a right click while falling opens the parachute (the pack is packed again by itself, it only needs a moment). */
public class ParachutePackItem extends Item {
	private static final int COOLDOWN = 60;

	public ParachutePackItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!(level instanceof ServerLevel server)) {
			return InteractionResult.SUCCESS;
		}
		if (player.getCooldowns().isOnCooldown(player.getItemInHand(hand))) {
			return InteractionResult.FAIL;
		}
		if (player.onGround() || player.isPassenger() || player.isInWater() || player.getAbilities().flying) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.parachute_ground").withStyle(ChatFormatting.RED));
			return InteractionResult.FAIL;
		}
		if (ParachuteEntity.open(server, player)) {
			player.getCooldowns().addCooldown(player.getItemInHand(hand), COOLDOWN);
			return InteractionResult.SUCCESS;
		}
		return InteractionResult.FAIL;
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		ModTooltips.add(builder, ModTooltips.brief("parachute_pack"), out -> ModTooltips.numbered(out, "parachute_pack_hint", 3));
	}
}
