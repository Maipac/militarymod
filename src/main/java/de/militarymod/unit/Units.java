package de.militarymod.unit;

import de.militarymod.army.Army;
import de.militarymod.MilitaryMod;
import de.militarymod.entity.Crewed;
import de.militarymod.entity.FighterJetEntity;
import de.militarymod.entity.SoldierEntity;
import de.militarymod.team.Team;
import de.militarymod.team.Teams;
import de.militarymod.world.CityWatcher;
import de.militarymod.world.MilitaryWorld;
import de.militarymod.world.Territory;
import de.militarymod.world.WorldLayout;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Everything that happens to the {@link MilitaryUnit units} while the game runs: who belongs to them, who sits where,
 * what they are ordered to do, and keeping the world around them running while they are at it.
 */
public final class Units {
	public static final int MAX_UNITS = 16;
	/** A soldier walks to (or is called into) a post from this far. */
	private static final double BOARD_RANGE = 128.0;
	/** Without any vehicle given to a member, "mount" takes the player's vehicles this close to the unit. */
	private static final double VEHICLE_RANGE = 32.0;
	/** How long an order waits for members whose surroundings are still being loaded. */
	private static final int PENDING = 200;
	/** The unit counts as at its base this close to it. */
	private static final double HOME_RANGE = 64.0;
	/** A unit counts as at a command post this close to it (tank destroyers keep 30 blocks). */
	private static final double AT_POST = 32.0;
	/** A unit this close to a command post goes after its defenders (who stand at most 40 blocks to each side of it). */
	private static final double HUNT_RANGE = 64.0;
	/** Places kept running for units at most (each a few chunks). */
	private static final int MAX_KEPT = 64;

	/** Keeps the world around members running for a little while; renewed as long as their unit has something to do. */
	private static final TicketType TICKET = new TicketType(100L, TicketType.FLAG_LOADING | TicketType.FLAG_SIMULATION);
	private static int timer;

	private Units() {}

	public static void init() {
		Registry.register(BuiltInRegistries.TICKET_TYPE, MilitaryMod.id("unit"), TICKET);
		ServerTickEvents.END_SERVER_TICK.register(Units::tick);
		UnitMenu.init();
	}

	// ------------------------------------------------------------------ units and their members

	public static @Nullable MilitaryUnit selected(ServerPlayer player) {
		return UnitData.get(server(player)).selected(player.getUUID());
	}

	public static List<MilitaryUnit> of(ServerPlayer player) {
		return UnitData.get(server(player)).of(player.getUUID());
	}

	static @Nullable MilitaryUnit get(ServerPlayer player, UUID id) {
		MilitaryUnit unit = UnitData.get(server(player)).units.get(id);
		return unit != null && unit.owner.equals(player.getUUID()) ? unit : null;
	}

	static void select(ServerPlayer player, @Nullable MilitaryUnit unit) {
		UnitData.get(server(player)).select(player.getUUID(), unit);
	}

	/** The tablet moves on to the player's next unit, after the last one to "no unit". */
	public static void selectNext(ServerPlayer player) {
		List<MilitaryUnit> units = of(player);
		MilitaryUnit now = selected(player);
		int next = now == null ? 0 : units.indexOf(now) + 1;
		MilitaryUnit unit = next < units.size() ? units.get(next) : null;
		select(player, unit);
		player.sendOverlayMessage(unit == null
			? Component.translatable("message.militarymod.unit_none").withStyle(ChatFormatting.YELLOW)
			: Component.translatable("message.militarymod.unit_selected", unit.name, unit.alive()).withStyle(ChatFormatting.AQUA));
	}

