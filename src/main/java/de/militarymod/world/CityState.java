package de.militarymod.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.militarymod.MilitaryMod;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Which places of the world have been taken, and for which team ("" if the winner had none). Saved with the world. Cities are
 * listed under their cell ("i,j", as before there were other places), every other place under its {@link Territory} id.
 */
public class CityState extends SavedData {
	/** What a taken place is, so that it can be listed without searching the map again. */
	public record Entry(String kind, String name, int x, int z) {
		static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.fieldOf("kind").forGetter(Entry::kind),
			Codec.STRING.fieldOf("name").forGetter(Entry::name),
			Codec.INT.fieldOf("x").forGetter(Entry::x),
			Codec.INT.fieldOf("z").forGetter(Entry::z)
		).apply(i, Entry::new));
	}

	public static final Codec<CityState> CODEC = RecordCodecBuilder.create(i -> i.group(
		Codec.unboundedMap(Codec.STRING, Codec.STRING).fieldOf("liberated").forGetter(state -> state.liberated),
		Codec.unboundedMap(Codec.STRING, Entry.CODEC).optionalFieldOf("places", Map.of()).forGetter(state -> state.places)
	).apply(i, CityState::new));
	public static final SavedDataType<CityState> TYPE = new SavedDataType<>(
		MilitaryMod.id("cities"), CityState::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

	/** The same ids for the chunk generator, which works on other threads. */
	private static final Set<String> FREED = ConcurrentHashMap.newKeySet();

	private final Map<String, String> liberated;
	private final Map<String, Entry> places;

	public CityState() {
		this.liberated = new HashMap<>();
		this.places = new HashMap<>();
	}

	private CityState(Map<String, String> liberated, Map<String, Entry> places) {
		this.liberated = new HashMap<>(liberated);
		this.places = new HashMap<>(places);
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

	/** Has somebody taken this place? */
	public boolean taken(String id) {
		return liberated.containsKey(id);
	}

	public String teamOf(String cityId) {
		return liberated.getOrDefault(cityId, "");
	}

	/** All taken places by id, with the team that holds them. */
	public Map<String, String> holders() {
		return Map.copyOf(liberated);
	}

	/** What was noted when the place was taken, or null (cities taken before this was noted). */
	public @org.jspecify.annotations.Nullable Entry entry(String id) {
		return places.get(id);
	}

	public void liberate(String cityId, String team) {
		liberated.put(cityId, team);
		FREED.add(cityId);
		this.setDirty();
	}

	public void take(String id, String team, Entry entry) {
		places.put(id, entry);
		liberate(id, team);
	}
}
