package de.militarymod.mixin;

import de.militarymod.repair.Damage;
import de.militarymod.repair.Repairs;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * A mine, torch or carpet that loses its ground in a fight pops off without an explosion hitting it: it is rebuilt like the
 * rest, so it must not also drop as an item.
 */
@Mixin(Block.class)
public abstract class BlockMixin {
	@ModifyVariable(method = "updateOrDestroy(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/BlockState;"
		+ "Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;II)V", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private static int militarymod$noDrops(int flags, BlockState state, BlockState next, LevelAccessor level, BlockPos pos) {
		boolean rebuilt = next.isAir() && Damage.active() && level instanceof ServerLevel server && Repairs.willRebuild(server, pos);
		return rebuilt ? flags | Block.UPDATE_SUPPRESS_DROPS : flags;
	}
}
