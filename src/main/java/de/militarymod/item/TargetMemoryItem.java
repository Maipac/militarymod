package de.militarymod.item;

import de.militarymod.ModComponents;
import de.militarymod.network.ModNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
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
import org.jspecify.annotations.Nullable;

/**
 * Target memory: a data drive that never picks a target itself. The selectors (radar station, radar vehicle,
 * satellite terminal, spy plane and strike fighter radar, recon drone, recon jeep, laser designator) copy a
 * target onto it; every firing platform (missile consoles, missile truck, artillery, howitzer, cruiser) takes
 * the stored target over by itself as soon as someone who carries the drive uses it.
 */
public class TargetMemoryItem extends Item {
	public TargetMemoryItem(Properties properties) {
		super(properties.stacksTo(1));
	}

	// ------------------------------------------------------------------ finding the drive

	/** Every stack the player carries, hands first: main hand, offhand, then the inventory. */
	private static Iterable<ItemStack> carried(Player player) {
		java.util.List<ItemStack> all = new java.util.ArrayList<>();
		all.add(player.getMainHandItem());
		all.add(player.getOffhandItem());
		all.addAll(player.getInventory().getNonEquipmentItems());
		return all;
	}

	/** The drive to write a new target onto: the one in hand, otherwise an empty one, otherwise any. */
	public static @Nullable ItemStack findForStore(Player player) {
		if (player.getMainHandItem().is(ModItems.TARGET_MEMORY)) {
			return player.getMainHandItem();
		}
		if (player.getOffhandItem().is(ModItems.TARGET_MEMORY)) {
			return player.getOffhandItem();
		}
		ItemStack fallback = null;
		for (ItemStack s : player.getInventory().getNonEquipmentItems()) {
			if (!s.is(ModItems.TARGET_MEMORY)) {
				continue;
			}
			if (!s.has(ModComponents.TARGET)) {
				return s;
			}
			if (fallback == null) {
				fallback = s;
			}
		}
		return fallback;
	}

	/** The target stored on the drive the player carries (the one in hand wins), or null. */
	public static @Nullable BlockPos target(Player player) {
		for (ItemStack s : carried(player)) {
			if (s.is(ModItems.TARGET_MEMORY) && s.has(ModComponents.TARGET)) {
				return s.get(ModComponents.TARGET);
			}
		}
		return null;
	}

	public static boolean carries(Player player) {
		return findForStore(player) != null;
	}

	// ------------------------------------------------------------------ writing

	/**
	 * Writes {@code target} onto the player's drive. Returns false when the player carries none (nothing is said then,
	 * the caller words the failure).
	 */
	public static boolean store(ServerPlayer player, BlockPos target) {
		return store(player, target, true);
	}

	/** Like {@link #store(ServerPlayer, BlockPos)}; {@code sound} false when the caller plays its own confirmation. */
	public static boolean store(ServerPlayer player, BlockPos target, boolean sound) {
		ItemStack drive = findForStore(player);
		if (drive == null) {
			return false;
		}
		drive.set(ModComponents.TARGET, target.immutable());
		player.getInventory().setChanged();
		if (sound) {
			player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.8F, 1.8F);
		}
		return true;
	}

	/** "Target stored" message with the distance from the player. */
	public static Component storedMessage(ServerPlayer player, BlockPos target) {
		int dist = (int) Math.sqrt(Math.pow(target.getX() + 0.5 - player.getX(), 2) + Math.pow(target.getZ() + 0.5 - player.getZ(), 2));
		return Component.translatable("message.militarymod.memory_stored", target.getX(), target.getY(), target.getZ(), dist).withStyle(ChatFormatting.GREEN);
	}

	public static Component missingMessage() {
		return Component.translatable("message.militarymod.memory_missing").withStyle(ChatFormatting.RED);
	}

	/** Stores and tells the player how it went (action bar, and inside an open radar or satellite screen). */
	public static boolean storeAndSay(ServerPlayer player, BlockPos target) {
		if (store(player, target)) {
			report(player, storedMessage(player, target), true);
			return true;
		}
		report(player, missingMessage(), false);
		return false;
	}

	/** An answer to a transfer: action bar, plus the status line of the screen the player may have open (it covers the action bar). */
	public static void report(ServerPlayer player, Component message, boolean ok) {
		player.sendOverlayMessage(message.copy().withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.RED));
		ServerPlayNetworking.send(player, new ModNetworking.SatelliteStatusPayload(message, ok));
	}

	// ------------------------------------------------------------------ the item itself

	/** Right-click shows what is stored, sneak + right-click wipes the drive. */
	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		BlockPos t = stack.get(ModComponents.TARGET);
		if (player.isSecondaryUseActive()) {
			if (t != null) {
				stack.remove(ModComponents.TARGET);
				level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.8F, 0.8F);
				player.sendOverlayMessage(Component.translatable("message.militarymod.memory_cleared").withStyle(ChatFormatting.YELLOW));
			}
		} else if (t != null) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.memory_shown", t.getX(), t.getY(), t.getZ()).withStyle(ChatFormatting.GREEN));
		} else {
			player.sendOverlayMessage(Component.translatable("message.militarymod.memory_empty").withStyle(ChatFormatting.GRAY));
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		BlockPos t = stack.get(ModComponents.TARGET);
		if (t != null) {
			builder.accept(Component.translatable("tooltip.militarymod.target_memory.target", t.getX(), t.getY(), t.getZ()).withStyle(ChatFormatting.GREEN));
		} else {
			builder.accept(Component.translatable("tooltip.militarymod.target_memory.none").withStyle(ChatFormatting.GRAY));
		}
		ModTooltips.add(builder, ModTooltips.brief("target_memory"), out -> ModTooltips.numbered(out, "target_memory", 4));
	}
}
