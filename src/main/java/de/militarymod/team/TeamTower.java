package de.militarymod.team;

import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * A defence block (sentry gun, SAM site, air defence battery, C-RAM) that can be given a fixed team with the team badge.
 * Without a fixed team it follows the live team of its owner and never shoots at him. With a fixed team it fights for
 * that team only: the owner is no longer spared by name, he is a friend only while he is in that team himself.
 */
public interface TeamTower {
	/** Whoever placed the block; null for blocks of world generation. */
	@Nullable UUID owner();

	/** The fixed team, or null while the block follows its owner. */
	@Nullable Team team();

	void setTeam(@Nullable Team team);

	void setOwner(UUID owner);

	/** Whether a survival player may take a block of world generation over for his team with the badge. */
	default boolean canBeTakenOver() {
		return false;
	}

	/** The owner a targeting rule must spare by name: only a block that follows its owner has one. */
	default @Nullable UUID sparedOwner() {
		return team() != null ? null : owner();
	}

	/** Owners and creative players may re-team a block. The blocks of world generation have no owner: creative only. */
	default boolean canSetTeam(ServerPlayer player) {
		return player.getAbilities().instabuild || owner() != null && owner().equals(player.getUUID());
	}

	/** Team badge on the block: sneaking shows the team, otherwise it moves on to the next one (red ... yellow, then follow the owner). */
	static void useBadge(ServerPlayer player, Level level, BlockPos pos, TeamTower tower) {
		Component name = level.getBlockState(pos).getBlock().getName();
		if (tower.owner() == null && tower.canBeTakenOver() && !player.getAbilities().instabuild) {
			takeOver(player, level, pos, tower, name);
			return;
		}
		if (!tower.canSetTeam(player)) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.tower_not_yours", name).withStyle(ChatFormatting.RED));
			return;
		}
		if (!player.isSecondaryUseActive()) {
			tower.setTeam(Team.next(tower.team()));
			level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.BLOCKS, 1.0F, 1.3F);
		}
		Team fixed = tower.team();
		if (fixed == null) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.tower_team_follow", name).withStyle(ChatFormatting.WHITE));
			return;
		}
		Component message = Component.translatable("message.militarymod.tower_team_set", name, fixed.displayName()).withStyle(ChatFormatting.WHITE);
		if (Teams.of(player) != fixed) {
			message = message.copy().append(Component.translatable("message.militarymod.tower_team_foe").withStyle(ChatFormatting.GRAY));
		}
		player.sendOverlayMessage(message);
	}

	/** The badge on a gun nobody owns: it joins the player's team and belongs to him. Sneaking only shows its team. */
	private static void takeOver(ServerPlayer player, Level level, BlockPos pos, TeamTower tower, Component name) {
		Team mine = Teams.of(player);
		if (player.isSecondaryUseActive()) {
			if (tower.team() != null) {
				player.sendOverlayMessage(Component.translatable("message.militarymod.tower_team_set", name, tower.team().displayName()).withStyle(ChatFormatting.WHITE));
			}
		} else if (mine == null) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.badge_no_team").withStyle(ChatFormatting.RED));
		} else {
			tower.setTeam(mine);
			tower.setOwner(player.getUUID());
			level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.BLOCKS, 1.0F, 1.3F);
			player.sendOverlayMessage(Component.translatable("message.militarymod.tower_taken_over", name, mine.displayName()).withStyle(ChatFormatting.GREEN));
		}
	}
}
