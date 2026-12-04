package de.militarymod.item;

import de.militarymod.entity.GrenadeEntity;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class GrenadeItem extends Item {
	public GrenadeItem(Item.Properties properties) {
		super(properties.stacksTo(16));
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIPWIRE_CLICK_ON, SoundSource.PLAYERS, 1.0F, 1.5F);
		if (!level.isClientSide()) {
			GrenadeEntity grenade = new GrenadeEntity(level, player);
			grenade.shootFromRotation(player, player.getXRot(), player.getYRot(), -5.0F, 1.1F, 1.0F);
			level.addFreshEntity(grenade);
		}
		player.getCooldowns().addCooldown(stack, 20);
		stack.consume(1, player);
		return InteractionResult.SUCCESS;
	}
}
