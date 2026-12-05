package de.militarymod.block;

import de.militarymod.ModComponents;
import de.militarymod.item.ModItems;
import de.militarymod.missile.SatelliteNetwork;
import de.militarymod.missile.SatelliteScanner;
import de.militarymod.network.ModNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;

/** Ground station for the spy satellites: request a reconnaissance image of any place in the world. */
public class SatelliteTerminalBlock extends Block {
	public static final int MAX_DISTANCE = 30000;

	public SatelliteTerminalBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide() && player instanceof ServerPlayer sp) {
			int sats = SatelliteNetwork.get(sp.level().getServer()).satellites();
			if (sats <= 0) {
				sp.sendOverlayMessage(Component.translatable("message.militarymod.no_satellite").withStyle(ChatFormatting.RED));
				level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.8F, 0.6F);
				return InteractionResult.SUCCESS;
			}
			level.playSound(null, pos, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 0.6F, 1.6F);
			ServerPlayNetworking.send(sp, new ModNetworking.OpenSatellitePayload(pos, sats, sp.getBlockX(), sp.getBlockZ()));
		}
		return InteractionResult.SUCCESS;
	}

	public static void handleAction(ServerPlayer player, BlockPos pos, int action, int x, int z, int scale) {
		if (!player.blockPosition().closerThan(pos, 10.0) || !player.level().getBlockState(pos).is(ModBlocks.SATELLITE_TERMINAL)) {
			return;
		}
		if (SatelliteNetwork.get(player.level().getServer()).satellites() <= 0) {
			feedback(player, Component.translatable("message.militarymod.no_satellite"), false);
			return;
		}
		if (Math.abs(x - pos.getX()) > MAX_DISTANCE || Math.abs(z - pos.getZ()) > MAX_DISTANCE) {
			feedback(player, Component.translatable("message.militarymod.satellite_too_far", MAX_DISTANCE), false);
			return;
		}
		if (action == ModNetworking.SAT_SCAN) {
			if (SatelliteScanner.busy(player)) {
				feedback(player, Component.translatable("message.militarymod.satellite_busy"), false);
				return;
			}
			SatelliteScanner.start(player, x, z, scale);
			player.level().playSound(null, pos, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 1.0F, 1.8F);
		} else if (action == ModNetworking.SAT_DESIGNATE) {
			ServerLevel level = (ServerLevel) player.level();
			int y = level.hasChunk(x >> 4, z >> 4) ? level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) : level.getSeaLevel();
			BlockPos target = new BlockPos(x, y, z);
			ItemStack designator = findDesignator(player);
			if (designator == null) {
				feedback(player, Component.translatable("message.militarymod.satellite_no_designator"), false);
				return;
			}
			designator.set(ModComponents.TARGET, target);
			player.getInventory().setChanged();
			feedback(player, Component.translatable("message.militarymod.satellite_designated", x, z), true);
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.8F, 1.8F);
		}
	}

	/** The screen covers the action bar, so results are also shown inside the satellite screen. */
	private static void feedback(ServerPlayer player, Component message, boolean ok) {
		player.sendOverlayMessage(message.copy().withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.RED));
		ServerPlayNetworking.send(player, new ModNetworking.SatelliteStatusPayload(message, ok));
	}

	private static ItemStack findDesignator(Player player) {
		if (player.getMainHandItem().is(ModItems.TARGET_DESIGNATOR)) {
			return player.getMainHandItem();
		}
		for (ItemStack s : player.getInventory().getNonEquipmentItems()) {
			if (s.is(ModItems.TARGET_DESIGNATOR)) {
				return s;
			}
		}
		if (player.getOffhandItem().is(ModItems.TARGET_DESIGNATOR)) {
			return player.getOffhandItem();
		}
		return null;
	}
}
