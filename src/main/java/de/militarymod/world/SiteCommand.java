package de.militarymod.world;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import de.militarymod.team.Team;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * {@code /arsenal places}: where the nearest airport, air force base, harbour, naval base, island and stronghold are;
 * {@code /arsenal places <kind>}: the nearest few of one kind ({@code /arsenal hochburg} for the strongholds). A click on a line puts a teleport command into the chat.
 */
final class SiteCommand {
	private SiteCommand() {}

	/** How many rings of cells around the player are searched at most. */
	private static final int REACH = 14;
	private static final int FEW = 4;

	static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
			LiteralArgumentBuilder<CommandSourceStack> places = Commands.literal("places").executes(ctx -> list(ctx.getSource(), null));
			for (Site.Type type : Site.Type.values()) {
				places.then(Commands.literal(type.name().toLowerCase(Locale.ROOT)).executes(ctx -> list(ctx.getSource(), type)));
			}
			dispatcher.register(Commands.literal("arsenal").then(places));
			dispatcher.register(Commands.literal("arsenal").then(Commands.literal("hochburg")
				.executes(ctx -> list(ctx.getSource(), Site.Type.STRONGHOLD))));
		});
	}

	private static int list(CommandSourceStack source, Site.@Nullable Type wanted) throws CommandSyntaxException {
		ServerPlayer player = source.getPlayerOrException();
		ServerLevel level = player.level();
		WorldLayout layout = level.dimension() == Level.OVERWORLD ? CityWatcher.layout(level) : null;
		if (layout == null) {
			source.sendFailure(Component.translatable("message.militarymod.city_wrong_world"));
			return 0;
		}
		int x = player.getBlockX();
		int z = player.getBlockZ();
		List<Site> found = find(layout, x, z, wanted);
		if (found.isEmpty()) {
			source.sendFailure(Component.translatable("message.militarymod.places_none"));
			return 0;
		}
		source.sendSuccess(() -> Component.translatable("message.militarymod.places_list").withStyle(ChatFormatting.GOLD), false);
		for (Site site : found) {
			source.sendSuccess(() -> line(site, x, z), false);
		}
		return found.size();
	}

	/** The nearest site of every kind, or the nearest few of the wanted one; nearest first. */
	private static List<Site> find(WorldLayout layout, int x, int z, Site.@Nullable Type wanted) {
		Comparator<Site> nearer = Comparator.comparingDouble(s -> Math.hypot(s.x() - x, s.z() - z));
		List<Site> matches = new ArrayList<>();
		int ci = WorldLayout.cellOf(x);
		int cj = WorldLayout.cellOf(z);
		for (int ring = 0; ring <= REACH; ring++) {
			for (int di = -ring; di <= ring; di++) {
				for (int dj = -ring; dj <= ring; dj++) {
					if (Math.max(Math.abs(di), Math.abs(dj)) != ring) {
						continue;
					}
					Site site = layout.cell(ci + di, cj + dj).site();
					if (site != null && (wanted == null || site.type() == wanted)) {
						matches.add(site);
					}
				}
			}
			matches.sort(nearer);
			List<Site> picked = pick(matches, wanted);
			// nothing in a ring further out can be nearer than this
			double settled = (ring - 0.5) * WorldLayout.CELL;
			int needed = wanted == null ? Site.Type.values().length : FEW;
			if (picked.size() == needed && picked.stream().allMatch(s -> Math.hypot(s.x() - x, s.z() - z) <= settled)) {
				return picked;
			}
		}
		return pick(matches, wanted);
	}

	private static List<Site> pick(List<Site> sorted, Site.@Nullable Type wanted) {
		if (wanted != null) {
			return List.copyOf(sorted.subList(0, Math.min(FEW, sorted.size())));
		}
		Map<Site.Type, Site> first = new EnumMap<>(Site.Type.class);
		for (Site site : sorted) {
			first.putIfAbsent(site.type(), site);
		}
		List<Site> list = new ArrayList<>(first.values());
		list.sort(Comparator.comparingInt(sorted::indexOf));
		return list;
	}

	private static Component kind(Site site) {
		String key = site.type().name().toLowerCase(Locale.ROOT);
		if (site.type() == Site.Type.ISLAND) {
			key = switch (site.variant()) {
				case Site.ISLAND_LIGHTHOUSE -> "island_lighthouse";
				case Site.ISLAND_MILITARY -> "island_military";
				case Site.ISLAND_AIRSTRIP -> "island_airstrip";
				default -> "island_tropical";
			};
		}
		return Component.translatable("site.militarymod." + key);
	}

	private static Component line(Site site, int x, int z) {
		int distance = (int) Math.hypot(site.x() - x, site.z() - z);
		// compass: 0 north, going clockwise in eighths
		int heading = Math.floorMod((int) Math.round(Math.atan2(site.x() - x, z - site.z()) / (Math.PI / 4.0)), 8);
		MutableComponent line = Component.translatable("message.militarymod.city_line", site.name(), kind(site), distance,
			Component.translatable("compass." + heading), site.x(), site.z());
		boolean military = site.type() == Site.Type.AIRBASE || site.type() == Site.Type.NAVY
			|| site.type() == Site.Type.ISLAND && (site.variant() == Site.ISLAND_MILITARY || site.variant() == Site.ISLAND_AIRSTRIP)
			|| site.type() == Site.Type.STRONGHOLD;
		if (military) {
			line.append(Component.literal(" [")).append(Team.values()[site.team()].displayName()).append(Component.literal("]"));
		}
		// at harbours the middle is the quay, on islands there may be a tower: arrive well above
		return line.withStyle(style -> style.withClickEvent(new ClickEvent.SuggestCommand("/tp @s " + site.x() + " 110 " + site.z())));
	}
}
