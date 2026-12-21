package de.militarymod.missile;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import de.militarymod.team.Team;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import org.jspecify.annotations.Nullable;

/**
 * {@code /arsenal space}: for trying the satellites out and for looking after them. All of it needs operator rights.
 * <ul>
 * <li>{@code list}: every satellite in orbit;</li>
 * <li>{@code add <recon|weapon> [team]}: puts a satellite into orbit at once, without a rocket;</li>
 * <li>{@code remove <id>}, {@code clear}: takes satellites out of orbit;</li>
 * <li>{@code ready}: all combat satellites can fire again;</li>
 * <li>{@code strike <laser|rod> <pos>}: an orbital strike on a place, without any satellite.</li>
 * </ul>
 */
public final class SpaceCommand {
	private SpaceCommand() {}

	public static void init() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> register(dispatcher));
	}

	private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		LiteralArgumentBuilder<CommandSourceStack> space = Commands.literal("space").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
		space.then(Commands.literal("list").executes(ctx -> list(ctx.getSource())));
		LiteralArgumentBuilder<CommandSourceStack> add = Commands.literal("add");
		for (Satellite.Kind kind : Satellite.Kind.values()) {
			LiteralArgumentBuilder<CommandSourceStack> k = Commands.literal(kind.getSerializedName()).executes(ctx -> add(ctx.getSource(), kind, null));
			for (Team team : Team.values()) {
				k.then(Commands.literal(team.getSerializedName()).executes(ctx -> add(ctx.getSource(), kind, team)));
			}
			add.then(k);
		}
		space.then(add);
		space.then(Commands.literal("remove").then(Commands.argument("id", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1))
			.executes(ctx -> remove(ctx.getSource(), com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "id")))));
		space.then(Commands.literal("clear").executes(ctx -> clear(ctx.getSource())));
		space.then(Commands.literal("ready").executes(ctx -> ready(ctx.getSource())));
		LiteralArgumentBuilder<CommandSourceStack> strike = Commands.literal("strike");
		for (OrbitalStrikes.Weapon weapon : OrbitalStrikes.Weapon.values()) {
			strike.then(Commands.literal(weapon.name().toLowerCase(java.util.Locale.ROOT)).then(Commands.argument("pos", BlockPosArgument.blockPos())
				.executes(ctx -> strike(ctx.getSource(), weapon, BlockPosArgument.getBlockPos(ctx, "pos")))));
		}
		space.then(strike);
		dispatcher.register(Commands.literal("arsenal").then(space));
	}

	private static int list(CommandSourceStack source) {
		MinecraftServer server = source.getServer();
		long now = server.overworld().getGameTime();
		var all = SatelliteNetwork.get(server).all();
		if (all.isEmpty()) {
			source.sendSuccess(() -> Component.translatable("message.militarymod.space_empty"), false);
			return 0;
		}
		for (Satellite s : all) {
			long wait = Math.max(0, s.readyAt() - now) / 20;
			source.sendSuccess(() -> Component.empty().append(s.describe())
				.append(s.kind() == Satellite.Kind.WEAPON ? Component.translatable("message.militarymod.space_cooldown", wait) : Component.empty()), false);
		}
		return all.size();
	}

	private static int add(CommandSourceStack source, Satellite.Kind kind, @Nullable Team team) {
		MinecraftServer server = source.getServer();
		Satellite s = SatelliteNetwork.get(server).add(kind, Satellite.teamId(team), server.overworld().getGameTime());
		source.sendSuccess(() -> Component.translatable("message.militarymod.space_added", s.describe()), true);
		return s.id();
	}

	private static int remove(CommandSourceStack source, int id) {
		boolean removed = SatelliteNetwork.get(source.getServer()).remove(id);
		if (!removed) {
			source.sendFailure(Component.translatable("message.militarymod.asat_gone", "SAT-" + id));
			return 0;
		}
		source.sendSuccess(() -> Component.translatable("message.militarymod.space_removed", "SAT-" + id), true);
		return 1;
	}

	private static int clear(CommandSourceStack source) {
		int n = SatelliteNetwork.get(source.getServer()).clear();
		source.sendSuccess(() -> Component.translatable("message.militarymod.space_cleared", n), true);
		return n;
	}

	private static int ready(CommandSourceStack source) {
		SatelliteNetwork net = SatelliteNetwork.get(source.getServer());
		long now = source.getServer().overworld().getGameTime();
		int n = 0;
		for (Satellite s : net.all()) {
			if (s.kind() == Satellite.Kind.WEAPON) {
				net.setReadyAt(s.id(), now);
				n++;
			}
		}
		int count = n;
		source.sendSuccess(() -> Component.translatable("message.militarymod.space_ready", count), true);
		return n;
	}

	private static int strike(CommandSourceStack source, OrbitalStrikes.Weapon weapon, BlockPos pos) {
		ServerLevel level = source.getLevel();
		OrbitalStrikes.start(level, weapon, pos.getX(), pos.getZ(), source.getEntity() == null ? null : source.getEntity().getUUID());
		source.sendSuccess(() -> Component.translatable("message.militarymod.space_strike", weapon.name().toLowerCase(java.util.Locale.ROOT), pos.getX(), pos.getZ()), true);
		return 1;
	}
}
