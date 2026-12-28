package de.militarymod.world;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import de.militarymod.block.SamSiteBlockEntity;
import de.militarymod.block.SentryTurretBlockEntity;
import de.militarymod.entity.CivilianEntity;
import de.militarymod.entity.GeneralEntity;
import de.militarymod.entity.SoldierEntity;
import de.militarymod.entity.SpecialOps;
import de.militarymod.entity.TankEntity;
import de.militarymod.team.Team;
import de.militarymod.team.Teams;
import de.militarymod.unit.Units;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * The server side of the places while the game runs: greets players at their limits, lets them take places by holding the
 * command post (see {@link Territory}), and tells them where cities are ({@code /arsenal city}).
 */
public final class CityWatcher {
	private static final int INTERVAL = 10;
	/** Seconds-long hold of the command post: this many checks. */
	private static final int HOLD = 20;

	private static final Map<UUID, String> LAST_CITY = new HashMap<>();
	private static final Map<UUID, String> LAST_PLACE = new HashMap<>();
	/** Who has already been told that an unclaimed place needs a soldier of their own. */
	private static final Set<String> HINTED = new HashSet<>();
	private static final Map<String, Siege> SIEGES = new HashMap<>();
	private static int timer;

	/** The fight for one command post. */
	private static final class Siege {
		final ServerBossEvent bar;
		int progress;
		boolean attacked;

		Siege(Component name) {
			this.bar = new ServerBossEvent(UUID.randomUUID(), name, BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
		}
	}

	private CityWatcher() {}

	/** The map of this level, or null if it is not a "Militärwelt". */
	static WorldLayout layout(ServerLevel level) {
		return level.getChunkSource().getGenerator() instanceof MilitaryChunkGenerator generator ? generator.layout() : null;
	}

	static void tick(MinecraftServer server) {
		if (++timer < INTERVAL) {
			return;
		}
		timer = 0;
		ServerLevel level = server.getLevel(Level.OVERWORLD);
		if (level == null) {
			return;
		}
		// null outside the Militärwelt: only the structure places are there then
		WorldLayout layout = layout(level);
		SIEGES.values().forEach(siege -> siege.attacked = false);
		// units first: a commander who is elsewhere in the city must not lose sight of their fight
		for (Units.Claim claim : Units.claims(level)) {
			unit(level, layout, claim);
		}
		for (ServerPlayer player : level.players()) {
			if (layout != null) {
				visit(level, layout, player);
			}
			visitPlace(level, player);
		}
		// a post that nobody holds is slowly retaken
		SIEGES.values().removeIf(siege -> {
			if (!siege.attacked) {
				siege.bar.removeAllPlayers();
				siege.progress = Math.max(0, siege.progress - 1);
				return siege.progress == 0;
			}
			return false;
		});
	}

	private static void visit(ServerLevel level, WorldLayout layout, ServerPlayer player) {
		int x = player.getBlockX();
		int z = player.getBlockZ();
		WorldLayout.City city = layout.cityAt(x, z, 0);
		if (city == null) {
			if (layout.cityAt(x, z, 64) == null) {
				LAST_CITY.remove(player.getUUID());
			}
			return;
		}
		CityState state = CityState.get(level.getServer());
		boolean freed = CityState.isLiberated(city.id());
		if (!city.id().equals(LAST_CITY.put(player.getUUID(), city.id()))) {
			greet(player, city, freed, Territory.holder(level.getServer(), Territory.of(city)));
		}
		if (freed) {
			if (city.occupied && level.getGameTime() % 100 < INTERVAL) {
				clearUp(level, city, Team.byName(state.teamOf(city.id())), player);
			}
			if (Territory.holder(level.getServer(), Territory.of(city)).heldBy(Teams.of(player))) {
				return;
			}
		}
		if (!player.isSpectator() && player.isAlive()) {
			assault(level, city, player);
		}
	}

	private static Component kind(WorldLayout.City city) {
		return Component.translatable("city.militarymod.kind." + city.kind.name().toLowerCase(java.util.Locale.ROOT));
	}

