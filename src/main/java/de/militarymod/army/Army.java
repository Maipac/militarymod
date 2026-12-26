package de.militarymod.army;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import de.militarymod.ModGameRules;
import de.militarymod.economy.Economy;
import de.militarymod.entity.SoldierEntity;
import de.militarymod.item.ModItems;
import de.militarymod.team.Team;
import de.militarymod.world.MilitaryWorld;
import de.militarymod.world.Territory;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * The general's army: how many soldiers a player may have in the field follows from the places the team has taken, every
 * newly taken place sends volunteers, and the general's rank rises with it. So places are what an army is built from, and an
 * army is what takes the next places.
 */
public final class Army {
	/** Soldiers a general may command before having taken anything. */
	private static final int BASE_TROOPS = 8;

	private Army() {}

	/** How many more soldiers a place lets its holder command; one that nobody defended counts half. */
	public static int troops(Territory.Kind kind, boolean neutral) {
		int troops = switch (kind) {
			case METROPOLIS -> 16;
			case BASE, AIRBASE, NAVY -> 10;
			case CITY -> 8;
			case FORT, AIRPORT, HARBOR -> 6;
			case TOWN, ISLAND, OUTPOST -> 4;
		};
		return neutral ? troops / 2 : troops;
	}

	/** How many soldiers join for free when a place is taken. */
	private static int volunteers(Territory.Kind kind, boolean neutral) {
		int volunteers = switch (kind) {
			case METROPOLIS -> 6;
			case BASE, AIRBASE, NAVY -> 4;
			case CITY, FORT, AIRPORT, HARBOR -> 3;
			case TOWN, ISLAND, OUTPOST -> 2;
		};
		return neutral ? (volunteers + 1) / 2 : volunteers;
	}

	/** What a team has made of itself: places taken and the soldiers each of its players may command. */
	public record Standing(int places, int capacity) {
		public GeneralRank rank() {
			return GeneralRank.of(places);
		}
	}

	public static Standing standing(MinecraftServer server, Team team) {
		int places = 0;
		int capacity = BASE_TROOPS;
		for (Territory.Claim claim : Territory.claims(server)) {
			if (Economy.account(server, claim.team()) == team) {
				places++;
				capacity += troops(claim.kind(), Territory.neutral(server, claim));
			}
		}
		return new Standing(places, capacity);
	}

	/** The player's soldiers in the field. */
	public static int fielded(ServerPlayer player) {
		return ArmyData.get(player.level().getServer()).count(player.getUUID());
	}

	/** The limit holds in the survival game of the Militärwelt; creative players and other worlds are free of it. */
	public static boolean limited(ServerPlayer player) {
		return MilitaryWorld.active(player.level().getServer()) && !player.isCreative()
			&& player.level().getServer().overworld().getGameRules().get(ModGameRules.TROOP_LIMIT);
	}

	/** How many more soldiers the player may call up now. */
	public static int room(ServerPlayer player) {
		if (!limited(player)) {
			return Integer.MAX_VALUE;
		}
		Standing standing = standing(player.level().getServer(), Economy.account(player));
		return Math.max(0, standing.capacity() - fielded(player));
	}

	/** True if the player may call up this many more soldiers; otherwise says why not. */
	public static boolean makeRoom(ServerPlayer player, int count) {
		if (room(player) >= count) {
			return true;
		}
		Standing standing = standing(player.level().getServer(), Economy.account(player));
		player.sendOverlayMessage(Component.translatable("message.militarymod.troops_full", fielded(player), standing.capacity())
			.withStyle(ChatFormatting.RED));
		return false;
	}

	/** A soldier died or was sent home. */
	public static void lost(SoldierEntity soldier) {
		if (soldier.owner() != null && soldier.level().getServer() != null) {
			ArmyData.get(soldier.level().getServer()).strike(soldier.owner(), soldier.getUUID());
		}
	}

	/** A place has just changed hands: volunteers report to the winner, and the general may have been promoted. */
	public static void claimed(MinecraftServer server, Territory.Place place, @Nullable Team winner) {
		if (!MilitaryWorld.active(server)) {
			return;
		}
		Team team = Economy.account(server, winner);
		Standing now = standing(server, team);
		boolean promoted = now.rank() != GeneralRank.of(now.places() - 1);
		boolean neutral = place.side() == null;
		ServerPlayer nearest = null;
		double best = Double.MAX_VALUE;
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (Economy.account(player) != team) {
				continue;
			}
			player.sendSystemMessage(Component.translatable("message.militarymod.army_grew", troops(place.kind(), neutral), now.capacity())
				.withStyle(ChatFormatting.AQUA));
			if (promoted) {
				player.sendSystemMessage(Component.translatable("message.militarymod.promoted", now.rank().title())
					.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
				player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0F, 0.8F);
			}
			double distance = player.blockPosition().distSqr(place.post());
			if (distance < best) {
				best = distance;
				nearest = player;
			}
		}
		if (nearest != null) {
			recruit(nearest, volunteers(place.kind(), neutral));
		}
	}

	/** Puts the volunteers into the player's inventory, as soldiers to set down wherever they are needed. */
	private static void recruit(ServerPlayer player, int count) {
		int riflemen = count;
		if (count >= 3) {
			give(player, ModItems.SOLDIER_MEDIC, 1);
			riflemen--;
		}
		if (count >= 4) {
			give(player, ModItems.SOLDIER_GUNNER, 1);
			riflemen--;
		}
		give(player, ModItems.SOLDIER_RIFLEMAN, riflemen);
		player.sendSystemMessage(Component.translatable("message.militarymod.volunteers", count).withStyle(ChatFormatting.AQUA));
	}

	private static void give(ServerPlayer player, Item item, int count) {
		ItemStack stack = new ItemStack(item, count);
		if (!player.getInventory().add(stack) || !stack.isEmpty()) {
			player.spawnAtLocation(player.level(), stack);
		}
	}

	public static void init() {
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof SoldierEntity soldier && soldier.owner() != null && soldier.isAlive()) {
				ArmyData.get(level.getServer()).enter(soldier.owner(), soldier.getUUID());
			}
		});
		ArmyReport.init();
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
			dispatcher.register(Commands.literal("arsenal").then(Commands.literal("army")
				.executes(ctx -> show(ctx.getSource()))
				.then(Commands.literal("reset")
					.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
					.executes(ctx -> reset(ctx.getSource()))))));
	}

	private static int show(CommandSourceStack source) throws CommandSyntaxException {
		ServerPlayer player = source.getPlayerOrException();
		Standing standing = standing(source.getServer(), Economy.account(player));
		int fielded = fielded(player);
		source.sendSuccess(() -> Component.translatable("message.militarymod.army", standing.rank().title(), standing.places(), fielded,
			standing.capacity()).withStyle(ChatFormatting.GOLD), false);
		return fielded;
	}

	/** Forgets the roll of soldiers; those that are loaded stay entered. For a roll that has gone wrong. */
	private static int reset(CommandSourceStack source) throws CommandSyntaxException {
		ServerPlayer player = source.getPlayerOrException();
		ArmyData data = ArmyData.get(source.getServer());
		data.clear(player.getUUID());
		for (var level : source.getServer().getAllLevels()) {
			for (var entity : level.getAllEntities()) {
				if (entity instanceof SoldierEntity soldier && soldier.isAlive() && player.getUUID().equals(soldier.owner())) {
					data.enter(player.getUUID(), soldier.getUUID());
				}
			}
		}
		return show(source);
	}
}