	/** A new empty unit, which the tablet now speaks to; null when the player has as many as can be. */
	public static @Nullable MilitaryUnit create(ServerPlayer player) {
		UnitData data = UnitData.get(server(player));
		List<MilitaryUnit> own = data.of(player.getUUID());
		if (own.size() >= MAX_UNITS) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.unit_too_many", MAX_UNITS).withStyle(ChatFormatting.RED));
			return null;
		}
		int number = 1;
		while (true) {
			String name = "Einheit " + number;
			if (own.stream().noneMatch(u -> u.name.equals(name))) {
				MilitaryUnit unit = new MilitaryUnit(UUID.randomUUID(), player.getUUID(), name);
				data.units.put(unit.id, unit);
				data.select(player.getUUID(), unit);
				return unit;
			}
			number++;
		}
	}

	static void rename(ServerPlayer player, MilitaryUnit unit, String name) {
		String clean = name.strip();
		if (clean.isEmpty()) {
			return;
		}
		unit.name = clean.substring(0, Math.min(clean.length(), MilitaryUnit.MAX_NAME));
		for (SoldierEntity s : loaded(server(player), unit)) {
			s.setUnit(unit.id, unit.name);
		}
		changed(server(player));
	}

	static void disband(ServerPlayer player, MilitaryUnit unit) {
		for (SoldierEntity s : loaded(server(player), unit)) {
			s.setUnit(null, "");
		}
		UnitData data = UnitData.get(server(player));
		data.units.remove(unit.id);
		data.selected.values().remove(unit.id);
		data.setDirty();
	}

	/** Takes a soldier of the player's into the unit (out of any other). False when it is full or not theirs. */
	public static boolean add(ServerPlayer player, MilitaryUnit unit, SoldierEntity soldier) {
		if (!soldier.isAlive() || !soldier.canCommand(player) || soldier.isPatrol() || soldier.isGarrison()) {
			return false;
		}
		if (unit.member(soldier.getUUID()) != null) {
			return true;
		}
		if (unit.members.size() >= MilitaryUnit.MAX_MEMBERS) {
			unit.members.removeIf(m -> m.fallen); // the fallen make room
		}
		if (unit.members.size() >= MilitaryUnit.MAX_MEMBERS) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.squad_full", MilitaryUnit.MAX_MEMBERS).withStyle(ChatFormatting.RED));
			return false;
		}
		UnitData data = UnitData.get(server(player));
		MilitaryUnit before = data.unitOf(soldier.getUUID());
		if (before != null) {
			before.members.removeIf(m -> m.id.equals(soldier.getUUID()));
		}
		MilitaryUnit.Member member = new MilitaryUnit.Member(soldier.getUUID(), soldier.role().getSerializedName(),
			GlobalPos.of(soldier.level().dimension(), soldier.blockPosition()));
		unit.members.add(member);
		soldier.setOwner(player.getUUID());
		soldier.setUnit(unit.id, unit.name);
		observe(soldier, member);
		data.setDirty();
		return true;
	}

	public static void remove(ServerPlayer player, MilitaryUnit unit, UUID soldier) {
		MilitaryUnit.Member member = unit.member(soldier);
		if (member == null) {
			return;
		}
		Entity e = find(server(player), soldier, member.pos);
		if (e instanceof SoldierEntity s) {
			s.setUnit(null, "");
		}
		unit.members.remove(member);
		changed(server(player));
	}

	public static boolean contains(MilitaryUnit unit, UUID soldier) {
		return unit.member(soldier) != null;
	}

	/** A soldier died: the place stays, so that the unit's base can fill it again. */
	public static void fallen(SoldierEntity soldier) {
		if (soldier.unit() == null || !(soldier.level() instanceof ServerLevel level)) {
			return;
		}
		MilitaryUnit unit = UnitData.get(level.getServer()).units.get(soldier.unit());
		MilitaryUnit.Member member = unit == null ? null : unit.member(soldier.getUUID());
		if (member == null || member.fallen) {
			return;
		}
		member.fallen = true;
		member.health = 0;
		changed(level.getServer());
		ServerPlayer owner = level.getServer().getPlayerList().getPlayer(unit.owner);
		if (owner != null) {
			owner.sendSystemMessage(Component.translatable("message.militarymod.unit_fallen", unit.name,
				Component.translatable("entity.militarymod.soldier." + member.role), unit.alive()).withStyle(ChatFormatting.RED));
		}
	}

	/** A soldier was sent away (returned as an item): no longer a member. */
	public static void gone(SoldierEntity soldier) {
		if (soldier.unit() == null || !(soldier.level() instanceof ServerLevel level)) {
			return;
		}
		MilitaryUnit unit = UnitData.get(level.getServer()).units.get(soldier.unit());
		if (unit != null && unit.members.removeIf(m -> m.id.equals(soldier.getUUID()) && !m.fallen)) {
			changed(level.getServer());
		}
	}

	/** A soldier who was away (unloaded) when the unit changed learns about it. */
	public static void check(SoldierEntity soldier) {
		if (soldier.unit() == null || !(soldier.level() instanceof ServerLevel level)) {
			return;
		}
		MilitaryUnit unit = UnitData.get(level.getServer()).units.get(soldier.unit());
		if (unit == null || unit.member(soldier.getUUID()) == null) {
			soldier.setUnit(null, "");
		} else {
			soldier.setUnit(unit.id, unit.name);
		}
	}

	/** Which of the unit's posted members this one is (0 for the first, and for a soldier of no unit). */
	public static int wingSlot(SoldierEntity soldier) {
		if (soldier.unit() == null || !(soldier.level() instanceof ServerLevel level)) {
			return 0;
		}
		MilitaryUnit unit = UnitData.get(level.getServer()).units.get(soldier.unit());
		int slot = 0;
		if (unit != null) {
			for (MilitaryUnit.Member m : unit.members) {
				if (m.id.equals(soldier.getUUID())) {
					return slot % 6;
				}
				if (!m.fallen && m.vehicle != null) {
					slot++;
				}
			}
		}
		return 0;
	}

	/** The members that are in the loaded world and alive. */
	static List<SoldierEntity> loaded(MinecraftServer server, MilitaryUnit unit) {
		List<SoldierEntity> soldiers = new ArrayList<>();
		for (MilitaryUnit.Member m : unit.members) {
			if (!m.fallen && find(server, m.id, m.pos) instanceof SoldierEntity s && s.isAlive()) {
				soldiers.add(s);
			}
		}
		return soldiers;
	}

	static @Nullable Entity find(MinecraftServer server, UUID id, @Nullable GlobalPos hint) {
		ServerLevel first = hint == null ? null : server.getLevel(hint.dimension());
		Entity e = first == null ? null : first.getEntity(id);
		if (e != null) {
			return e;
		}
		for (ServerLevel level : server.getAllLevels()) {
			e = level.getEntity(id);
			if (e != null) {
				return e;
			}
		}
		return null;
	}

	/** Notes where a member is, how they are and where they sit. */
	private static boolean observe(SoldierEntity s, MilitaryUnit.Member m) {
		GlobalPos pos = GlobalPos.of(s.level().dimension(), s.blockPosition());
		int health = Math.round(100.0F * s.getHealth() / s.getMaxHealth());
		boolean changed = !pos.equals(m.pos) || health != m.health;
		m.pos = pos;
		m.health = health;
		m.role = s.role().getSerializedName();
		Entity ride = s.getVehicle();
		if (ride instanceof Crewed || ride instanceof FighterJetEntity) {
			boolean driver = ride instanceof Crewed c ? c.npcDriver() == s : ((FighterJetEntity) ride).aiPilot() == s;
			changed |= !ride.getUUID().equals(m.vehicle) || driver != m.driver;
			m.vehicle = ride.getUUID();
			m.vehicleName = ride.getType().getDescriptionId();
			m.driver = driver;
		}
		return changed;
	}

	// ------------------------------------------------------------------ posts

	/** Whether the player may put soldiers into this vehicle or aircraft. */
	static boolean usable(Entity e, ServerPlayer player) {
		if (!e.isAlive()) {
			return false;
		}
		if (e instanceof Crewed c) {
			return c.mayCommand(player) && c.crewObeys(player);
		}
		if (e instanceof FighterJetEntity jet) {
			return jet.pilotSeatFree() || jet.aiPilot() != null && jet.aiPilot().canCommand(player);
		}
		return false;
	}

	private static boolean full(Crewed vehicle) {
		return vehicle.vehicle().getPassengers().size() >= vehicle.crewSeats();
	}

	/** Puts a soldier on a seat of the vehicle (or in the cockpit). */
	private static boolean seat(SoldierEntity soldier, Entity vehicle, ServerPlayer player) {
		if (soldier.level() != vehicle.level()) {
			return false;
		}
		if (vehicle instanceof FighterJetEntity jet) {
			return jet.seatPilot(soldier);
		}
		if (!(vehicle instanceof Crewed c) || full(c)) {
			return false;
		}
		soldier.orderIdle();
		if (!soldier.startRiding(vehicle, true, true)) {
			return false;
		}
		c.crewJoined(player);
		return true;
	}

	/** Out of whatever the soldier rides in; not out of an aircraft in flight. From a ship they go to the player. */
	private static boolean leave(SoldierEntity soldier, ServerPlayer player) {
		Entity ride = soldier.getVehicle();
		if (ride == null) {
			return true;
		}
		if (ride instanceof FighterJetEntity jet && !jet.onGround()) {
			return false;
		}
		soldier.stopRiding();
		soldier.orderIdle();
		if (ride instanceof Crewed c && c.afloat() && player.level() == soldier.level()) {
			soldier.teleportTo(player.getX(), player.getY(), player.getZ());
		}
		return true;
	}

	/** Gives a member a post: a vehicle, or with null, on foot. */
	static void assign(ServerPlayer player, MilitaryUnit unit, UUID soldierId, @Nullable UUID vehicleId) {
		MilitaryUnit.Member m = unit.member(soldierId);
		if (m == null || m.fallen) {
			return;
		}
		MinecraftServer server = server(player);
		SoldierEntity soldier = find(server, soldierId, m.pos) instanceof SoldierEntity s && s.isAlive() ? s : null;
		if (vehicleId == null) {
			if (soldier != null && !leave(soldier, player)) {
				tell(player, ChatFormatting.RED, "message.militarymod.unit_in_flight");
				return;
			}
			m.vehicle = null;
			m.vehicleName = "";
			m.driver = false;
		} else {
			Entity vehicle = find(server, vehicleId, m.pos);
			if (vehicle == null || !usable(vehicle, player)) {
				tell(player, ChatFormatting.RED, "message.militarymod.unit_vehicle_gone");
				return;
			}
			if (soldier == null) {
				tell(player, ChatFormatting.RED, "message.militarymod.unit_soldier_away");
				return;
			}
			if (soldier.getVehicle() != vehicle) {
				if (soldier.level() != vehicle.level() || soldier.distanceTo(vehicle) > BOARD_RANGE) {
					tell(player, ChatFormatting.RED, "message.militarymod.unit_too_far", vehicle.getName());
					return;
				}
				if (vehicle instanceof Crewed c && full(c) || vehicle instanceof FighterJetEntity jet && !jet.pilotSeatFree()) {
					tell(player, ChatFormatting.RED, "message.militarymod.convoy_full");
					return;
				}
				if (!leave(soldier, player) || !seat(soldier, vehicle, player)) {
					tell(player, ChatFormatting.RED, "message.militarymod.unit_in_flight");
					return;
				}
			}
			observe(soldier, m);
			if (unit.mission == MilitaryUnit.Mission.FOLLOW || unit.mission == MilitaryUnit.Mission.ESCORT) {
				apply(server, unit, null);
			}
		}
		changed(server);
	}

	/**
	 * Everybody gets in: each member into the post they were given, the others onto free seats of the unit's land
	 * vehicles. Returns how many got in.
	 */
	static int board(ServerPlayer player, MilitaryUnit unit) {
		MinecraftServer server = server(player);
		List<SoldierEntity> soldiers = loaded(server, unit);
		List<Crewed> land = new ArrayList<>();
		int boarded = 0;
		// drivers first, so that they take the wheel
		List<MilitaryUnit.Member> posts = new ArrayList<>(unit.members);
		posts.sort(Comparator.comparing((MilitaryUnit.Member m) -> !m.driver));
		for (MilitaryUnit.Member m : posts) {
			if (m.fallen || m.vehicle == null) {
				continue;
			}
			Entity vehicle = find(server, m.vehicle, m.pos);
			if (vehicle == null || !usable(vehicle, player)) {
				continue;
			}
			if (vehicle instanceof Crewed c && !c.afloat() && !land.contains(c)) {
				land.add(c);
			}
			SoldierEntity s = soldiers.stream().filter(e -> e.getUUID().equals(m.id)).findFirst().orElse(null);
			if (s != null && !s.isPassenger() && s.distanceTo(vehicle) <= BOARD_RANGE && seat(s, vehicle, player)) {
				observe(s, m);
				boarded++;
			}
		}
		List<SoldierEntity> waiting = new ArrayList<>(soldiers);
		waiting.removeIf(s -> s.isPassenger() || unit.member(s.getUUID()).vehicle != null);
		if (waiting.isEmpty()) {
			return boarded;
		}
		if (land.isEmpty()) {
			// no vehicle given to anyone: the player's vehicles standing around the unit
			AABB box = waiting.getFirst().getBoundingBox().inflate(VEHICLE_RANGE, 12.0, VEHICLE_RANGE);
			for (Mob mob : waiting.getFirst().level().getEntitiesOfClass(Mob.class, box, m -> m instanceof Crewed c && !c.afloat() && usable(m, player))) {
				land.add((Crewed) mob);
			}
		}
		// a driver for everybody first, then one after the other into each vehicle
		for (Crewed c : land) {
			if (c.helmsman() == null && !waiting.isEmpty()) {
				boarded += takeNearest(player, unit, c, waiting);
			}
		}
		boolean more = true;
		while (more) {
			more = false;
			for (Crewed c : land) {
				int got = takeNearest(player, unit, c, waiting);
				boarded += got;
				more |= got > 0;
			}
		}
		return boarded;
	}

	private static int takeNearest(ServerPlayer player, MilitaryUnit unit, Crewed vehicle, List<SoldierEntity> waiting) {
		Entity e = vehicle.vehicle();
		SoldierEntity s = waiting.stream().filter(w -> w.level() == e.level() && w.distanceTo(e) <= BOARD_RANGE)
			.min(Comparator.comparingDouble(e::distanceToSqr)).orElse(null);
		if (s == null || full(vehicle) || !seat(s, e, player)) {
			return 0;
		}
		waiting.remove(s);
		observe(s, unit.member(s.getUUID()));
		return 1;
	}

	/** Everybody but the drivers and pilots gets out of the land vehicles. Returns how many got out. */
	static List<SoldierEntity> unload(ServerPlayer player, MilitaryUnit unit) {
		List<SoldierEntity> out = new ArrayList<>();
		for (SoldierEntity s : loaded(server(player), unit)) {
			if (s.getVehicle() instanceof Crewed c && !c.afloat() && c.npcDriver() != s) {
				s.stopRiding();
				out.add(s);
			}
		}
		return out;
	}

	public static void mount(ServerPlayer player, MilitaryUnit unit) {
		int boarded = board(player, unit);
		if (boarded == 0) {
			tell(player, ChatFormatting.YELLOW, "message.militarymod.unit_mount_nobody", unit.name);
			return;
		}
		mounted(player, unit);
		tell(player, ChatFormatting.GREEN, "message.militarymod.unit_mounted", unit.name, boarded);
	}

	/** After getting in: a unit that is on the move goes on, any other waits in its vehicles for the next order. */
	private static void mounted(ServerPlayer player, MilitaryUnit unit) {
		if (unit.mission != MilitaryUnit.Mission.FOLLOW && unit.mission != MilitaryUnit.Mission.ESCORT) {
			unit.mission = MilitaryUnit.Mission.HOLD; // drivers who were guarding a place stop too
		}
		apply(server(player), unit, null);
		changed(server(player));
	}

	public static void dismount(ServerPlayer player, MilitaryUnit unit) {
		List<SoldierEntity> out = unload(player, unit);
		if (out.isEmpty()) {
			tell(player, ChatFormatting.YELLOW, "message.militarymod.dismount_nobody");
			return;
		}
		switch (unit.mission) {
			case GUARD, DEFEND, ASSAULT, CONQUER, HOME -> apply(server(player), unit, null);
			default -> out.forEach(s -> {
				s.setOwner(player.getUUID());
				s.orderFollow();
			});
		}
		tell(player, ChatFormatting.YELLOW, "message.militarymod.unit_dismounted", unit.name, out.size());
	}

	/** Mounts, or if nobody can get in any more, gets everybody out. */
	public static void toggleMount(ServerPlayer player, MilitaryUnit unit) {
		boolean waiting = loaded(server(player), unit).stream().anyMatch(s -> !s.isPassenger());
		if (waiting && board(player, unit) > 0) {
			mounted(player, unit);
			tell(player, ChatFormatting.GREEN, "message.militarymod.unit_mounted", unit.name,
				loaded(server(player), unit).stream().filter(Entity::isPassenger).count());
		} else {
			dismount(player, unit);
		}
	}

	// ------------------------------------------------------------------ orders

	/** Gives the whole unit an order; members that are far away hear it as soon as their surroundings are loaded. */
	public static void order(ServerPlayer player, MilitaryUnit unit, MilitaryUnit.Mission mission, @Nullable GlobalPos target,
			@Nullable UUID escort, @Nullable LivingEntity creature) {
		MinecraftServer server = server(player);
		if (unit.alive() == 0) {
			tell(player, ChatFormatting.RED, "message.militarymod.unit_empty", unit.name);
			return;
		}
		Territory.Place place = null;
		if (target != null && server.getLevel(target.dimension()) instanceof ServerLevel level) {
			place = Territory.at(level, target.pos());
			// storming a base or an outpost that is not ours means taking it: on to its command post
			if (place != null && !place.kind().city() && creature == null
					&& (mission == MilitaryUnit.Mission.ASSAULT || mission == MilitaryUnit.Mission.CONQUER)
					&& !Territory.holder(server, place).heldBy(Teams.of(player))) {
				mission = MilitaryUnit.Mission.CONQUER;
				target = GlobalPos.of(target.dimension(), place.post());
			}
		}
		if (mission == MilitaryUnit.Mission.CONQUER) {
			board(player, unit); // ride there as far as there is room
		}
		unit.mission = mission;
		unit.target = target;
		unit.escort = escort;
		unit.place = "";
		if (target != null && server.getLevel(target.dimension()) instanceof ServerLevel level) {
			WorldLayout.City city = MilitaryWorld.cityAt(level, target.pos().getX(), target.pos().getZ());
			unit.place = city != null ? city.name : place != null && !place.kind().city() ? place.name() : "";
		}
		apply(server, unit, creature);
		int loaded = loaded(server, unit).size();
		unit.pending = loaded < unit.alive() ? PENDING : 0;
		if (unit.pending > 0) {
			keep(server, unit, new HashSet<>());
		}
		changed(server);
		Component what = describe(unit);
		player.sendOverlayMessage((unit.pending > 0
			? Component.translatable("message.militarymod.unit_order_later", unit.name, what, loaded, unit.alive())
			: Component.translatable("message.militarymod.unit_order", unit.name, what, loaded)).withStyle(ChatFormatting.GREEN));
	}

	/** The order in words, for messages and the menu. */
	static Component describe(MilitaryUnit unit) {
		GlobalPos target = unit.target;
		Object where = !unit.place.isEmpty() ? unit.place
			: target == null ? "" : target.pos().getX() + " " + target.pos().getY() + " " + target.pos().getZ();
		return Component.translatable("unit.militarymod.mission." + unit.mission.key(), where);
	}

	public static void patrol(ServerPlayer player, MilitaryUnit unit, List<BlockPos> route) {
		unit.route = List.copyOf(route);
		order(player, unit, MilitaryUnit.Mission.PATROL, GlobalPos.of(player.level().dimension(), route.getLast()), null, null);
	}

	/** Passes the unit's order on to the members that are loaded. */
	private static void apply(MinecraftServer server, MilitaryUnit unit, @Nullable LivingEntity creature) {
		ServerPlayer owner = server.getPlayerList().getPlayer(unit.owner);
		if (owner == null || unit.mission == MilitaryUnit.Mission.NONE) {
			return;
		}
		List<SoldierEntity> soldiers = loaded(server, unit);
		ServerLevel level = unit.target == null ? owner.level() : server.getLevel(unit.target.dimension());
		if (level == null) {
			return;
		}
		BlockPos pos = unit.target == null ? null : unit.target.pos();
		if (pos != null) {
			soldiers.removeIf(s -> s.level() != level);
		}
		Orders.Group group = Orders.Group.of(soldiers, pos == null ? owner.position() : Vec3.atCenterOf(pos));
		for (SoldierEntity s : soldiers) {
			s.setOwner(unit.owner);
		}
		switch (unit.mission) {
			case FOLLOW -> Orders.follow(owner, group);
			case HOLD -> Orders.hold(group);
			case PATROL -> {
				if (!unit.route.isEmpty()) {
					Orders.patrol(group, unit.route);
				}
			}
			case GUARD, HOME -> {
				if (pos != null) {
					Orders.guard(group, pos);
				}
			}
			case ASSAULT, CONQUER -> {
				if (pos != null) {
					Orders.assault(group, pos, creature);
				}
			}
			case DEFEND -> {
				if (pos != null) {
					Orders.Defence defence = Orders.defend(level, group, pos);
					Orders.marker(level, defence.posts());
				}
			}
			case ESCORT -> {
				Entity escorted = unit.escort == null ? null : find(server, unit.escort, null);
				if (escorted != null) {
					Orders.escort(owner, group, escorted);
				} else {
					Orders.follow(owner, group);
				}
			}
			default -> {
			}
		}
		if (pos != null && unit.mission != MilitaryUnit.Mission.DEFEND) {
			Orders.marker(level, List.of(pos));
		}
		Orders.acknowledge(level, group);
	}

	// ------------------------------------------------------------------ the unit's base

	static void setHome(ServerPlayer player, MilitaryUnit unit) {
		unit.home = GlobalPos.of(player.level().dimension(), player.blockPosition());
		changed(server(player));
		tell(player, ChatFormatting.GREEN, "message.militarymod.unit_home_set", unit.name);
	}

	/** Whether the fallen can be replaced now: the unit has to be at its base (or be wiped out). */
	static boolean atHome(MinecraftServer server, MilitaryUnit unit) {
		GlobalPos home = unit.home;
		if (home == null) {
			return false;
		}
		if (unit.alive() == 0) {
			return true;
		}
		for (MilitaryUnit.Member m : unit.members) {
			if (!m.fallen && m.pos.dimension() == home.dimension() && m.pos.pos().closerThan(home.pos(), HOME_RANGE)) {
				return true;
			}
		}
		return false;
	}

	/** New soldiers at the base for the fallen, each for a soldier item of the same kind (free in creative). */
	static void reinforce(ServerPlayer player, MilitaryUnit unit) {
		MinecraftServer server = server(player);
		GlobalPos home = unit.home;
		if (home == null) {
			tell(player, ChatFormatting.RED, "message.militarymod.unit_no_home");
			return;
		}
		List<MilitaryUnit.Member> fallen = unit.members.stream().filter(m -> m.fallen).toList();
		if (fallen.isEmpty()) {
			tell(player, ChatFormatting.YELLOW, "message.militarymod.unit_none_fallen");
			return;
		}
		if (!atHome(server, unit)) {
			tell(player, ChatFormatting.RED, "message.militarymod.unit_not_home", unit.name);
			return;
		}
		ServerLevel level = server.getLevel(home.dimension());
		if (level == null || !level.isLoaded(home.pos())) {
			if (level != null) {
				level.getChunkSource().addTicketWithRadius(TICKET, ChunkPos.containing(home.pos()), 3);
			}
			tell(player, ChatFormatting.YELLOW, "message.militarymod.unit_home_loading");
			return;
		}
		Team team = Teams.of(player);
		if (team == null) {
			team = MilitaryWorld.defaultTeam(server);
		}
		int arrived = 0;
		int missing = 0;
		int place = 0;
		for (MilitaryUnit.Member m : fallen) {
			SoldierEntity.Role role = SoldierEntity.Role.byName(m.role);
			// the fallen have left the roll: the army may have been filled up since
			if (Army.room(player) < 1) {
				Army.makeRoom(player, 1);
				missing++;
				continue;
			}
			ItemStack paid = player.isCreative() ? ItemStack.EMPTY : findItem(player, role.spawnItem());
			if (!player.isCreative() && paid.isEmpty()) {
				missing++;
				continue;
			}
			SoldierEntity soldier = de.militarymod.entity.ModEntities.SOLDIER.create(level, EntitySpawnReason.SPAWN_ITEM_USE);
			if (soldier == null) {
				break;
			}
			BlockPos at = home.pos().offset(place % 5 - 2, 0, place / 5 % 5 - 2);
			place++;
			soldier.snapTo(at.getX() + 0.5, home.pos().getY(), at.getZ() + 0.5, player.getYRot(), 0.0F);
			soldier.setup(team, role);
			soldier.setOwner(player.getUUID());
			soldier.setUnit(unit.id, unit.name);
			level.addFreshEntity(soldier);
			paid.shrink(1);
			m.id = soldier.getUUID();
			m.fallen = false;
			m.health = 100;
			m.pos = GlobalPos.of(level.dimension(), soldier.blockPosition());
			Entity post = m.vehicle == null ? null : find(server, m.vehicle, home);
			if (post == null || post.level() != level || !usable(post, player) || post.distanceTo(soldier) > HOME_RANGE || !seat(soldier, post, player)) {
				m.driver = false;
			}
			arrived++;
		}
		if (arrived > 0) {
			apply(server, unit, null);
			changed(server);
		}
		tell(player, missing == 0 ? ChatFormatting.GREEN : ChatFormatting.YELLOW,
			missing == 0 ? "message.militarymod.unit_reinforced" : "message.militarymod.unit_reinforced_missing", arrived, missing);
	}

	private static ItemStack findItem(ServerPlayer player, Item item) {
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack stack = player.getInventory().getItem(i);
			if (stack.is(item)) {
				return stack;
			}
		}
		return ItemStack.EMPTY;
	}

	// ------------------------------------------------------------------ while the game runs

	private static void tick(MinecraftServer server) {
		if (++timer < 20) {
			return;
		}
		timer = 0;
		UnitData data = UnitData.get(server);
		Set<Kept> kept = new HashSet<>();
		boolean changed = false;
		for (MilitaryUnit unit : data.units.values()) {
			ServerPlayer owner = server.getPlayerList().getPlayer(unit.owner);
			if (owner == null) {
				continue;
			}
			List<SoldierEntity> soldiers = new ArrayList<>();
			for (MilitaryUnit.Member m : unit.members) {
				if (!m.fallen && find(server, m.id, m.pos) instanceof SoldierEntity s && s.isAlive()) {
					soldiers.add(s);
					changed |= observe(s, m);
				}
			}
			if (unit.pending > 0) {
				unit.pending -= 20;
				if (soldiers.size() >= unit.alive() || unit.pending <= 0) {
					unit.pending = 0;
					apply(server, unit, null);
				}
			}
			if (unit.mission == MilitaryUnit.Mission.CONQUER) {
				changed |= conquer(server, owner, unit, soldiers);
			}
			if (unit.mission.active() || unit.pending > 0) {
				keep(server, unit, kept);
			}
		}
		if (changed) {
			data.setDirty();
		}
	}

	private record Kept(ServerLevel level, long chunk) {}

	/** Keeps the world running around every member (and, on the way somewhere, around the goal). */
	private static void keep(MinecraftServer server, MilitaryUnit unit, Set<Kept> kept) {
		List<GlobalPos> spots = new ArrayList<>();
		for (MilitaryUnit.Member m : unit.members) {
			if (!m.fallen) {
				spots.add(m.pos);
			}
		}
		if (unit.target != null && (unit.pending > 0 || unit.mission == MilitaryUnit.Mission.CONQUER)) {
			spots.add(unit.target);
		}
		for (GlobalPos spot : spots) {
			ServerLevel level = server.getLevel(spot.dimension());
			if (level == null || kept.size() >= MAX_KEPT) {
				continue;
			}
			ChunkPos chunk = ChunkPos.containing(spot.pos());
			if (kept.add(new Kept(level, chunk.pack()))) {
				level.getChunkSource().addTicketWithRadius(TICKET, chunk, 3);
			}
		}
	}

	/**
	 * On the way to take a city: the troops get out of their carriers near the command post; once the city is free the
	 * unit holds it.
	 */
	private static boolean conquer(MinecraftServer server, ServerPlayer owner, MilitaryUnit unit, List<SoldierEntity> soldiers) {
		GlobalPos target = unit.target;
		ServerLevel level = target == null ? null : server.getLevel(target.dimension());
		if (level == null) {
			return false;
		}
		BlockPos post = target.pos();
		WorldLayout.City city = MilitaryWorld.cityAt(level, post.getX(), post.getZ());
		if (city == null && !level.isLoaded(post)) {
			return false; // what stands there is only known once its surroundings are there
		}
		Territory.Place place = city != null ? Territory.of(city) : Territory.at(level, post);
		Territory.Holder holder = place == null ? null : Territory.holder(server, place);
		if (holder == null || holder.heldBy(Teams.of(owner))) {
			unit.mission = MilitaryUnit.Mission.DEFEND;
			apply(server, unit, null);
			if (place != null) {
				owner.sendSystemMessage(Component.translatable("message.militarymod.unit_holds_city", unit.name, place.name())
					.withStyle(ChatFormatting.GREEN));
			}
			return true;
		}
		if (holder.team() != null) {
			hunt(level, post, holder.team(), soldiers);
		}
		for (SoldierEntity s : soldiers) {
			if (s.level() == level && s.getVehicle() instanceof Crewed c && !c.afloat() && c.crewSeats() >= 3
					&& c.vehicle().getPassengers().indexOf(s) >= 2 && horizontal(c.vehicle().position(), post) <= 48.0) {
				s.stopRiding();
				s.orderAssault(post, null);
			}
		}
		return false;
	}

	/**
	 * Once some of the unit are near the command post, those on foot go after the defenders who are left around it (they
	 * often do not see each other from there), and return to the post when nobody is left.
	 */
	private static void hunt(ServerLevel level, BlockPos post, Team foe, List<SoldierEntity> soldiers) {
		// wider than the post itself: the hunt takes them away from it, and they must not turn back halfway
		boolean there = soldiers.stream().anyMatch(s -> s.level() == level && horizontal(s.position(), post) <= HUNT_RANGE);
		List<LivingEntity> left = CityWatcher.defenders(level, post, foe);
		for (SoldierEntity s : soldiers) {
			BlockPos anchor = s.anchor();
			if (s.level() != level || s.getVehicle() != null || anchor == null || s.getTarget() != null) {
				continue;
			}
			LivingEntity next = there ? left.stream().min(Comparator.comparingDouble(s::distanceToSqr)).orElse(null) : null;
			BlockPos to = next == null ? post : next.blockPosition();
			boolean sent = next == null ? anchor.distSqr(post) <= 16.0 * 16.0 : anchor.distSqr(to) <= 9.0;
			if (!sent) {
				s.orderAssault(to, null);
			} else if (next != null && horizontal(s.position(), to) <= 8.0 && s.tickCount % 100 < 20 && !s.hasLineOfSight(next)) {
				s.stormTo(to); // right below or behind them: up the tower, through the wall
			}
		}
	}

	private static double horizontal(Vec3 from, BlockPos to) {
		double dx = from.x - to.getX() - 0.5;
		double dz = from.z - to.getZ() - 0.5;
		return Math.sqrt(dx * dx + dz * dz);
	}

	/** A unit at work in a city: taking it, or holding it. */
	public record Claim(ServerPlayer owner, BlockPos post, boolean attacking, boolean atPost) {}

	/** The units in this level that are taking or holding a place, for {@code CityWatcher}. */
	public static List<Claim> claims(ServerLevel level) {
		List<Claim> claims = new ArrayList<>();
		for (MilitaryUnit unit : UnitData.get(level.getServer()).units.values()) {
			boolean attacking = unit.mission == MilitaryUnit.Mission.CONQUER;
			if (!attacking && unit.mission != MilitaryUnit.Mission.DEFEND || unit.target == null || unit.target.dimension() != level.dimension()) {
				continue;
			}
			ServerPlayer owner = level.getServer().getPlayerList().getPlayer(unit.owner);
			if (owner == null) {
				continue;
			}
			BlockPos post = unit.target.pos();
			boolean there = false;
			for (SoldierEntity s : loaded(level.getServer(), unit)) {
				there |= s.level() == level && horizontal(s.position(), post) <= AT_POST && Math.abs(s.getY() - post.getY()) <= 16.0;
			}
			claims.add(new Claim(owner, post, attacking, there));
		}
		return claims;
	}

	// ------------------------------------------------------------------ the map

	/**
	 * A unit as the map shows it, in one level: where its first living soldier was last seen, its base and where its order
	 * leads (each null when there is none there).
	 */
	public record Marker(UUID id, String name, Component order, int alive, @Nullable BlockPos at, @Nullable BlockPos home,
			@Nullable BlockPos target) {}

	public static List<Marker> markers(ServerPlayer player, ServerLevel level) {
		List<Marker> markers = new ArrayList<>();
		for (MilitaryUnit unit : of(player)) {
			BlockPos at = null;
			for (MilitaryUnit.Member m : unit.members) {
				if (!m.fallen && m.pos.dimension() == level.dimension()) {
					Entity seen = level.getEntity(m.id);
					at = seen != null ? seen.blockPosition() : m.pos.pos();
					if (m.driver) {
						break;
					}
				}
			}
			markers.add(new Marker(unit.id, unit.name, describe(unit), unit.alive(), at, here(unit.home, level),
				unit.mission.active() ? here(unit.target, level) : null));
		}
		return markers;
	}

	private static @Nullable BlockPos here(@Nullable GlobalPos pos, ServerLevel level) {
		return pos != null && pos.dimension() == level.dimension() ? pos.pos() : null;
	}

	/** Sends a unit to a place from the map: to take it, or to defend it if the player holds it already. */
	public static void sendTo(ServerPlayer player, UUID id, BlockPos post, boolean take) {
		MilitaryUnit unit = get(player, id);
		if (unit != null) {
			order(player, unit, take ? MilitaryUnit.Mission.CONQUER : MilitaryUnit.Mission.DEFEND,
				GlobalPos.of(player.level().dimension(), post), null, null);
		}
	}

	/** Makes a place the base of a unit and sends it there. */
	public static void station(ServerPlayer player, UUID id, BlockPos post) {
		MilitaryUnit unit = get(player, id);
		if (unit != null) {
			unit.home = GlobalPos.of(player.level().dimension(), post);
			changed(server(player));
			tell(player, ChatFormatting.GREEN, "message.militarymod.unit_home_set", unit.name);
			order(player, unit, MilitaryUnit.Mission.HOME, unit.home, null, null);
		}
	}

	// ------------------------------------------------------------------ helpers

	static MinecraftServer server(ServerPlayer player) {
		return player.level().getServer();
	}

	static void changed(MinecraftServer server) {
		UnitData.get(server).setDirty();
	}

	private static void tell(ServerPlayer player, ChatFormatting color, String key, Object... args) {
		player.sendOverlayMessage(Component.translatable(key, args).withStyle(color));
	}
}
