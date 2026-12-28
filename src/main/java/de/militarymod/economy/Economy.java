package de.militarymod.economy;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import de.militarymod.block.ModBlocks;
import de.militarymod.team.Team;
import de.militarymod.team.Teams;
import de.militarymod.world.MilitaryWorld;
import de.militarymod.world.Territory;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Credits: every place a team has taken pays taxes into the team's war chest once a Minecraft day, defeated foes bring some
 * on top ({@link Spoils}), and the supply terminal turns them into equipment ({@link Shop}).
 */
public final class Economy {
	/** Ticks between two tax payments: one Minecraft day, 20 minutes. */
	public static final int PAYDAY_TICKS = 24000;

	private Economy() {}

	/** What a place of this kind pays per day. */
	public static int tax(Territory.Kind kind) {
		return switch (kind) {
			case METROPOLIS -> 400;
			case CITY -> 200;
			case TOWN -> 100;
			case BASE, AIRBASE, NAVY -> 300;
			case FORT, AIRPORT, HARBOR -> 250;
			case ISLAND -> 150;
			case OUTPOST -> 100;
			case STRONGHOLD -> 800;
		};
	}

	/** The war chest a team uses: who has no team (yet) shares the one of the team the world starts players in. */
	public static Team account(MinecraftServer server, @Nullable Team team) {
		return team != null ? team : MilitaryWorld.defaultTeam(server);
	}

	public static Team account(ServerPlayer player) {
		return account(player.level().getServer(), Teams.of(player));
	}

	/** What a team collects: how much a day, from how many places. */
	public record Income(long perDay, int places) {}

	public static Income income(MinecraftServer server, Team team) {
		long sum = 0;
		int places = 0;
		for (Territory.Claim claim : Territory.claims(server)) {
			if (account(server, claim.team()) == team) {
				sum += tax(claim.kind());
				places++;
			}
		}
		return new Income(sum, places);
	}

	/** Seconds until the next payment. */
	static int secondsToPayday(MinecraftServer server) {
		long last = Treasury.get(server).lastPayday();
		long left = last < 0 ? PAYDAY_TICKS : last + PAYDAY_TICKS - server.overworld().getGameTime();
		return (int) Math.max(0, Math.min(PAYDAY_TICKS, left) / 20);
	}

	private static void tick(MinecraftServer server) {
		long now = server.overworld().getGameTime();
		if (now % 20 != 0) {
			return;
		}
		Treasury treasury = Treasury.get(server);
		long last = treasury.lastPayday();
		if (last < 0 || last > now) {
			treasury.paid(now);
		} else if (now - last >= PAYDAY_TICKS) {
			treasury.paid(now);
			payday(server);
		}
	}

	/** Every team gets the taxes of its places, and its players hear about it. */
	private static void payday(MinecraftServer server) {
		for (Team team : Team.values()) {
			Income income = income(server, team);
			if (income.places() == 0) {
				continue;
			}
			Treasury treasury = Treasury.get(server);
			treasury.add(team, income.perDay());
			tell(server, team, Component.translatable("message.militarymod.payday", income.perDay(), income.places(), treasury.balance(team))
				.withStyle(ChatFormatting.GOLD));
		}
	}

	private static void tell(MinecraftServer server, Team team, Component message) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (account(player) == team) {
				player.sendSystemMessage(message);
			}
		}
	}

	/** A place has just changed hands: say what it pays and put a supply terminal at its command post. */
	public static void claimed(MinecraftServer server, Territory.Place place, @Nullable Team winner) {
		boolean terminal = placeTerminal(server.overworld(), place.post());
		Team team = account(server, winner);
		tell(server, team, Component.translatable(terminal ? "message.militarymod.place_pays_terminal" : "message.militarymod.place_pays",
			place.name(), tax(place.kind())).withStyle(ChatFormatting.GOLD));
	}

	/** Sets a terminal on free ground next to the command post, unless there is one already. True if one stands there now. */
	private static boolean placeTerminal(ServerLevel level, BlockPos post) {
		if (!level.isLoaded(post)) {
			return false;
		}
		for (BlockPos pos : BlockPos.betweenClosed(post.offset(-12, -2, -12), post.offset(12, 3, 12))) {
			if (level.isLoaded(pos) && level.getBlockState(pos).is(ModBlocks.SUPPLY_TERMINAL)) {
				return true;
			}
		}
		// rather off the road, where vehicles would run into it; on it only if there is nothing else
		return placeTerminal(level, post, false) || placeTerminal(level, post, true);
	}

	/** Searches rings around the post, starting two blocks out so that the flag keeps its room. */
	private static boolean placeTerminal(ServerLevel level, BlockPos post, boolean onRoad) {
		for (int ring = 2; ring <= 12; ring++) {
			for (int dy : new int[] {0, -1, 1}) {
				for (int dx = -ring; dx <= ring; dx++) {
					for (int dz = -ring; dz <= ring; dz++) {
						BlockPos pos = post.offset(dx, dy, dz);
						if (Math.max(Math.abs(dx), Math.abs(dz)) == ring && free(level, pos) && (onRoad || !road(level.getBlockState(pos.below())))) {
							level.setBlock(pos, ModBlocks.SUPPLY_TERMINAL.defaultBlockState(), Block.UPDATE_ALL);
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	/** The asphalt and markings of the Militärwelt's streets. */
	private static boolean road(BlockState ground) {
		return ground.is(Blocks.CONCRETE.pick(DyeColor.GRAY)) || ground.is(Blocks.CONCRETE.pick(DyeColor.YELLOW))
			|| ground.is(Blocks.CONCRETE.pick(DyeColor.WHITE));
	}

	/** Air with air above, standing on solid ground. */
	private static boolean free(ServerLevel level, BlockPos pos) {
		if (!level.isLoaded(pos)) {
			return false;
		}
		BlockState below = level.getBlockState(pos.below());
		return level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir()
			&& below.isFaceSturdy(level, pos.below(), Direction.UP);
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(Economy::tick);
		Spoils.init();
		StarterKit.init();
		Shop.init();
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
			dispatcher.register(Commands.literal("arsenal").then(Commands.literal("money")
				.executes(ctx -> show(ctx.getSource()))
				.then(Commands.literal("add")
					.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
					.then(Commands.argument("credits", IntegerArgumentType.integer(-1_000_000, 1_000_000))
						.executes(ctx -> add(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "credits"))))))));
	}

	private static int show(CommandSourceStack source) throws CommandSyntaxException {
		ServerPlayer player = source.getPlayerOrException();
		MinecraftServer server = source.getServer();
		Team team = account(player);
		Income income = income(server, team);
		long balance = Treasury.get(server).balance(team);
		source.sendSuccess(() -> Component.translatable("message.militarymod.money", balance, income.perDay(), income.places(),
			(secondsToPayday(server) + 59) / 60).withStyle(ChatFormatting.GOLD), false);
		return (int) Math.min(Integer.MAX_VALUE, balance);
	}

	private static int add(CommandSourceStack source, int credits) throws CommandSyntaxException {
		Treasury.get(source.getServer()).add(account(source.getPlayerOrException()), credits);
		return show(source);
	}
}
