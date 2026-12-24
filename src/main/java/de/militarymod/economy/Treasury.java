package de.militarymod.economy;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.militarymod.MilitaryMod;
import de.militarymod.team.Team;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** The war chest of every team and when taxes were last paid. Saved with the world. */
public class Treasury extends SavedData {
	public static final Codec<Treasury> CODEC = RecordCodecBuilder.create(i -> i.group(
		Codec.unboundedMap(Codec.STRING, Codec.LONG).fieldOf("accounts").forGetter(t -> t.accounts),
		Codec.LONG.optionalFieldOf("last_payday", -1L).forGetter(t -> t.lastPayday)
	).apply(i, Treasury::new));
	public static final SavedDataType<Treasury> TYPE = new SavedDataType<>(
		MilitaryMod.id("treasury"), Treasury::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

	private final Map<String, Long> accounts;
	private long lastPayday;

	public Treasury() {
		this(Map.of(), -1L);
	}

	private Treasury(Map<String, Long> accounts, long lastPayday) {
		this.accounts = new HashMap<>(accounts);
		this.lastPayday = lastPayday;
	}

	public static Treasury get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	public long balance(Team team) {
		return accounts.getOrDefault(team.getSerializedName(), 0L);
	}

	public void add(Team team, long credits) {
		accounts.put(team.getSerializedName(), Math.max(0L, balance(team) + credits));
		setDirty();
	}

	/** Takes {@code credits} out of the account; false (and nothing happens) if there is not enough. */
	public boolean spend(Team team, long credits) {
		if (balance(team) < credits) {
			return false;
		}
		add(team, -credits);
		return true;
	}

	long lastPayday() {
		return lastPayday;
	}

	void paid(long gameTime) {
		lastPayday = gameTime;
		setDirty();
	}
}
