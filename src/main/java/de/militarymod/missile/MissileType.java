package de.militarymod.missile;

import de.militarymod.item.ModItems;
import java.util.function.Supplier;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Long-range missile types that can sit on a launch pad. */
public enum MissileType implements StringRepresentable {
	NONE("none", 0, 0, 0, 0, 0, false, 1.0F, () -> null),
	/** Cheaper, slower, smaller warhead. */
	CRUISE("cruise", 7.0F, 1.0, 48, 1500, 0, false, 1.0F, () -> ModItems.CRUISE_MISSILE),
	/** Expensive, fast, heavy warhead with secondary blasts and fire. */
	BALLISTIC("ballistic", 9.0F, 2.5, 64, 4000, 4, true, 1.5F, () -> ModItems.BALLISTIC_MISSILE);

	private final String name;
	public final float power;
	/** Cruise speed used for the time of flight, blocks per tick. */
	public final double speed;
	public final int minRange;
	public final int maxRange;
	public final int secondaryBlasts;
	public final boolean incendiary;
	public final float renderScale;
	private final Supplier<Item> item;

	MissileType(String name, float power, double speed, int minRange, int maxRange, int secondaryBlasts, boolean incendiary, float renderScale, Supplier<Item> item) {
		this.name = name;
		this.power = power;
		this.speed = speed;
		this.minRange = minRange;
		this.maxRange = maxRange;
		this.secondaryBlasts = secondaryBlasts;
		this.incendiary = incendiary;
		this.renderScale = renderScale;
		this.item = item;
	}

	public Item item() {
		return item.get();
	}

	public static MissileType fromStack(ItemStack stack) {
		for (MissileType t : values()) {
			if (t != NONE && stack.is(t.item())) {
				return t;
			}
		}
		return NONE;
	}

	public static MissileType byId(int id) {
		MissileType[] v = values();
		return id >= 0 && id < v.length ? v[id] : NONE;
	}

	/** Seconds from launch to impact for the given horizontal distance. */
	public int flightSeconds(double distance) {
		return MissileStrikes.flightTicks(this, distance) / 20;
	}

	@Override
	public String getSerializedName() {
		return name;
	}
}
