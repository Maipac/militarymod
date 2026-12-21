package de.militarymod.item;

import de.militarymod.entity.ModEntities;
import de.militarymod.entity.SubmarineEntity;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Right-click on deep, open water to put the ballistic missile submarine into the sea. */
public class SubmarineItem extends Item {
	public SubmarineItem(Item.Properties properties) {
		super(properties.stacksTo(1));
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
		if (hit.getType() != HitResult.Type.BLOCK || !level.getFluidState(hit.getBlockPos()).is(FluidTags.WATER)) {
			if (!level.isClientSide()) {
				player.sendOverlayMessage(Component.translatable("message.militarymod.ship_needs_water").withStyle(ChatFormatting.RED));
			}
			return InteractionResult.FAIL;
		}
		if (!(level instanceof ServerLevel server)) {
			return InteractionResult.SUCCESS;
		}
		SubmarineEntity sub = ModEntities.SUBMARINE.create(server, EntitySpawnReason.SPAWN_ITEM_USE);
		if (sub == null) {
			return InteractionResult.FAIL;
		}
		// a hit deep in the water (swimming, a flooded hole) still puts the boat on the surface above it
		BlockPos water = hit.getBlockPos();
		while (level.getFluidState(water.above()).is(FluidTags.WATER) && water.getY() < level.getMaxY()) {
			water = water.above();
		}
		double x = water.getX() + 0.5;
		double z = water.getZ() + 0.5;
		double sea = water.getY() + level.getFluidState(water).getHeight(level, water);
		// it floats trimmed up: the top of the hull stays dry
		sub.snapTo(x, sea - SubmarineEntity.SURFACE_DRAFT, z, player.getYRot(), 0.0F);
		sub.setYBodyRot(player.getYRot());
		sub.setYHeadRot(player.getYRot());
		if (!sub.fitsHere()) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.sub_no_room", (int) SubmarineEntity.LENGTH, (int) SubmarineEntity.BEAM,
				(int) Math.ceil(SubmarineEntity.SURFACE_DRAFT)).withStyle(ChatFormatting.RED));
			return InteractionResult.FAIL;
		}
		sub.setOwner(player.getUUID());
		server.addFreshEntity(sub);
		server.playSound(null, x, sea, z, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.NEUTRAL, 3.0F, 0.5F);
		server.playSound(null, x, sea, z, SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, 2.0F, 0.4F);
		player.getItemInHand(hand).consume(1, player);
		player.sendOverlayMessage(Component.translatable("message.militarymod.ship_launched_ok", sub.getName()).withStyle(ChatFormatting.GREEN));
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		ModTooltips.add(builder, ModTooltips.brief("submarine"), out -> {
			out.accept(Component.translatable("tooltip.militarymod.submarine.1").withStyle(ChatFormatting.GRAY));
			out.accept(Component.translatable("tooltip.militarymod.submarine.2").withStyle(ChatFormatting.GRAY));
			out.accept(Component.translatable("tooltip.militarymod.submarine.3").withStyle(ChatFormatting.GRAY));
			out.accept(Component.translatable("tooltip.militarymod.submarine.4").withStyle(ChatFormatting.DARK_GRAY));
		});
	}
}
