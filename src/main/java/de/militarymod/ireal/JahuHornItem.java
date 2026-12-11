package de.militarymod.ireal;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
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

/** Summons Big Jahu again (for a rematch). Works only in Ireal near the arena, and only while he is not alive. */
public class JahuHornItem extends Item {
	public JahuHornItem(Item.Properties properties) {
		super(properties.stacksTo(16));
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!(level instanceof ServerLevel server)) {
			return InteractionResult.SUCCESS;
		}
		if (!Ireal.isIreal(level)) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.jahu_horn_wrong_place").withStyle(ChatFormatting.RED));
			return InteractionResult.FAIL;
		}
		double dx = player.getX() - (Ireal.CENTER.getX() + 0.5);
		double dz = player.getZ() - (Ireal.CENTER.getZ() + 0.5);
		if (dx * dx + dz * dz > Ireal.HORN_RANGE * Ireal.HORN_RANGE) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.jahu_horn_wrong_place").withStyle(ChatFormatting.RED));
			return InteractionResult.FAIL;
		}
		if (Ireal.bossAlive(server)) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.jahu_horn_alive").withStyle(ChatFormatting.RED));
			return InteractionResult.FAIL;
		}
		Ireal.buildArenaIfMissing(server);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.RAID_HORN, SoundSource.PLAYERS, 4.0F, 0.8F);
		Ireal.summonBoss(server);
		player.getCooldowns().addCooldown(stack, 200);
		stack.consume(1, player);
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		builder.accept(Component.translatable("tooltip.militarymod.jahu_horn1").withStyle(ChatFormatting.GRAY));
		builder.accept(Component.translatable("tooltip.militarymod.jahu_horn2").withStyle(ChatFormatting.DARK_GRAY));
	}
}
