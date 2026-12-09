package de.militarymod.item;

import de.militarymod.team.Team;
import de.militarymod.team.Teams;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** Team badge: right-click cycles through the teams (red, blue, green, yellow, none). */
public class TeamBadgeItem extends Item {
	public TeamBadgeItem(Properties properties) {
		super(properties.stacksTo(1));
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (player instanceof ServerPlayer sp) {
			Team next = Team.next(Teams.of(sp));
			Teams.set(sp, next);
			announce(sp, next);
			level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 1.0F, 1.3F);
		}
		return InteractionResult.SUCCESS;
	}

	public static void announce(ServerPlayer player, Team team) {
		if (team == null) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.team_none").withStyle(ChatFormatting.GRAY));
		} else {
			player.sendOverlayMessage(Component.translatable("message.militarymod.team_joined", team.displayName()).withStyle(ChatFormatting.WHITE));
		}
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		builder.accept(Component.translatable("tooltip.militarymod.team_badge1").withStyle(ChatFormatting.GRAY));
		builder.accept(Component.translatable("tooltip.militarymod.team_badge2").withStyle(ChatFormatting.DARK_GRAY));
	}
}
