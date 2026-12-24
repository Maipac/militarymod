package de.militarymod.block;

import de.militarymod.economy.Shop;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** The quartermaster's crate: right click to spend the team's credits on equipment ({@link Shop}). */
public class SupplyTerminalBlock extends Block {
	public SupplyTerminalBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide() && player instanceof ServerPlayer sp) {
			level.playSound(null, pos, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 0.5F, 1.8F);
			Shop.send(sp, pos, true);
		}
		return InteractionResult.SUCCESS;
	}

	/** Still standing next to the terminal? */
	public static boolean usable(ServerPlayer player, BlockPos pos) {
		return player.blockPosition().closerThan(pos, 10.0) && player.level().getBlockState(pos).is(ModBlocks.SUPPLY_TERMINAL);
	}
}
