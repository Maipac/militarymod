package de.militarymod.entity;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/**
 * A vehicle or boat that soldiers can crew. The soldier at the wheel or helm holds the order (given with the command
 * tablet, like to any soldier) and the vehicle carries it out: see {@link GroundDriver} and {@link SeaHelm}.
 */
public interface Crewed {
	/** The vehicle itself. */
	default Entity vehicle() {
		return (Entity) this;
	}

	/** How many places there are for soldiers and players. */
	int crewSeats();

	/** Whoever is at the wheel or helm. */
	default @Nullable Entity helmsman() {
		return vehicle().getFirstPassenger();
	}

	/** The soldier who drives, or null (nobody, a player, or an enemy patrol with a driver of its own kind). */
	default @Nullable SoldierEntity npcDriver() {
		return helmsman() instanceof SoldierEntity soldier && soldier.isAlive() && !soldier.isPatrol() ? soldier : null;
	}

	/** Whether {@code player} may put soldiers in, take them out and command this vehicle. */
	boolean mayCommand(Player player);

	/** A player has put a soldier in: a vehicle that belonged to nobody is theirs now. */
	default void crewJoined(Player player) {}

	/** A ship or boat: it forms its own column, and soldiers cannot just climb out of it. */
	default boolean afloat() {
		return false;
	}

	/** Half the length of the hull, for the distance between the vehicles of a column. */
	default double halfLength() {
		return vehicle().getBbWidth() / 2.0;
	}

	/** How close an assault drives to the objective. */
	default double standoff() {
		return 10.0;
	}

	/** Whether {@code player} may command every soldier who is aboard. */
	default boolean crewObeys(Player player) {
		for (Entity rider : vehicle().getPassengers()) {
			if (rider instanceof SoldierEntity soldier && soldier.isAlive() && !soldier.canCommand(player)) {
				return false;
			}
		}
		return true;
	}
}
