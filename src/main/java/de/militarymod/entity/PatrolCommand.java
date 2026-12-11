package de.militarymod.entity;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code /arsenal patrol [foot|jeep|apc]}: calls an enemy patrol right now, 35 to 50 blocks away from you (for
 * trying it out, because the patrols that appear by themselves are rare). Needs operator rights, and works
 * whatever the game rule says.
 */
public final class PatrolCommand {
	private PatrolCommand() {}

	public static void init() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> register(dispatcher));
	}

	private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		LiteralArgumentBuilder<CommandSourceStack> patrol = Commands.literal("patrol")
			.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
			.executes(ctx -> call(ctx.getSource(), PatrolSpawner.Kind.FOOT));
		patrol.then(Commands.literal("foot").executes(ctx -> call(ctx.getSource(), PatrolSpawner.Kind.FOOT)));
		patrol.then(Commands.literal("jeep").executes(ctx -> call(ctx.getSource(), PatrolSpawner.Kind.JEEP)));
		patrol.then(Commands.literal("apc").executes(ctx -> call(ctx.getSource(), PatrolSpawner.Kind.APC)));
		dispatcher.register(Commands.literal("arsenal").then(patrol));
	}

	private static int call(CommandSourceStack source, PatrolSpawner.Kind kind) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		ServerPlayer player = source.getPlayerOrException();
		ServerLevel level = player.level();
		PatrolSpawner.Result result = PatrolSpawner.spawn(level, player, kind, 35.0, 50.0);
		if (result == null) {
			source.sendFailure(Component.translatable("message.militarymod.patrol_none"));
			return 0;
		}
		source.sendSuccess(() -> Component.translatable("message.militarymod.patrol_called",
			Component.translatable("patrol.militarymod." + result.kind().name().toLowerCase(java.util.Locale.ROOT)),
			result.team().displayName(), result.soldiers(), (int) Math.sqrt(result.pos().distSqr(player.blockPosition()))), true);
		return 1;
	}
}
