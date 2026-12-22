package de.militarymod.unit;

import de.militarymod.entity.Crewed;
import de.militarymod.entity.FighterJetEntity;
import de.militarymod.entity.SoldierEntity;
import de.militarymod.item.TargetMemoryItem;
import de.militarymod.network.UnitPayloads;
import de.militarymod.network.UnitPayloads.Action;
import de.militarymod.team.Teams;
import de.militarymod.world.MilitaryWorld;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jspecify.annotations.Nullable;

/** The server side of the menu of the units. */
public final class UnitMenu {
	/** Soldiers this close can be taken into a unit from the menu. */
	private static final double RECRUIT_RANGE = 64.0;
	private static final double VEHICLE_RANGE = 128.0;
	private static final double AIM_RANGE = 300.0;

	/** What each player looked at when they opened the menu. */
	private static final Map<UUID, BlockPos> AIM = new HashMap<>();

	private UnitMenu() {}

	public static void init() {
		ServerPlayNetworking.registerGlobalReceiver(UnitPayloads.Act.TYPE, (payload, context) -> handle(context.player(), payload));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> AIM.clear());
	}

	private static void handle(ServerPlayer player, UnitPayloads.Act act) {
		Action[] actions = Action.values();
		if (act.action() < 0 || act.action() >= actions.length || player.isSpectator() || !player.isAlive()) {
			return;
		}
		Action action = actions[act.action()];
		MilitaryUnit unit = act.unit().map(id -> Units.get(player, id)).orElse(null);
		switch (action) {
			case OPEN -> {
				HitResult hit = player.pick(AIM_RANGE, 1.0F, true);
				if (hit.getType() == HitResult.Type.BLOCK) {
					AIM.put(player.getUUID(), ((BlockHitResult) hit).getBlockPos().above());
				} else {
					AIM.remove(player.getUUID());
				}
			}
			case CREATE -> Units.create(player);
			case SELECT -> {
				Units.select(player, unit);
				if (unit != null) {
					Units.loaded(Units.server(player), unit).forEach(UnitMenu::glow);
				}
			}
			default -> {
				if (unit != null) {
					act(player, unit, action, act);
				}
			}
		}
		if (ServerPlayNetworking.canSend(player, UnitPayloads.State.TYPE)) {
			ServerPlayNetworking.send(player, state(player, action == Action.OPEN));
		}
	}

	private static void act(ServerPlayer player, MilitaryUnit unit, Action action, UnitPayloads.Act act) {
		ServerLevel level = player.level();
		switch (action) {
			case RENAME -> Units.rename(player, unit, act.text());
			case DISBAND -> Units.disband(player, unit);
			case ADD -> act.subject().ifPresent(id -> {
				if (level.getEntity(id) instanceof SoldierEntity s && s.distanceTo(player) <= RECRUIT_RANGE + 8.0 && Units.add(player, unit, s)) {
					glow(s);
				}
			});
			case ADD_ALL -> {
				for (SoldierEntity s : recruits(player)) {
					// only those who belong to no unit: nobody is taken out of another one in passing
					if (s.unit() == null && Units.add(player, unit, s)) {
						glow(s);
					}
				}
			}
			case REMOVE -> act.subject().ifPresent(id -> Units.remove(player, unit, id));
			case POST -> act.subject().ifPresent(id -> Units.assign(player, unit, id, act.vehicle().orElse(null)));
			case MOUNT -> Units.mount(player, unit);
			case DISMOUNT -> Units.dismount(player, unit);
			case FOLLOW -> Units.order(player, unit, MilitaryUnit.Mission.FOLLOW, null, null, null);
			case HOLD -> Units.order(player, unit, MilitaryUnit.Mission.HOLD, null, null, null);
			case GUARD, ASSAULT, DEFEND -> {
				BlockPos aim = AIM.get(player.getUUID());
				if (aim == null && action == Action.ASSAULT) {
					aim = TargetMemoryItem.target(player);
				}
				if (aim == null && action == Action.DEFEND) {
					aim = player.blockPosition();
				}
				if (aim == null) {
					player.sendOverlayMessage(Component.translatable("message.militarymod.unit_no_aim").withStyle(ChatFormatting.RED));
					return;
				}
				MilitaryUnit.Mission mission = action == Action.GUARD ? MilitaryUnit.Mission.GUARD
					: action == Action.ASSAULT ? MilitaryUnit.Mission.ASSAULT : MilitaryUnit.Mission.DEFEND;
				Units.order(player, unit, mission, GlobalPos.of(level.dimension(), aim), null, null);
			}
			case CITY -> city(player, unit, act.x(), act.z());
			case ESCORT -> act.vehicle().ifPresent(id -> {
				Entity escorted = level.getEntity(id);
				if (escorted != null) {
					Units.order(player, unit, MilitaryUnit.Mission.ESCORT, null, id, null);
				}
			});
			case SET_HOME -> Units.setHome(player, unit);
			case GO_HOME -> {
				if (unit.home == null) {
					player.sendOverlayMessage(Component.translatable("message.militarymod.unit_no_home").withStyle(ChatFormatting.RED));
				} else {
					Units.order(player, unit, MilitaryUnit.Mission.HOME, unit.home, null, null);
				}
			}
			case REINFORCE -> Units.reinforce(player, unit);
			// which soldier is meant: they light up for a moment
			case SHOW -> act.subject().ifPresent(id -> {
				if (Units.contains(unit, id) && level.getEntity(id) instanceof SoldierEntity s) {
					glow(s);
				}
			});
			default -> {
			}
		}
	}

	/** Takes the city around x, z if the enemy holds it, otherwise defends it. */
	private static void city(ServerPlayer player, MilitaryUnit unit, int x, int z) {
		ServerLevel level = player.level();
		if (level.dimension() != Level.OVERWORLD) {
			return;
		}
		BlockPos post = MilitaryWorld.commandPost(level, x, z);
		if (post == null) {
			return;
		}
		boolean enemy = MilitaryWorld.citiesNear(level, x, z, 1).stream().anyMatch(MilitaryWorld.Place::enemy);
		Units.order(player, unit, enemy ? MilitaryUnit.Mission.CONQUER : MilitaryUnit.Mission.DEFEND,
			GlobalPos.of(level.dimension(), post), null, null);
	}

	private static void glow(SoldierEntity soldier) {
		soldier.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0, false, false));
	}

	/** The player's soldiers around who could be taken into a unit, the nearest first. */
	private static List<SoldierEntity> recruits(ServerPlayer player) {
		AABB box = player.getBoundingBox().inflate(RECRUIT_RANGE, 32.0, RECRUIT_RANGE);
		List<SoldierEntity> soldiers = new ArrayList<>(player.level().getEntitiesOfClass(SoldierEntity.class, box,
			s -> s.isAlive() && !s.isPatrol() && !s.isGarrison() && s.canCommand(player)
				&& (player.isCreative() || Teams.isFriend(s.team(), player))));
		soldiers.sort(Comparator.comparingDouble(s -> s.distanceToSqr(player)));
		return soldiers;
	}

	private static UnitPayloads.State state(ServerPlayer player, boolean open) {
		ServerLevel level = player.level();
		MilitaryUnit selected = Units.selected(player);
		List<UnitPayloads.Unit> units = new ArrayList<>();
		Map<UUID, String> names = new HashMap<>();
		for (MilitaryUnit unit : Units.of(player)) {
			names.put(unit.id, unit.name);
			List<UnitPayloads.Member> members = new ArrayList<>();
			for (MilitaryUnit.Member m : unit.members) {
				Entity e = m.fallen ? null : Units.find(Units.server(player), m.id, m.pos);
				SoldierEntity s = e instanceof SoldierEntity soldier && soldier.isAlive() ? soldier : null;
				boolean seated = s != null && s.getVehicle() != null && s.getVehicle().getUUID().equals(m.vehicle);
				members.add(new UnitPayloads.Member(m.id, m.role, m.vehicle == null ? "" : m.vehicleName, m.driver, seated,
					m.fallen ? UnitPayloads.FALLEN : s == null ? UnitPayloads.AWAY : UnitPayloads.HERE, m.health));
			}
			units.add(new UnitPayloads.Unit(unit.id, unit.name, Units.describe(unit), members,
				Optional.ofNullable(unit.home).map(GlobalPos::pos), Units.atHome(Units.server(player), unit)));
		}

		List<UnitPayloads.Recruit> recruits = new ArrayList<>();
		for (SoldierEntity s : recruits(player)) {
			if (recruits.size() < 64 && (selected == null || !selected.id.equals(s.unit()))) {
				recruits.add(new UnitPayloads.Recruit(s.getUUID(), s.role().getSerializedName(), (int) s.distanceTo(player),
					s.unit() == null ? "" : names.getOrDefault(s.unit(), "")));
			}
		}

		AABB box = player.getBoundingBox().inflate(VEHICLE_RANGE, 64.0, VEHICLE_RANGE);
		List<Mob> mobs = new ArrayList<>(level.getEntitiesOfClass(Mob.class, box,
			m -> (m instanceof Crewed || m instanceof FighterJetEntity) && Units.usable(m, player)));
		mobs.sort(Comparator.comparingDouble(m -> m.distanceToSqr(player)));
		List<UnitPayloads.Vehicle> vehicles = new ArrayList<>();
		for (Mob mob : mobs.subList(0, Math.min(mobs.size(), 64))) {
			int seats = mob instanceof Crewed c ? c.crewSeats() : 1;
			vehicles.add(new UnitPayloads.Vehicle(mob.getUUID(), mob.getName(), (int) mob.distanceTo(player),
				mob.getPassengers().size(), seats, mob instanceof FighterJetEntity,
				selected != null && selected.members.stream().anyMatch(m -> mob.getUUID().equals(m.vehicle))));
		}

		List<UnitPayloads.City> cities = new ArrayList<>();
		if (level.dimension() == Level.OVERWORLD) {
			int x = player.getBlockX();
			int z = player.getBlockZ();
			for (MilitaryWorld.Place place : MilitaryWorld.citiesNear(level, x, z, 12)) {
				// compass: 0 north, going clockwise in eighths
				int heading = Math.floorMod((int) Math.round(Math.atan2(place.x() - x, z - place.z()) / (Math.PI / 4.0)), 8);
				cities.add(new UnitPayloads.City(place.name(), place.x(), place.z(), (int) Math.hypot(place.x() - x, place.z() - z),
					heading, place.enemy()));
			}
		}
		return new UnitPayloads.State(open, Optional.ofNullable(selected).map(MilitaryUnit::id), units, recruits, vehicles, cities,
			Optional.ofNullable(AIM.get(player.getUUID())));
	}
}
