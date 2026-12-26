package de.militarymod.army;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.militarymod.MilitaryMod;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Which soldiers every player has in the field, loaded or not. A soldier is entered when it appears in the world and
 * struck off when it dies or is sent home. Saved with the world.
 */
final class ArmyData extends SavedData {
	private static final Codec<List<UUID>> UUIDS = UUIDUtil.STRING_CODEC.listOf();
	private static final Codec<ArmyData> CODEC = RecordCodecBuilder.create(i -> i.group(
		Codec.unboundedMap(UUIDUtil.STRING_CODEC, UUIDS).optionalFieldOf("soldiers", Map.of()).forGetter(data -> {
			Map<UUID, List<UUID>> out = new HashMap<>();
			data.soldiers.forEach((owner, set) -> out.put(owner, List.copyOf(set)));
			return out;
		})
	).apply(i, ArmyData::new));
	static final SavedDataType<ArmyData> TYPE = new SavedDataType<>(
		MilitaryMod.id("army"), ArmyData::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

	private final Map<UUID, Set<UUID>> soldiers = new HashMap<>();

	ArmyData() {}

	private ArmyData(Map<UUID, List<UUID>> saved) {
		saved.forEach((owner, list) -> soldiers.put(owner, new HashSet<>(list)));
	}

	static ArmyData get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	int count(UUID owner) {
		Set<UUID> set = soldiers.get(owner);
		return set == null ? 0 : set.size();
	}

	void enter(UUID owner, UUID soldier) {
		if (soldiers.computeIfAbsent(owner, o -> new HashSet<>()).add(soldier)) {
			setDirty();
		}
	}

	void strike(UUID owner, UUID soldier) {
		Set<UUID> set = soldiers.get(owner);
		if (set != null && set.remove(soldier)) {
			setDirty();
		}
	}

	void clear(UUID owner) {
		if (soldiers.remove(owner) != null) {
			setDirty();
		}
	}
}
