package de.militarymod.item;

import de.militarymod.entity.ConvoyVehicleEntity;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;

/** The item form of a convoy vehicle: right-click the ground to set it up, sneak + empty hand on the vehicle packs it back. */
public class ConvoyItem extends Item {
	private final Supplier<EntityType<? extends ConvoyVehicleEntity>> type;
	private final String key;

	public ConvoyItem(Item.Properties properties, Supplier<EntityType<? extends ConvoyVehicleEntity>> type, String key) {
		super(properties.stacksTo(1));
		this.type = type;
		this.key = key;
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		if (!(context.getLevel() instanceof ServerLevel level)) {
			return InteractionResult.SUCCESS;
		}
		BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
		ConvoyVehicleEntity vehicle = type.get().create(level, EntitySpawnReason.SPAWN_ITEM_USE);
		if (vehicle == null) {
			return InteractionResult.FAIL;
		}
		float yaw = context.getPlayer() != null ? context.getPlayer().getYRot() : 0.0F;
		vehicle.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0.0F);
		vehicle.setYBodyRot(yaw);
		vehicle.setYHeadRot(yaw);
		if (!level.noCollision(vehicle, vehicle.getBoundingBox())) {
			if (context.getPlayer() != null) {
				context.getPlayer().sendOverlayMessage(Component.translatable("message.militarymod.no_space").withStyle(ChatFormatting.RED));
			}
			return InteractionResult.FAIL;
		}
		if (context.getPlayer() != null) {
			vehicle.setOwner(context.getPlayer().getUUID());
		}
		level.addFreshEntity(vehicle);
		context.getItemInHand().consume(1, context.getPlayer());
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		ModTooltips.add(builder, ModTooltips.brief("convoy." + key), out -> {
			out.accept(Component.translatable("tooltip.militarymod.convoy." + key + ".1").withStyle(ChatFormatting.GRAY));
			out.accept(Component.translatable("tooltip.militarymod.convoy." + key + ".2").withStyle(ChatFormatting.GRAY));
			out.accept(Component.translatable("tooltip.militarymod.convoy.common").withStyle(ChatFormatting.DARK_GRAY));
		});
	}
}
