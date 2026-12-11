package de.militarymod.item;

import de.militarymod.entity.SoldierEntity;
import de.militarymod.team.Team;
import de.militarymod.team.TeamTower;
import de.militarymod.team.Teams;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * Team badge: right-click in the air cycles through the teams (red, blue, green, yellow, none),
 * right-click on one of your soldiers puts the soldier into the team that is currently selected,
 * right-click on one of your defence blocks ({@link TeamTower}) gives it a fixed team of its own
 * (every click moves on to the next colour, sneaking only shows it).
 */
public class TeamBadgeItem extends Item {
	public TeamBadgeItem(Properties properties) {
		super(properties.stacksTo(1));
	}

	@Override
	public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
		if (!(target instanceof SoldierEntity soldier)) {
			return InteractionResult.PASS;
		}
		// consumed on both sides, so the click does not fall through to use() and cycle the player's own team
		if (player instanceof ServerPlayer sp) {
			Team mine = Teams.of(sp);
			if (!soldier.canCommand(sp)) {
				sp.sendOverlayMessage(Component.translatable("message.militarymod.soldier_not_yours").withStyle(ChatFormatting.RED));
			} else if (mine == null) {
				sp.sendOverlayMessage(Component.translatable("message.militarymod.badge_no_team").withStyle(ChatFormatting.RED));
			} else if (soldier.team() == mine) {
				sp.sendOverlayMessage(Component.translatable("message.militarymod.soldier_team_same", mine.displayName()).withStyle(ChatFormatting.GRAY));
			} else {
				soldier.changeTeam(mine);
				sp.sendOverlayMessage(Component.translatable("message.militarymod.soldier_team_set", mine.displayName()).withStyle(ChatFormatting.WHITE));
				sp.level().playSound(null, soldier.getX(), soldier.getY(), soldier.getZ(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.NEUTRAL, 1.0F, 1.0F);
			}
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Level level = context.getLevel();
		if (!(level.getBlockEntity(context.getClickedPos()) instanceof TeamTower tower)) {
			return InteractionResult.PASS;
		}
		// consumed on both sides, so the click does not fall through to use() and cycle the player's own team
		if (context.getPlayer() instanceof ServerPlayer sp) {
			TeamTower.useBadge(sp, level, context.getClickedPos(), tower);
		}
		return InteractionResult.SUCCESS;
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
		ModTooltips.add(builder, ModTooltips.brief("team_badge"), out -> ModTooltips.numbered(out, "team_badge", 3));
	}
}
