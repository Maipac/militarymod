package de.militarymod.item;

import de.militarymod.ModSounds;
import de.militarymod.entity.DroneEntity;
import de.militarymod.entity.ModEntities;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Launches a drone in front of the player, who immediately looks through its camera. */
public class DroneItem extends Item {
	private final boolean kamikaze;

	public DroneItem(boolean kamikaze, Properties properties) {
		super(properties.stacksTo(4));
		this.kamikaze = kamikaze;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer sp)) {
			return InteractionResult.SUCCESS;
		}
		EntityType<DroneEntity> type = kamikaze ? ModEntities.KAMIKAZE_DRONE : ModEntities.RECON_DRONE;
		DroneEntity drone = type.create(server, EntitySpawnReason.SPAWN_ITEM_USE);
		if (drone == null) {
			return InteractionResult.FAIL;
		}
		Vec3 pos = player.getEyePosition().add(player.getLookAngle().scale(1.2));
		drone.snapTo(pos.x, pos.y - 0.2, pos.z, player.getYRot(), 0.0F);
		if (!server.noCollision(drone, drone.getBoundingBox())) {
			sp.sendOverlayMessage(Component.translatable("message.militarymod.no_space").withStyle(ChatFormatting.RED));
			return InteractionResult.FAIL;
		}
		drone.setOwner(player.getUUID());
		drone.initBattery();
		server.addFreshEntity(drone);
		server.playSound(null, pos.x, pos.y, pos.z, kamikaze ? ModSounds.DRONE_ENGINE_START : ModSounds.DRONE_SPIN_UP, SoundSource.NEUTRAL, kamikaze ? 1.3F : 0.9F, 1.0F);
		drone.takeControl(sp);
		player.getItemInHand(hand).consume(1, player);
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		String key = kamikaze ? "kamikaze_drone" : "recon_drone";
		ModTooltips.add(builder, ModTooltips.brief(key), out -> {
			out.accept(Component.translatable("tooltip.militarymod." + key + "1").withStyle(ChatFormatting.GRAY));
			out.accept(Component.translatable("tooltip.militarymod." + key + "2").withStyle(ChatFormatting.DARK_GRAY));
			out.accept(Component.translatable("tooltip.militarymod.drone_hint").withStyle(ChatFormatting.DARK_GRAY));
		});
	}
}
