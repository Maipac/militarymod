package de.militarymod.item;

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
import net.minecraft.world.phys.HitResult;

/** Field radio: calls in a rocket-artillery salvo on the block you look at. */
public class ArtilleryRadioItem extends Item {
	public static final int SALVO = 6;
	public static final double RANGE = 256.0;
	public static final int COOLDOWN = 600;

	public ArtilleryRadioItem(Item.Properties properties) {
		super(properties.stacksTo(1));
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!(level instanceof ServerLevel server)) {
			return InteractionResult.CONSUME;
		}
		HitResult hit = player.pick(RANGE, 1.0F, false);
		if (hit.getType() == HitResult.Type.MISS) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.no_target").withStyle(ChatFormatting.RED));
			return InteractionResult.FAIL;
		}
		int rockets = player.getAbilities().instabuild ? SALVO : AmmoHelper.take(player, ModItems.ARTILLERY_ROCKET, SALVO);
		if (rockets <= 0) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.no_ammo", ModItems.ARTILLERY_ROCKET.getDefaultInstance().getHoverName()).withStyle(ChatFormatting.RED));
			return InteractionResult.FAIL;
		}
		ArtilleryStrikes.schedule(server, hit.getLocation(), player, rockets);
		player.getCooldowns().addCooldown(stack, COOLDOWN);
		server.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NOTE_BLOCK_BIT, SoundSource.PLAYERS, 1.0F, 1.2F);
		var p = hit.getLocation();
		player.sendSystemMessage(Component.translatable("message.militarymod.strike_confirmed", rockets,
			(int) p.x, (int) p.y, (int) p.z, ArtilleryStrikes.DELAY / 20).withStyle(ChatFormatting.GOLD));
		return InteractionResult.CONSUME;
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		builder.accept(Component.translatable("tooltip.militarymod.radio_hint", SALVO).withStyle(ChatFormatting.GRAY));
		builder.accept(Component.translatable("tooltip.militarymod.uses", ModItems.ARTILLERY_ROCKET.getDefaultInstance().getHoverName()).withStyle(ChatFormatting.DARK_GRAY));
	}
}
