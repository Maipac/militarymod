package de.militarymod.item;

import de.militarymod.entity.FighterJetEntity;
import de.militarymod.entity.ModEntities;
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

public class JetItem extends Item {
	private final Supplier<EntityType<? extends FighterJetEntity>> type;
	private final String tooltip;
	private final int tooltipLines;

	public JetItem(Item.Properties properties) {
		this(() -> ModEntities.FIGHTER_JET, "jet", 4, properties);
	}

	public JetItem(Supplier<EntityType<? extends FighterJetEntity>> type, String tooltip, int tooltipLines, Item.Properties properties) {
		super(properties.stacksTo(1));
		this.type = type;
		this.tooltip = tooltip;
		this.tooltipLines = tooltipLines;
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		if (!(context.getLevel() instanceof ServerLevel level)) {
			return InteractionResult.SUCCESS;
		}
		BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
		FighterJetEntity jet = type.get().create(level, EntitySpawnReason.SPAWN_ITEM_USE);
		if (jet == null) {
			return InteractionResult.FAIL;
		}
		float yaw = context.getPlayer() != null ? context.getPlayer().getYRot() : 0.0F;
		jet.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0.0F);
		jet.setYBodyRot(yaw);
		jet.setYHeadRot(yaw);
		if (!level.noCollision(jet, jet.getBoundingBox())) {
			if (context.getPlayer() != null) {
				context.getPlayer().sendOverlayMessage(Component.translatable("message.militarymod.no_space").withStyle(ChatFormatting.RED));
			}
			return InteractionResult.FAIL;
		}
		level.addFreshEntity(jet);
		context.getItemInHand().consume(1, context.getPlayer());
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		for (int i = 1; i <= tooltipLines; i++) {
			builder.accept(Component.translatable("tooltip.militarymod." + tooltip + "_hint" + i).withStyle(i == tooltipLines ? ChatFormatting.DARK_GRAY : ChatFormatting.GRAY));
		}
	}
}
