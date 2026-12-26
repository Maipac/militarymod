package de.militarymod.economy;

import com.mojang.serialization.Codec;
import de.militarymod.MilitaryMod;
import de.militarymod.ModComponents;
import de.militarymod.ModGameRules;
import de.militarymod.block.ModBlocks;
import de.militarymod.item.GunItem;
import de.militarymod.item.MagazineItem;
import de.militarymod.item.ModItems;
import de.militarymod.team.Team;
import de.militarymod.team.Teams;
import de.militarymod.world.MilitaryWorld;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * What a newcomer gets the first time they play a world in survival (or adventure): a team, some credits in its war chest
 * and the basics to get going. Every player gets it once per world; the list of who already has is saved with the world.
 * Switched off with {@code /gamerule militarymod:starter_kit false}.
 */
public class StarterKit extends SavedData {
	/** Credits put into the team's war chest for every newcomer. */
	public static final int CREDITS = 500;

	public static final Codec<StarterKit> CODEC = UUIDUtil.STRING_CODEC.listOf()
		.xmap(StarterKit::new, k -> k.equipped.stream().toList()).fieldOf("players").codec();
	public static final SavedDataType<StarterKit> TYPE = new SavedDataType<>(
		MilitaryMod.id("starter_kit"), StarterKit::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

	private final Set<UUID> equipped = new HashSet<>();

	public StarterKit() {}

	private StarterKit(Iterable<UUID> players) {
		players.forEach(equipped::add);
	}

	static void init() {
		ServerTickEvents.END_SERVER_TICK.register(StarterKit::tick);
	}

	/** Once a second, so that it also reaches someone who starts in creative and switches to survival later. */
	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % 20 != 0 || !server.overworld().getGameRules().get(ModGameRules.STARTER_KIT)) {
			return;
		}
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (player.isAlive() && !player.isCreative() && !player.isSpectator()) {
				StarterKit kits = server.getDataStorage().computeIfAbsent(TYPE);
				if (kits.equipped.add(player.getUUID())) {
					kits.setDirty();
					equip(server, player);
				}
			}
		}
	}

	private static void equip(MinecraftServer server, ServerPlayer player) {
		// someone who has chosen a team already stays in it
		Team team = Teams.of(player);
		if (team == null) {
			team = MilitaryWorld.defaultTeam(server);
			Teams.set(player, team);
		}
		Treasury.get(server).add(team, CREDITS);

		// in this order they land in the hotbar
		give(player, loadedPistol());
		give(player, new ItemStack(Items.IRON_SWORD));
		give(player, new ItemStack(ModItems.GRENADE, 2));
		give(player, new ItemStack(Items.BREAD, 16));
		give(player, new ItemStack(ModBlocks.SUPPLY_TERMINAL));
		give(player, new ItemStack(ModItems.TEAM_BADGE));
		give(player, fullMagazines(2));
		give(player, new ItemStack(ModItems.BULLET_9MM, 48));

		player.sendSystemMessage(Component.translatable("message.militarymod.starter_kit", team.displayName(), CREDITS)
			.withStyle(ChatFormatting.GOLD));
		player.sendSystemMessage(Component.translatable("message.militarymod.starter_kit_hint").withStyle(ChatFormatting.GRAY));
	}

	private static ItemStack loadedPistol() {
		ItemStack pistol = new ItemStack(ModItems.PISTOL);
		pistol.set(ModComponents.AMMO, ((GunItem) ModItems.PISTOL).stats().capacity());
		pistol.set(ModComponents.MAG_INSERTED, true);
		return pistol;
	}

	private static ItemStack fullMagazines(int count) {
		ItemStack magazines = new ItemStack(ModItems.PISTOL_MAGAZINE, count);
		magazines.set(ModComponents.AMMO, ((MagazineItem) ModItems.PISTOL_MAGAZINE).capacity());
		return magazines;
	}

	/** What does not fit into the inventory lands at the player's feet. */
	private static void give(ServerPlayer player, ItemStack stack) {
		if (!player.getInventory().add(stack) || !stack.isEmpty()) {
			player.spawnAtLocation(player.level(), stack);
		}
	}
}
