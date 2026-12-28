package de.militarymod.item;

import de.militarymod.ModComponents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * The server side of the night vision goggles: the switch is stored on the item, and while goggles that are switched on
 * sit on a player's head the player gets a hidden night vision effect.
 */
public final class NightVision {
	/** Longer than the 200 ticks below which the vanilla effect starts to flicker. */
	private static final int DURATION = 300;

	private NightVision() {}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(NightVision::tick);
	}

	/** The key was pressed: flips the goggles the player wears. */
	public static void toggle(ServerPlayer player) {
		if (player.isSpectator() || !player.isAlive()) {
			return;
		}
		ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
		if (!ProtectiveGear.hasGoggles(head)) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.night_vision_missing").withStyle(ChatFormatting.RED));
			return;
		}
		boolean on = !ProtectiveGear.gogglesOn(head);
		head.set(ModComponents.NVG_ON, on);
		apply(player, on);
		player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.PLAYERS,
			0.5F, on ? 1.8F : 0.9F);
		player.sendOverlayMessage(Component.translatable(on ? "message.militarymod.night_vision_on" : "message.militarymod.night_vision_off")
			.withStyle(on ? ChatFormatting.GREEN : ChatFormatting.GRAY));
	}

	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % 10 != 0) {
			return;
		}
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			apply(player, ProtectiveGear.gogglesOn(player.getItemBySlot(EquipmentSlot.HEAD)));
		}
	}

	private static void apply(ServerPlayer player, boolean on) {
		MobEffectInstance current = player.getEffect(MobEffects.NIGHT_VISION);
		if (on) {
			if (current == null || isOurs(current) && current.getDuration() < DURATION - 40) {
				player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, DURATION, 0, true, false, false));
			}
		} else if (current != null && isOurs(current)) {
			player.removeEffect(MobEffects.NIGHT_VISION);
		}
	}

	/** Our effect is ambient and invisible without an icon; a potion or a beacon is not, and stays. */
	private static boolean isOurs(MobEffectInstance effect) {
		return effect.isAmbient() && !effect.isVisible() && !effect.showIcon() && !effect.isInfiniteDuration()
			&& effect.getDuration() <= DURATION;
	}
}
