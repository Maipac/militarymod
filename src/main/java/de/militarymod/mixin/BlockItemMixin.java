package de.militarymod.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import de.militarymod.repair.Damage;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import org.spongepowered.asm.mixin.Mixin;

/** What a player puts down is theirs: the repairs leave it alone. */
@Mixin(BlockItem.class)
public abstract class BlockItemMixin {
	@WrapMethod(method = "place")
	private InteractionResult militarymod$own(BlockPlaceContext context, Operation<InteractionResult> place) {
		if (!(context.getPlayer() instanceof ServerPlayer)) {
			return place.call(context);
		}
		return Damage.building(() -> place.call(context));
	}
}
