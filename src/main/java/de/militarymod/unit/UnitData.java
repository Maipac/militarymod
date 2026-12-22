package de.militarymod.unit;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.militarymod.MilitaryMod;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

/** All units of all players, and which one each player's command tablet speaks to. Saved with the world. */
public class UnitData extends SavedData {
	private static final Codec<UnitData> CODEC = RecordCodecBuilder.create(i -> i.group(
		MilitaryUnit.CODEC.listOf().fieldOf("units").forGetter(d -> new ArrayList<>(d.units.values())),
		Codec.unboundedMap(UUIDUtil.STRING_CODEC, UUIDUtil.STRING_CODEC).fieldOf("selected").forGetter(d -> d.selected)
	).apply(i, UnitData::new));

	private static final SavedDataType<UnitData> TYPE = new SavedDataType<>(
		MilitaryMod.id("units"), UnitData::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

	final Map<UUID, MilitaryUnit> units = new LinkedHashMap<>();
	final Map<UUID, UUID> selected = new HashMap<>();

	public UnitData() {}

	private UnitData(List<MilitaryUnit> units, Map<UUID, UUID> selected) {
		units.forEach(u -> this.units.put(u.id, u));
		this.selected.putAll(selected);
	}

	static UnitData get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	List<MilitaryUnit> of(UUID player) {
		return units.values().stream().filter(u -> u.owner.equals(player)).toList();
	}

	/** The unit the player's tablet speaks to, or null: then it speaks to whoever is around. */
	@Nullable MilitaryUnit selected(UUID player) {
		UUID id = selected.get(player);
		MilitaryUnit unit = id == null ? null : units.get(id);
		return unit != null && unit.owner.equals(player) ? unit : null;
	}

	void select(UUID player, @Nullable MilitaryUnit unit) {
		if (unit == null) {
			selected.remove(player);
		} else {
			selected.put(player, unit.id);
		}
		setDirty();
	}

	@Nullable MilitaryUnit unitOf(UUID soldier) {
		for (MilitaryUnit unit : units.values()) {
			if (unit.member(soldier) != null) {
				return unit;
			}
		}
		return null;
	}
}
