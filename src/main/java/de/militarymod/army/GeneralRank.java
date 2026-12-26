package de.militarymod.army;

import java.util.Locale;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** How high a general has risen: it follows from the number of places the team has taken. */
public enum GeneralRank {
	CAPTAIN(0), MAJOR(1), LIEUTENANT_COLONEL(3), COLONEL(5), BRIGADIER(8), MAJOR_GENERAL(12), LIEUTENANT_GENERAL(17), GENERAL(23),
	FIELD_MARSHAL(30);

	private final int places;

	GeneralRank(int places) {
		this.places = places;
	}

	public static GeneralRank of(int places) {
		GeneralRank rank = CAPTAIN;
		for (GeneralRank each : values()) {
			if (places >= each.places) {
				rank = each;
			}
		}
		return rank;
	}

	/** The number of places it takes to hold this rank. */
	public int places() {
		return places;
	}

	public @Nullable GeneralRank next() {
		return ordinal() + 1 < values().length ? values()[ordinal() + 1] : null;
	}

	public Component title() {
		return Component.translatable("rank.militarymod." + name().toLowerCase(Locale.ROOT));
	}
}
