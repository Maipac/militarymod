package de.militarymod.team;

import de.militarymod.entity.SoldierEntity;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/** Friend / foe decisions for soldiers, mines and air defence. */
public final class Teams {
	private Teams() {}

	/** Team of a player, or null on the client and for players without a team. */
	public static @Nullable Team of(@Nullable Player player) {
		return player instanceof ServerPlayer sp && sp.level().getServer() != null ? PlayerTeams.get(sp.level().getServer()).teamOf(sp.getUUID()) : null;
	}

	/** Team of a player by id (also when the player is offline). */
	public static @Nullable Team ofPlayer(MinecraftServer server, @Nullable UUID player) {
		return player == null ? null : PlayerTeams.get(server).teamOf(player);
	}

	public static void set(ServerPlayer player, @Nullable Team team) {
		PlayerTeams.get(player.level().getServer()).set(player.getUUID(), team);
	}

	/**
	 * Team an entity fights for: a player's own team, a soldier's team, or for a vehicle the team of whoever
	 * sits in it. Null for everything else (animals, monsters, empty vehicles).
	 */
	public static @Nullable Team of(@Nullable Entity entity) {
		if (entity == null) {
			return null;
		}
		if (entity instanceof Player p) {
			return of(p);
		}
		if (entity instanceof SoldierEntity soldier) {
			return soldier.team();
		}
		if (entity instanceof de.militarymod.entity.ArtilleryPieceEntity gun) {
			return gun.team();
		}
		if (entity instanceof de.militarymod.entity.TankEntity tank && tank.garrison() != null) {
			return tank.garrison();
		}
		if (entity instanceof de.militarymod.entity.ConvoyVehicleEntity vehicle && vehicle.team() != null) {
			return vehicle.team();
		}
		for (Entity passenger : entity.getPassengers()) {
			Team t = of(passenger);
			if (t != null) {
				return t;
			}
		}
		return null;
	}

	/**
	 * Is {@code other} a foe of someone fighting for {@code mine}? Monsters always are; so is every entity of a
	 * different team. Players and vehicles without a team are neutral.
	 */
	public static boolean isFoe(@Nullable Team mine, Entity other) {
		if (other instanceof Enemy) {
			return true;
		}
		Team theirs = of(other);
		return theirs != null && theirs != mine;
	}

	/** Same team on both sides (and both really in a team). */
	public static boolean isFriend(@Nullable Team mine, Entity other) {
		return mine != null && of(other) == mine;
	}
}
