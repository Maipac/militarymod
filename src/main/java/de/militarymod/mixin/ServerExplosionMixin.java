package de.militarymod.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import de.militarymod.repair.Damage;
import de.militarymod.repair.Repairs;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Every explosion is damage that gets repaired, and what comes back does not also drop as an item. */
@Mixin(ServerExplosion.class)
public abstract class ServerExplosionMixin {
	@WrapMethod(method = "explode")
	private int militarymod$damage(Operation<Integer> explode) {
		return Damage.call(explode::call);
	}

	@WrapOperation(method = "interactWithBlocks", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/level/block/state/BlockState;onExplosionHit(Lnet/minecraft/server/level/ServerLevel;"
			+ "Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/Explosion;Ljava/util/function/BiConsumer;)V"))
	private void militarymod$noDrops(BlockState state, ServerLevel level, BlockPos pos, Explosion explosion,
		BiConsumer<ItemStack, BlockPos> drops, Operation<Void> hit) {
		BiConsumer<ItemStack, BlockPos> nothing = (stack, at) -> {};
		hit.call(state, level, pos, explosion, Repairs.willRebuild(level, pos) ? nothing : drops);
	}
}
