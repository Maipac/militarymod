package de.militarymod.entity;

import de.militarymod.army.Army;
import de.militarymod.item.CommandTabletItem;
import de.militarymod.item.SoldierItem;
import de.militarymod.item.TeamBadgeItem;
import de.militarymod.team.Team;
import de.militarymod.team.Teams;
import de.militarymod.unit.MilitaryUnit;
import de.militarymod.unit.Units;
import de.militarymod.world.MilitaryWorld;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Right clicks on a {@link Crewed} vehicle that are about its NPC crew: a soldier item puts a soldier in (the first one
 * takes the wheel), the command tablet takes the vehicle into its unit, and sneaking with an empty hand sends the
 * soldiers out again.
 */
public final class Crews {
	/** How far away a soldier on foot is still called to the wheel by the tablet. */
	private static final double CALL_RANGE = 32.0;

	private Crews() {}

	/** Returns null when the click is none of the crew's business: the vehicle then handles it as usual. */
	static @Nullable InteractionResult interact(Crewed crewed, Player player, InteractionHand hand) {
		Entity vehicle = crewed.vehicle();
		ItemStack held = player.getItemInHand(hand);
		boolean recruit = held.getItem() instanceof SoldierItem;
		boolean tablet = held.getItem() instanceof CommandTabletItem;
		boolean dismiss = hand == InteractionHand.MAIN_HAND && held.isEmpty() && player.isSecondaryUseActive()
			&& vehicle.getPassengers().stream().anyMatch(e -> e instanceof SoldierEntity s && !s.isPatrol());
		if (!recruit && !tablet && !dismiss) {
			return null;
		}
		if (!(vehicle.level() instanceof ServerLevel level) || !(player instanceof ServerPlayer sp)) {
			return InteractionResult.SUCCESS;
		}
		if (!crewed.mayCommand(player) || !crewed.crewObeys(player)) {
			tell(sp, ChatFormatting.RED, "message.militarymod.convoy_not_yours");
		} else if (recruit) {
			recruit(level, crewed, sp, held, ((SoldierItem) held.getItem()).role());
		} else if (tablet) {
			MilitaryUnit unit = Units.selected(sp);
			if (!sp.isSecondaryUseActive() && unit != null && crewed.npcDriver() != null && Units.contains(unit, crewed.npcDriver().getUUID())) {
				// a vehicle of the unit's own in the crosshair does not stand in the way of an order
				return held.use(level, sp, hand);
			}
			tablet(level, crewed, sp);
		} else {
			dismiss(level, crewed, sp);
		}
		return InteractionResult.SUCCESS;
	}

	private static boolean full(Crewed crewed) {
		return crewed.vehicle().getPassengers().size() >= crewed.crewSeats();
	}

