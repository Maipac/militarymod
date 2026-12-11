package de.militarymod.item;

import de.militarymod.ModComponents;
import java.util.function.Consumer;
import java.util.function.Supplier;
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

/** A magazine holds loose rounds. Right-click (or R) fills it from the inventory. */
public class MagazineItem extends Item implements Reloadable {
	private final int capacity;
	private final Supplier<Item> ammo;

	public MagazineItem(int capacity, Supplier<Item> ammo, Item.Properties properties) {
		super(properties.stacksTo(16).component(ModComponents.AMMO, 0));
		this.capacity = capacity;
		this.ammo = ammo;
	}

	public int capacity() {
		return capacity;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level instanceof ServerLevel server) {
			reload(server, player, stack);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void reload(ServerLevel level, Player player, ItemStack stack) {
		// Only one magazine at a time: split a stack so the filled one gets its own slot.
		ItemStack mag = stack;
		if (stack.getCount() > 1) {
			mag = stack.split(1);
		}
		int have = GunItem.ammo(mag);
		int missing = capacity - have;
		int taken = missing <= 0 ? 0 : (player.getAbilities().instabuild ? missing : AmmoHelper.take(player, ammo.get(), missing));
		if (taken > 0) {
			mag.set(ModComponents.AMMO, have + taken);
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARMOR_EQUIP_IRON, SoundSource.PLAYERS, 0.8F, 1.6F);
		} else if (missing > 0) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.no_ammo", ammo.get().getDefaultInstance().getHoverName()).withStyle(ChatFormatting.RED));
		}
		if (mag != stack && !player.getInventory().add(mag)) {
			player.spawnAtLocation(level, mag);
		}
		player.sendOverlayMessage(Component.translatable("message.militarymod.magazine", GunItem.ammo(mag), capacity).withStyle(ChatFormatting.GRAY));
	}

	@Override
	public boolean isBarVisible(ItemStack stack) {
		return true;
	}

	@Override
	public int getBarWidth(ItemStack stack) {
		return Math.round(13.0F * GunItem.ammo(stack) / capacity);
	}

	@Override
	public int getBarColor(ItemStack stack) {
		return 0xE0C040;
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		builder.accept(Component.translatable("tooltip.militarymod.ammo", GunItem.ammo(stack), capacity).withStyle(ChatFormatting.GOLD));
		ModTooltips.add(builder, null, out -> {
			out.accept(Component.translatable("tooltip.militarymod.uses", ammo.get().getDefaultInstance().getHoverName()).withStyle(ChatFormatting.DARK_GRAY));
			out.accept(Component.translatable("tooltip.militarymod.fill_hint").withStyle(ChatFormatting.DARK_GRAY));
		});
	}
}
