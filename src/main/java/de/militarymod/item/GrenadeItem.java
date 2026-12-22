package de.militarymod.item;

import de.militarymod.entity.GrenadeEntity;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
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

public class GrenadeItem extends Item {
	private final java.util.function.BiFunction<Level, Player, GrenadeEntity> factory;

	public GrenadeItem(Item.Properties properties) {
		this(properties, GrenadeEntity::new);
	}

	public GrenadeItem(Item.Properties properties, java.util.function.BiFunction<Level, Player, GrenadeEntity> factory) {
		super(properties.stacksTo(16));
		this.factory = factory;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIPWIRE_CLICK_ON, SoundSource.PLAYERS, 1.0F, 1.5F);
		if (!level.isClientSide()) {
			GrenadeEntity grenade = factory.apply(level, player);
			grenade.shootFromRotation(player, player.getXRot(), player.getYRot(), -5.0F, 1.1F, 1.0F);
			level.addFreshEntity(grenade);
		}
		player.getCooldowns().addCooldown(stack, 20);
		stack.consume(1, player);
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		if (stack.is(ModItems.SMOKE_GRENADE)) {
			ModTooltips.add(builder, ModTooltips.brief("smoke_grenade"), out -> ModTooltips.numbered(out, "smoke_grenade", 2));
		}
		if (stack.is(ModItems.FLASHBANG)) {
			ModTooltips.add(builder, ModTooltips.brief("flashbang"), out -> ModTooltips.numbered(out, "flashbang", 1));
		}
	}
}
