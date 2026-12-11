package de.militarymod.item;

import de.militarymod.entity.ShipEntity;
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

/** Right-click on open water to put a warship into the sea. */
public class ShipItem extends Item {
	private final ShipEntity.Type type;

	public ShipItem(ShipEntity.Type type, Item.Properties properties) {
		super(properties.stacksTo(1));
		this.type = type;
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
		ShipEntity ship = type.entity().create(server, EntitySpawnReason.SPAWN_ITEM_USE);
		if (ship == null) {
			return InteractionResult.FAIL;
		}
		BlockPos water = hit.getBlockPos();
		// the ship slides in a little ahead of the player so that it does not land on top of them
		double x = water.getX() + 0.5;
		double z = water.getZ() + 0.5;
		double sea = water.getY() + level.getFluidState(water).getHeight(level, water);
		ship.snapTo(x, sea - ShipEntity.DRAFT, z, player.getYRot(), 0.0F);
		ship.setYBodyRot(player.getYRot());
		ship.setYHeadRot(player.getYRot());
		if (!ship.fitsHere()) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.ship_no_room", (int) type.length, (int) type.beam).withStyle(ChatFormatting.RED));
			return InteractionResult.FAIL;
		}
		ship.setOwner(player.getUUID());
		// a packed-up ship takes its room below the deck with it
		Integer room = player.getItemInHand(hand).get(de.militarymod.ModComponents.INTERIOR);
		if (room != null) {
			var plots = de.militarymod.ship.ShipInteriors.get(server.getServer());
			var plot = plots.plot(room);
			if (plot != null && plot.ship() == null && plot.type == type.ordinal()) {
				ship.setInteriorId(room);
				plots.attach(plot, ship.getUUID());
				plots.track(plot, server.dimension(), ship.position(), ship.getYRot());
			}
		}
		server.addFreshEntity(ship);
		server.playSound(null, x, sea, z, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.NEUTRAL, 3.0F, 0.6F);
		server.playSound(null, x, sea, z, SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, 2.0F, 0.5F);
		player.getItemInHand(hand).consume(1, player);
		player.sendOverlayMessage(Component.translatable("message.militarymod.ship_launched_ok", ship.getName()).withStyle(ChatFormatting.GREEN));
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		ModTooltips.add(builder, ModTooltips.brief("ship_" + type.key()), out -> {
			out.accept(Component.translatable("tooltip.militarymod.ship_" + type.key() + "_hint1").withStyle(ChatFormatting.GRAY));
			out.accept(Component.translatable("tooltip.militarymod.ship_" + type.key() + "_hint2").withStyle(ChatFormatting.GRAY));
			out.accept(Component.translatable("tooltip.militarymod.ship_hint3").withStyle(ChatFormatting.DARK_GRAY));
			out.accept(Component.translatable("tooltip.militarymod.ship_hint4").withStyle(ChatFormatting.DARK_GRAY));
		});
	}
}
