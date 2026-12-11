package de.militarymod.item;

import de.militarymod.entity.ArtilleryPieceEntity;
import de.militarymod.entity.ModEntities;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;

/** Sets a mortar or howitzer up on the ground, facing the way the player looks. */
public class ArtilleryPieceItem extends Item {
	private final ArtilleryPieceEntity.Type type;

	public ArtilleryPieceItem(ArtilleryPieceEntity.Type type, Item.Properties properties) {
		super(properties.stacksTo(1));
		this.type = type;
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		if (!(context.getLevel() instanceof ServerLevel level)) {
			return InteractionResult.SUCCESS;
		}
		BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
		ArtilleryPieceEntity gun = (type == ArtilleryPieceEntity.Type.MORTAR ? ModEntities.MORTAR : ModEntities.HOWITZER)
			.create(level, EntitySpawnReason.SPAWN_ITEM_USE);
		if (gun == null) {
			return InteractionResult.FAIL;
		}
		float yaw = context.getPlayer() != null ? context.getPlayer().getYRot() : 0.0F;
		gun.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0.0F);
		gun.setYBodyRot(yaw);
		gun.setYHeadRot(yaw);
		gun.setAimYaw(yaw);
		if (context.getPlayer() != null) {
			gun.setOwner(context.getPlayer().getUUID());
		}
		if (!level.noCollision(gun, gun.getBoundingBox())) {
			if (context.getPlayer() != null) {
				context.getPlayer().sendOverlayMessage(Component.translatable("message.militarymod.no_space").withStyle(ChatFormatting.RED));
			}
			return InteractionResult.FAIL;
		}
		level.addFreshEntity(gun);
		context.getItemInHand().consume(1, context.getPlayer());
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		String key = "tooltip.militarymod." + type.key();
		ModTooltips.add(builder, ModTooltips.brief(type.key(), (int) type.minRange, (int) type.maxRange), out -> {
			out.accept(Component.translatable(key + "1", (int) type.minRange, (int) type.maxRange).withStyle(ChatFormatting.GRAY));
			out.accept(Component.translatable(key + "2", type.capacity).withStyle(ChatFormatting.GRAY));
			out.accept(Component.translatable("tooltip.militarymod.artillery_hint").withStyle(ChatFormatting.DARK_GRAY));
		});
	}
}
