package de.militarymod.team;

import com.mojang.serialization.Codec;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import org.jspecify.annotations.Nullable;

/** The four teams of the mod. Same colour is friend, any other team (and every monster) is foe. */
public enum Team implements StringRepresentable {
	RED("red", ChatFormatting.RED, 0xD04040),
	BLUE("blue", ChatFormatting.BLUE, 0x4068D8),
	GREEN("green", ChatFormatting.GREEN, 0x48B848),
	YELLOW("yellow", ChatFormatting.YELLOW, 0xE0C830);

	public static final Codec<Team> CODEC = StringRepresentable.fromEnum(Team::values);

	private final String name;
	private final ChatFormatting formatting;
	private final int rgb;

	Team(String name, ChatFormatting formatting, int rgb) {
		this.name = name;
		this.formatting = formatting;
		this.rgb = rgb;
	}

	@Override
	public String getSerializedName() {
		return name;
	}

	public int rgb() {
		return rgb;
	}

	public ChatFormatting formatting() {
		return formatting;
	}

	public Component displayName() {
		return Component.translatable("team.militarymod." + name).withStyle(formatting);
	}

	/** The next team in the cycle; after the last one comes "no team" (null). */
	public static @Nullable Team next(@Nullable Team current) {
		if (current == null) {
			return RED;
		}
		return current.ordinal() + 1 < values().length ? values()[current.ordinal() + 1] : null;
	}

	public static @Nullable Team byName(String name) {
		for (Team t : values()) {
			if (t.name.equals(name)) {
				return t;
			}
		}
		return null;
	}

	public static @Nullable Team byIndex(int index) {
		return index >= 0 && index < values().length ? values()[index] : null;
	}

	public static int index(@Nullable Team team) {
		return team == null ? -1 : team.ordinal();
	}
}
