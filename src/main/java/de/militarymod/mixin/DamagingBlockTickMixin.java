package de.militarymod.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import de.militarymod.repair.Damage;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;

/** Fire eating a house and sand dropping into a crater count as damage, too. */
@Mixin({FireBlock.class, FallingBlock.class})
public abstract class DamagingBlockTickMixin {
	@WrapMethod(method = "tick")
	private void militarymod$damage(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, Operation<Void> tick) {
		Runnable change = () -> tick.call(state, level, pos, random);
		if ((Object) this instanceof FireBlock) {
			Damage.burn(change);
		} else {
			Damage.run(change);
		}
	}
}
