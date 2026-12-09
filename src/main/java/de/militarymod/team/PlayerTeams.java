package de.militarymod.team;

import com.mojang.serialization.Codec;
import de.militarymod.MilitaryMod;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

/** Which team every player belongs to. Saved with the world, so it survives death and restarts. */
public class PlayerTeams extends SavedData {
	public static final Codec<PlayerTeams> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Team.CODEC)
		.xmap(PlayerTeams::new, t -> t.teams).fieldOf("players").codec();
	public static final SavedDataType<PlayerTeams> TYPE = new SavedDataType<>(
		MilitaryMod.id("player_teams"), PlayerTeams::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

	private final Map<UUID, Team> teams;

	public PlayerTeams() {
		this.teams = new HashMap<>();
	}

	private PlayerTeams(Map<UUID, Team> teams) {
		this.teams = new HashMap<>(teams);
	}

	public static PlayerTeams get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	public @Nullable Team teamOf(UUID player) {
		return teams.get(player);
	}

	public void set(UUID player, @Nullable Team team) {
		if (team == null) {
			teams.remove(player);
		} else {
			teams.put(player, team);
		}
		this.setDirty();
	}
}
