package de.militarymod.team;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import de.militarymod.item.TeamBadgeItem;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/** {@code /arsenal team [red|blue|green|yellow|none]}: show or change your team. */
public final class TeamCommand {
	private TeamCommand() {}

	public static void init() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> register(dispatcher));
	}

	private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		LiteralArgumentBuilder<CommandSourceStack> team = Commands.literal("team")
			.executes(ctx -> {
				ServerPlayer player = ctx.getSource().getPlayerOrException();
				Team current = Teams.of(player);
				ctx.getSource().sendSuccess(() -> current == null
					? Component.translatable("message.militarymod.team_none")
					: Component.translatable("message.militarymod.team_current", current.displayName()), false);
				return 1;
			});
		for (Team t : Team.values()) {
			team.then(Commands.literal(t.getSerializedName()).executes(ctx -> join(ctx.getSource().getPlayerOrException(), t)));
		}
		team.then(Commands.literal("none").executes(ctx -> join(ctx.getSource().getPlayerOrException(), null)));
		dispatcher.register(Commands.literal("arsenal").then(team));
	}

	private static int join(ServerPlayer player, @Nullable Team team) {
		Teams.set(player, team);
		TeamBadgeItem.announce(player, team);
		return 1;
	}
}