	private static void title(ServerPlayer player, Component title, Component subtitle) {
		player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 50, 20));
		player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
		player.connection.send(new ClientboundSetTitleTextPacket(title));
	}

	private static void greet(ServerPlayer player, WorldLayout.City city, boolean freed, Territory.Holder holder) {
		boolean enemy = city.occupied && !freed && Teams.of(player) != CityBuilder.ENEMY;
		MutableComponent name = Component.literal(city.name).withStyle(enemy ? ChatFormatting.RED : ChatFormatting.WHITE);
		Component subtitle = enemy
			? Component.translatable("message.militarymod.city_occupied", kind(city)).withStyle(ChatFormatting.RED)
			: city.occupied && freed ? Component.translatable("message.militarymod.city_freed", kind(city)).withStyle(ChatFormatting.GREEN)
			: holder.taken() && holder.heldBy(Teams.of(player))
				? Component.translatable("message.militarymod.place_yours").withStyle(ChatFormatting.GREEN)
			: kind(city).copy().withStyle(ChatFormatting.GRAY);
		title(player, name, subtitle);
	}

	/** Soldiers and tanks of the holding side that still stand near the command post. */
	public static List<LivingEntity> defenders(ServerLevel level, BlockPos post, Team foe) {
		AABB box = new AABB(post).inflate(40.0, 30.0, 40.0);
		List<LivingEntity> left = new ArrayList<>(level.getEntitiesOfClass(SoldierEntity.class, box,
			s -> s.isAlive() && s.isGarrison() && s.team() == foe));
		left.addAll(level.getEntitiesOfClass(TankEntity.class, box, t -> t.isAlive() && t.garrison() == foe));
		return left;
	}

	private static void assault(ServerLevel level, WorldLayout.City city, ServerPlayer player) {
		Territory.Place place = Territory.of(city);
		Territory.Holder holder = Territory.holder(level.getServer(), place);
		if (holder.heldBy(Teams.of(player))) {
			return;
		}
		if (!atPost(level, place.post(), player, 14.0)) {
			Siege siege = SIEGES.get(place.id());
			if (siege != null && !siege.attacked) {
				siege.bar.removePlayer(player);
			}
			return;
		}
		// nobody's place: there is no one to beat, but somebody of yours has to stay there
		if (holder.team() == null && !ownSoldiers(level, place, player)) {
			return;
		}
		press(level, place.id(), Component.literal(city.name), place.post(), holder.team(), null, player, city.occupied && !holder.taken(),
			() -> liberate(level, city, player));
	}

	/** The player stands at the command post, or their special forces hold it for them while they are near. */
	private static boolean atPost(ServerLevel level, BlockPos post, ServerPlayer player, double radius) {
		double dx = player.getX() - post.getX() - 0.5;
		double dz = player.getZ() - post.getZ() - 0.5;
		if (dx * dx + dz * dz <= radius * radius && Math.abs(player.getY() - post.getY()) <= 8.0) {
			return true;
		}
		// the player's special forces can take and hold the post on their own, as long as the commander is near
		return level.isLoaded(post) && SpecialOps.eliteAround(level, player.getUUID(), post, radius) >= 2;
	}

	/** A soldier of the player (or of their team) at the post; without one they are told so, once per place. */
	private static boolean ownSoldiers(ServerLevel level, Territory.Place place, ServerPlayer player) {
		Team team = Teams.of(player);
		boolean any = !level.getEntitiesOfClass(SoldierEntity.class, new AABB(place.post()).inflate(16.0, 8.0, 16.0),
			s -> s.isAlive() && !s.isGarrison() && !s.isPatrol()
				&& (player.getUUID().equals(s.owner()) || team != null && s.team() == team)).isEmpty();
		if (!any && HINTED.add(player.getUUID() + " " + place.id())) {
			player.sendSystemMessage(Component.translatable("message.militarymod.place_needs_soldier", title(place))
				.withStyle(ChatFormatting.YELLOW));
		}
		return any;
	}

	/** A unit taking a place on its own, or holding one it has: the commander need not be there. */
	private static void unit(ServerLevel level, WorldLayout layout, Units.Claim claim) {
		ServerPlayer owner = claim.owner();
		WorldLayout.City city = layout == null ? null : layout.cityAt(claim.post().getX(), claim.post().getZ(), 0);
		Territory.Place place = city != null ? Territory.of(city) : Territory.at(level, claim.post());
		if (place == null) {
			return;
		}
		Territory.Holder holder = Territory.holder(level.getServer(), place);
		if (holder.heldBy(Teams.of(owner))) {
			if (city != null && city.occupied && holder.taken() && level.getGameTime() % 100 < INTERVAL) {
				clearUp(level, city, Team.byName(CityState.get(level.getServer()).teamOf(city.id())), owner);
			}
			return;
		}
		// a unit sent somewhere else inside the place does not take it
		boolean aimed = city != null || claim.post().distSqr(place.post()) <= 40.0 * 40.0;
		if (!aimed || !claim.atPost() || holder.team() != null && !claim.attacking()) {
			return;
		}
		if (city != null) {
			press(level, place.id(), Component.literal(city.name), place.post(), holder.team(), null, owner,
				city.occupied && !holder.taken(), () -> liberate(level, city, owner));
		} else {
			press(level, place.id(), title(place), place.post(), holder.team(), boss(level, place, holder), owner, false,
				() -> takeOver(level, place, holder, owner));
		}
	}

	/** Bases, special places and outposts: greet, keep taken ones clear, and let the player take the others. */
	private static void visitPlace(ServerLevel level, ServerPlayer player) {
		Territory.Place place = Territory.at(level, player.blockPosition());
		if (place == null || place.kind().city()) {
			LAST_PLACE.remove(player.getUUID());
			return;
		}
		Territory.Holder holder = Territory.holder(level.getServer(), place);
		boolean mine = holder.heldBy(Teams.of(player));
		if (!place.id().equals(LAST_PLACE.put(player.getUUID(), place.id()))) {
			Component subtitle = mine ? Component.translatable("message.militarymod.place_yours").withStyle(ChatFormatting.GREEN)
				: place.kind() == Territory.Kind.STRONGHOLD && !holder.taken() && layout(level) != null
					? Component.translatable("message.militarymod.stronghold_enter",
						WorldLayout.generalName(layout(level).cellAt(place.x(), place.z()).site())).withStyle(ChatFormatting.RED)
				: holder.team() != null ? Component.translatable("message.militarymod.place_enemy", holder.team().displayName())
					.withStyle(ChatFormatting.RED)
				: Component.translatable("message.militarymod.place_neutral").withStyle(ChatFormatting.GRAY);
			title(player, title(place).copy().withStyle(mine || holder.team() == null ? ChatFormatting.WHITE : ChatFormatting.RED), subtitle);
		}
		if (mine) {
			if (holder.taken() && place.side() != null && level.getGameTime() % 100 < INTERVAL) {
				Territory.handOver(level, place, place.side(), holder.team(), player);
			}
			return;
		}
		if (player.isSpectator() || !player.isAlive()) {
			return;
		}
		if (!atPost(level, place.post(), player, place.kind() == Territory.Kind.OUTPOST ? 10.0 : 14.0)) {
			Siege siege = SIEGES.get(place.id());
			if (siege != null && !siege.attacked) {
				siege.bar.removePlayer(player);
			}
			return;
		}
		if (holder.team() == null && !ownSoldiers(level, place, player)) {
			return;
		}
		press(level, place.id(), title(place), place.post(), holder.team(), boss(level, place, holder), player, false,
			() -> takeOver(level, place, holder, player));
	}

	/** "Militärbasis Adler"; special places of the coast and the airfields already carry their kind in the name. */
	private static Component title(Territory.Place place) {
		return Component.translatable("message.militarymod.place_title",
			Component.translatable("place.militarymod." + place.kind().key()), place.name());
	}

	private static void takeOver(ServerLevel level, Territory.Place place, Territory.Holder before, ServerPlayer player) {
		Team team = Teams.of(player);
		Territory.claim(level.getServer(), place, team);
		if (before.team() != null) {
			Territory.handOver(level, place, before.team(), team, player);
			Territory.mines(level, place, before.team(), team);
			Territory.repaint(level, place, before.team(), team);
		}
		player.giveExperiencePoints(before.team() == null ? 50 : place.kind() == Territory.Kind.OUTPOST ? 100 : 200);
		level.playSound(null, place.post(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.MASTER, 1.0F, 1.0F);
		for (ServerPlayer other : level.getServer().getPlayerList().getPlayers()) {
			other.sendSystemMessage(Component.translatable("message.militarymod.place_taken", title(place), player.getDisplayName())
				.withStyle(ChatFormatting.GREEN));
		}
		title(player, title(place).copy().withStyle(ChatFormatting.GREEN),
			Component.translatable("message.militarymod.place_won").withStyle(ChatFormatting.GREEN));
	}

	/** The general of a stronghold as long as he lives, else null. */
	private static @Nullable GeneralEntity boss(ServerLevel level, Territory.Place place, Territory.Holder holder) {
		if (place.kind() != Territory.Kind.STRONGHOLD || holder.team() == null) {
			return null;
		}
		int[] a = place.area();
		AABB box = new AABB(a[0], place.post().getY() - 24, a[1], a[2] + 1, place.post().getY() + 40, a[3] + 1);
		return level.getEntitiesOfClass(GeneralEntity.class, box, g -> g.isAlive() && g.team() == holder.team())
			.stream().findFirst().orElse(null);
	}

	/**
	 * One step of the fight for a command post: once the defenders are gone (and, in a stronghold, the general), holding it
	 * wins the place.
	 */
	private static void press(ServerLevel level, String id, Component name, BlockPos post, @Nullable Team foe,
		@Nullable GeneralEntity boss, ServerPlayer player, boolean freeing, Runnable won) {
		Siege siege = SIEGES.computeIfAbsent(id, k -> new Siege(name));
		siege.bar.addPlayer(player);
		if (siege.attacked) {
			return; // counted already, for another unit or player
		}
		siege.attacked = true;
		int defenders = foe == null ? 0 : defenders(level, post, foe).size();
		if (boss != null) {
			siege.bar.setName(Component.translatable("message.militarymod.stronghold_general", name, boss.general()));
		} else if (defenders > 0) {
			siege.bar.setName(Component.translatable(freeing ? "message.militarymod.siege_defenders" : "message.militarymod.place_defenders",
				name, defenders));
		} else {
			siege.progress++;
			siege.bar.setName(Component.translatable(freeing ? "message.militarymod.siege_hold" : "message.militarymod.place_hold", name));
		}
		siege.bar.setProgress(Math.min(1.0F, siege.progress / (float) HOLD));
		if (siege.progress >= HOLD) {
			siege.bar.removeAllPlayers();
			SIEGES.remove(id);
			won.run();
		}
	}

	/** The city changes hands: the garrison gives up, guns and flag go over to the liberator. */
	static void liberate(ServerLevel level, WorldLayout.City city, ServerPlayer player) {
		Team team = Teams.of(player);
		Territory.Place place = Territory.of(city);
		Territory.claim(level.getServer(), place, team);
		BlockPos post = place.post();
		if (city.occupied) {
			clearUp(level, city, team, player);
			for (BlockPos cloth : CityBuilder.flagCloth(post)) {
				level.setBlockAndUpdate(cloth, CityBuilder.flag(team));
			}
		}
		// people come out to cheer
		for (CivilianEntity civilian : level.getEntitiesOfClass(CivilianEntity.class, new AABB(post).inflate(80.0, 30.0, 80.0))) {
			civilian.cheer();
		}
		int reward = city.kind == WorldLayout.Kind.METROPOLIS ? 300 : city.kind == WorldLayout.Kind.CITY ? 180 : 100;
		player.giveExperiencePoints(city.occupied ? reward : 50);
		level.playSound(null, post, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.MASTER, 1.0F, 1.0F);
		for (ServerPlayer other : level.getServer().getPlayerList().getPlayers()) {
			other.sendSystemMessage(Component.translatable(city.occupied ? "message.militarymod.city_liberated" : "message.militarymod.place_taken",
				city.name, player.getDisplayName()).withStyle(ChatFormatting.GREEN));
		}
		title(player, Component.literal(city.name).withStyle(ChatFormatting.GREEN),
			Component.translatable(city.occupied ? "message.militarymod.siege_won" : "message.militarymod.place_won")
				.withStyle(ChatFormatting.GREEN));
	}

	/** Deals with whatever of the occupation is loaded: soldiers, tanks, sentry guns and missile sites. */
	private static void clearUp(ServerLevel level, WorldLayout.City city, Team team, ServerPlayer player) {
		AABB box = new AABB(city.x - city.half - 24, 40, city.z - city.half - 24, city.x + city.half + 24, 200, city.z + city.half + 24);
		for (SoldierEntity soldier : level.getEntitiesOfClass(SoldierEntity.class, box,
			s -> s.isAlive() && s.isGarrison() && s.team() == CityBuilder.ENEMY && s.getVehicle() == null)) {
			if (team != null && team != CityBuilder.ENEMY) {
				soldier.changeTeam(team);
				soldier.setGarrison(false);
				soldier.orderGuard(soldier.blockPosition(), 12);
			} else {
				level.sendParticles(ParticleTypes.POOF, soldier.getX(), soldier.getY() + 1.0, soldier.getZ(), 8, 0.3, 0.6, 0.3, 0.02);
				soldier.discard();
			}
		}
		for (TankEntity tank : level.getEntitiesOfClass(TankEntity.class, box, t -> t.isAlive() && t.garrison() == CityBuilder.ENEMY)) {
			tank.setGarrison(team == CityBuilder.ENEMY ? null : team);
		}
		CityPlan.Garrison garrison = CityPlan.of(city).garrison;
		for (CityPlan.Gun gun : garrison.guns()) {
			BlockPos at = gun.pos().above();
			if (level.isLoaded(at) && level.getBlockEntity(at) instanceof SentryTurretBlockEntity turret && turret.team() == CityBuilder.ENEMY) {
				turret.setTeam(team);
				turret.setOwner(player.getUUID());
			}
		}
		for (BlockPos at : garrison.sams()) {
			if (level.isLoaded(at) && level.getBlockEntity(at) instanceof SamSiteBlockEntity sam && sam.team() == CityBuilder.ENEMY) {
				sam.setTeam(team);
				sam.setOwner(player.getUUID());
			}
		}
	}

	static void clear() {
		SIEGES.values().forEach(siege -> siege.bar.removeAllPlayers());
		SIEGES.clear();
		LAST_CITY.clear();
		LAST_PLACE.clear();
		HINTED.clear();
	}

	// ------------------------------------------------------------------ /arsenal city

	static void register() {
		net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
			dispatcher.register(Commands.literal("arsenal").then(Commands.literal("city")
				.executes(ctx -> list(ctx.getSource(), false))
				.then(Commands.literal("occupied").executes(ctx -> list(ctx.getSource(), true))))));
	}

	private static int list(CommandSourceStack source, boolean occupiedOnly) throws CommandSyntaxException {
		ServerPlayer player = source.getPlayerOrException();
		ServerLevel level = player.level();
		WorldLayout layout = level.dimension() == Level.OVERWORLD ? layout(level) : null;
		if (layout == null) {
			source.sendFailure(Component.translatable("message.militarymod.city_wrong_world"));
			return 0;
		}
		int x = player.getBlockX();
		int z = player.getBlockZ();
		List<WorldLayout.City> cities = new ArrayList<>(layout.citiesAround(x, z, 3));
		if (occupiedOnly) {
			cities.removeIf(c -> !c.occupied || CityState.isLiberated(c.id()));
		}
		cities.sort(Comparator.comparingDouble(c -> Math.hypot(c.x - x, c.z - z)));
		int count = Math.min(6, cities.size());
		source.sendSuccess(() -> Component.translatable("message.militarymod.city_list").withStyle(ChatFormatting.GOLD), false);
		for (WorldLayout.City city : cities.subList(0, count)) {
			int distance = (int) Math.hypot(city.x - x, city.z - z);
			// compass: 0 north, going clockwise in eighths
			int heading = Math.floorMod((int) Math.round(Math.atan2(city.x - x, z - city.z) / (Math.PI / 4.0)), 8);
			boolean enemy = city.occupied && !CityState.isLiberated(city.id());
			source.sendSuccess(() -> {
				MutableComponent line = Component.translatable("message.militarymod.city_line", city.name, kind(city), distance,
					Component.translatable("compass." + heading), city.x, city.z);
				if (enemy) {
					line.append(Component.literal(" ")).append(Component.translatable("message.militarymod.city_tag_occupied").withStyle(ChatFormatting.RED));
				}
				return line;
			}, false);
		}
		return count;
	}
}
