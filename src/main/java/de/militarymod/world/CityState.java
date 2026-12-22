package de.militarymod.world;

import com.mojang.serialization.Codec;
import de.militarymod.MilitaryMod;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Which occupied cities have been freed, and for which team ("" if the liberator had none). Saved with the world. */
public class CityState extends SavedData {
	public static final Codec<CityState> CODEC = Codec.unboundedMap(Codec.STRING, Codec.STRING)
		.xmap(CityState::new, state -> state.liberated).fieldOf("liberated").codec();
	public static final SavedDataType<CityState> TYPE = new SavedDataType<>(
		MilitaryMod.id("cities"), CityState::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

	/** The same ids for the chunk generator, which works on other threads. */
	private static final Set<String> FREED = ConcurrentHashMap.newKeySet();

	private final Map<String, String> liberated;

	public CityState() {
		this.liberated = new HashMap<>();
	}

	private CityState(Map<String, String> liberated) {
		this.liberated = new HashMap<>(liberated);
	}

	public static CityState get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	public static boolean isLiberated(String cityId) {
		return FREED.contains(cityId);
	}

	/** Loads the freed cities of the world that has just started. */
	public static void load(MinecraftServer server) {
		FREED.clear();
		FREED.addAll(get(server).liberated.keySet());
	}

	public static void forget() {
		FREED.clear();
	}

	public String teamOf(String cityId) {
		return liberated.getOrDefault(cityId, "");
	}

	public void liberate(String cityId, String team) {
		liberated.put(cityId, team);
		FREED.add(cityId);
		this.setDirty();
	}
}