	/** A new soldier of the player's team climbs in. */
	private static void recruit(ServerLevel level, Crewed crewed, ServerPlayer player, ItemStack held, SoldierEntity.Role role) {
		Entity vehicle = crewed.vehicle();
		if (full(crewed)) {
			tell(player, ChatFormatting.RED, "message.militarymod.convoy_full");
			return;
		}
		if (!Army.makeRoom(player, 1)) {
			return;
		}
		Team team = Teams.of(player);
		if (team == null) {
			team = MilitaryWorld.defaultTeam(level.getServer());
			Teams.set(player, team);
			TeamBadgeItem.announce(player, team);
		}
		SoldierEntity soldier = ModEntities.SOLDIER.create(level, EntitySpawnReason.SPAWN_ITEM_USE);
		if (soldier == null) {
			return;
		}
		soldier.snapTo(vehicle.getX(), vehicle.getY(), vehicle.getZ(), vehicle.getYRot(), 0.0F);
		soldier.setup(team, role);
		soldier.setOwner(player.getUUID());
		soldier.orderIdle();
		level.addFreshEntity(soldier);
		if (!soldier.startRiding(vehicle, true, true)) {
			soldier.discard();
			return;
		}
		held.consume(1, player);
		crewed.crewJoined(player);
		level.playSound(null, vehicle.getX(), vehicle.getY(), vehicle.getZ(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.NEUTRAL, 1.0F, 0.8F);
		if (crewed.npcDriver() == soldier) {
			tell(player, ChatFormatting.GREEN, "message.militarymod.crew_driver", vehicle.getName());
		} else {
			tell(player, ChatFormatting.GREEN, "message.militarymod.crew_aboard", vehicle.getName(), vehicle.getPassengers().size(), crewed.crewSeats());
		}
	}

	/**
	 * The tablet on a vehicle: the vehicle and its crew into the chosen unit, or out of it again. Without a driver the
	 * nearest own soldier is called to the wheel.
	 */
	private static void tablet(ServerLevel level, Crewed crewed, ServerPlayer player) {
		Entity vehicle = crewed.vehicle();
		MilitaryUnit unit = Units.selected(player);
		SoldierEntity driver = crewed.npcDriver();
		if (unit != null && driver != null && Units.contains(unit, driver.getUUID())) {
			for (Entity rider : List.copyOf(vehicle.getPassengers())) {
				Units.remove(player, unit, rider.getUUID());
			}
			tell(player, ChatFormatting.YELLOW, "message.militarymod.unit_removed", vehicle.getName(), unit.name());
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.8F, 0.9F);
			return;
		}
		if (driver == null) {
			if (crewed.helmsman() != null) {
				tell(player, ChatFormatting.RED, "message.militarymod.crew_helm_taken", vehicle.getName());
				return;
			}
			SoldierEntity near = nearestOnFoot(level, crewed, player, unit);
			if (near == null || full(crewed)) {
				tell(player, ChatFormatting.RED, "message.militarymod.crew_no_driver", vehicle.getName());
				return;
			}
			near.orderIdle();
			if (!near.startRiding(vehicle, true, true)) {
				return;
			}
			crewed.crewJoined(player);
		}
		if (unit == null) {
			unit = Units.create(player);
		}
		if (unit == null) {
			return;
		}
		for (Entity rider : vehicle.getPassengers()) {
			if (rider instanceof SoldierEntity soldier && !Units.add(player, unit, soldier)) {
				return;
			}
		}
		tell(player, ChatFormatting.GREEN, "message.militarymod.unit_added", vehicle.getName(), unit.name());
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.8F, 1.8F);
	}

	/** The soldier to call to the wheel: one of the unit's if any is around, else one who belongs to no unit. */
	private static @Nullable SoldierEntity nearestOnFoot(ServerLevel level, Crewed crewed, ServerPlayer player, @Nullable MilitaryUnit unit) {
		Entity vehicle = crewed.vehicle();
		return level.getEntitiesOfClass(SoldierEntity.class, vehicle.getBoundingBox().inflate(CALL_RANGE, 12.0, CALL_RANGE),
				s -> s.isAlive() && !s.isPassenger() && !s.isPatrol() && !s.isGarrison()
					&& (s.unit() == null || unit != null && s.unit().equals(unit.id()))
					&& (player.getUUID().equals(s.owner()) || s.canCommand(player) && Teams.isFriend(s.team(), player)))
			.stream().min(Comparator.<SoldierEntity, Boolean>comparing(s -> s.unit() == null).thenComparingDouble(vehicle::distanceToSqr)).orElse(null);
	}

	/** The soldiers get out. From a ship or boat they come back as items: they would only swim. */
	private static void dismiss(ServerLevel level, Crewed crewed, ServerPlayer player) {
		List<SoldierEntity> crew = new ArrayList<>();
		for (Entity rider : crewed.vehicle().getPassengers()) {
			if (rider instanceof SoldierEntity soldier && !soldier.isPatrol()) {
				crew.add(soldier);
			}
		}
		for (SoldierEntity soldier : crew) {
			if (crewed.afloat()) {
				ItemStack item = new ItemStack(soldier.role().spawnItem());
				if (!player.getInventory().add(item)) {
					player.spawnAtLocation(level, item);
				}
				soldier.discard();
			} else {
				soldier.stopRiding();
				soldier.orderFollow();
			}
		}
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.NEUTRAL, 1.0F, 1.0F);
		tell(player, ChatFormatting.YELLOW, crewed.afloat() ? "message.militarymod.crew_returned" : "message.militarymod.crew_out", crew.size());
	}

	private static void tell(Player player, ChatFormatting color, String key, Object... args) {
		player.sendOverlayMessage(Component.translatable(key, args).withStyle(color));
	}
}
