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
 * <li>{@code add <recon|weapon|station> [team]}: puts a satellite into orbit at once, without a rocket;</li>
 * <li>{@code remove <id>}, {@code clear}: takes satellites out of orbit (the crew of a space station comes down);</li>
 * <li>{@code ready}: all combat satellites and stations can fire again;</li>
 * <li>{@code board <id>}: takes you up to a space station; {@code hull <id> <percent>}: sets its condition (0 destroys it).</li>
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
		space.then(Commands.literal("board").then(Commands.argument("id", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1))
			.executes(ctx -> board(ctx.getSource(), com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "id")))));
		space.then(Commands.literal("hull").then(Commands.argument("id", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1))
			.then(Commands.argument("percent", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, 100))
				.executes(ctx -> hull(ctx.getSource(), com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "id"),
					com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "percent"))))));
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
			int crew = s.kind() == Satellite.Kind.STATION ? de.militarymod.station.SpaceStation.crew(server, s.id()) : 0;
			source.sendSuccess(() -> Component.empty().append(s.describe())
				.append(s.kind().canFire() ? Component.translatable("message.militarymod.space_cooldown", wait) : Component.empty())
				.append(s.kind() == Satellite.Kind.STATION ? Component.translatable("message.militarymod.space_station_state", s.hull(), crew) : Component.empty()), false);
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
		SatelliteNetwork net = SatelliteNetwork.get(source.getServer());
		Satellite sat = net.find(id);
		if (sat != null && sat.kind() == Satellite.Kind.STATION) {
			// the crew comes down and the hall is taken down
			de.militarymod.station.SpaceStation.destroyed(source.getServer(), id);
		}
		boolean removed = sat != null && (sat.kind() == Satellite.Kind.STATION || net.remove(id));
		if (!removed) {
			source.sendFailure(Component.translatable("message.militarymod.asat_gone", "SAT-" + id));
			return 0;
		}
		source.sendSuccess(() -> Component.translatable("message.militarymod.space_removed", "SAT-" + id), true);
		return 1;
	}

	private static int clear(CommandSourceStack source) {
		for (Satellite s : SatelliteNetwork.get(source.getServer()).all()) {
			if (s.kind() == Satellite.Kind.STATION) {
				de.militarymod.station.SpaceStation.destroyed(source.getServer(), s.id());
			}
		}
		int n = SatelliteNetwork.get(source.getServer()).clear();
		source.sendSuccess(() -> Component.translatable("message.militarymod.space_cleared", n), true);
		return n;
	}

	private static int ready(CommandSourceStack source) {
		SatelliteNetwork net = SatelliteNetwork.get(source.getServer());
		long now = source.getServer().overworld().getGameTime();
		int n = 0;
		for (Satellite s : net.all()) {
			if (s.kind().canFire()) {
				net.setReadyAt(s.id(), now);
				n++;
			}
		}
		int count = n;
		source.sendSuccess(() -> Component.translatable("message.militarymod.space_ready", count), true);
		return n;
	}

	private static int board(CommandSourceStack source, int id) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		net.minecraft.server.level.ServerPlayer player = source.getPlayerOrException();
		Component error = de.militarymod.station.SpaceStation.board(player, id);
		if (error != null) {
			source.sendFailure(error);
			return 0;
		}
		return 1;
	}

	private static int hull(CommandSourceStack source, int id, int percent) {
		MinecraftServer server = source.getServer();
		SatelliteNetwork net = SatelliteNetwork.get(server);
		Satellite sat = net.find(id);
		if (sat == null || sat.kind() != Satellite.Kind.STATION) {
			source.sendFailure(Component.translatable("message.militarymod.station_none"));
			return 0;
		}
		if (percent <= 0) {
			de.militarymod.station.SpaceStation.destroyed(server, id);
		} else {
			net.setHull(id, percent);
		}
		source.sendSuccess(() -> Component.translatable("message.militarymod.space_hull", "SAT-" + id, percent), true);
		return percent;
	}

	private static int strike(CommandSourceStack source, OrbitalStrikes.Weapon weapon, BlockPos pos) {
		ServerLevel level = source.getLevel();
		OrbitalStrikes.start(level, weapon, pos.getX(), pos.getZ(), source.getEntity() == null ? null : source.getEntity().getUUID());
		source.sendSuccess(() -> Component.translatable("message.militarymod.space_strike", weapon.name().toLowerCase(java.util.Locale.ROOT), pos.getX(), pos.getZ()), true);
		return 1;
	}
}
