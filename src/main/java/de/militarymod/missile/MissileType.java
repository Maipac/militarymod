package de.militarymod.missile;

import de.militarymod.item.ModItems;
import java.util.function.Supplier;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Long-range missile types that can sit on a launch pad. */
public enum MissileType implements StringRepresentable {
	NONE("none", 0, 0, 0, 0, 0, false, 1.0F, 0.0F, () -> null),
	/** Cheaper, slower, smaller warhead. */
	CRUISE("cruise", 7.0F, 1.0, 48, 1500, 0, false, 1.0F, 0.85F, () -> ModItems.CRUISE_MISSILE),
	/** Expensive, fast, heavy warhead with secondary blasts and fire. */
	BALLISTIC("ballistic", 9.0F, 2.5, 64, 4000, 4, true, 1.5F, 0.6F, () -> ModItems.BALLISTIC_MISSILE),
	/** Intercontinental ballistic missile with a nuclear warhead. Needs the ICBM launch complex. */
	ICBM("icbm", 0.0F, 6.0, 500, 30000, 0, true, 4.5F, 0.3F, () -> ModItems.ICBM),
	/** Reconnaissance satellite: no warhead, flies straight into orbit. Needs a launch complex or silo. */
	SATELLITE("satellite", 0.0F, 6.0, 0, 0, 0, false, 4.5F, 0.0F, () -> ModItems.SPY_SATELLITE),
	/** Combat satellite (orbital laser and kinetic rod): flies straight into orbit like the spy satellite. */
	WEAPON_SATELLITE("weapon_satellite", 0.0F, 6.0, 0, 0, 0, false, 4.5F, 0.0F, () -> ModItems.WEAPON_SATELLITE),
	/** Anti-satellite rocket: climbs out of the atmosphere and tries to destroy one chosen satellite. Strategic launcher only. */
	ASAT("asat", 0.0F, 6.0, 0, 0, 0, false, 4.0F, 0.0F, () -> ModItems.ASAT_MISSILE),
	/** Space station module: flies into orbit like a satellite and becomes a station that can be boarded. */
	STATION("station", 0.0F, 6.0, 0, 0, 0, false, 5.5F, 0.0F, () -> ModItems.SPACE_STATION);

	private final String name;
	public final float power;
	/** Cruise speed used for the time of flight, blocks per tick. */
	public final double speed;
	public final int minRange;
	public final int maxRange;
	public final int secondaryBlasts;
	public final boolean incendiary;
	public final float renderScale;
	/** Chance that a single interceptor destroys this missile. */
	public final float interceptChance;
	private final Supplier<Item> item;

	MissileType(String name, float power, double speed, int minRange, int maxRange, int secondaryBlasts, boolean incendiary, float renderScale, float interceptChance, Supplier<Item> item) {
		this.name = name;
		this.power = power;
		this.speed = speed;
		this.minRange = minRange;
		this.maxRange = maxRange;
		this.secondaryBlasts = secondaryBlasts;
		this.incendiary = incendiary;
		this.renderScale = renderScale;
		this.interceptChance = interceptChance;
		this.item = item;
	}

	public boolean nuclear() {
		return this == ICBM;
	}

	/** Heavy rockets for the ICBM launch complex and the missile silo. */
	public boolean strategic() {
		return this == ICBM || satellite() || this == ASAT;
	}

	/** Rockets that carry a satellite into orbit. */
	public boolean satellite() {
		return this == SATELLITE || this == WEAPON_SATELLITE || this == STATION;
	}

	/** The kind of satellite this rocket puts into orbit. */
	public Satellite.Kind satelliteKind() {
		return switch (this) {
			case WEAPON_SATELLITE -> Satellite.Kind.WEAPON;
			case STATION -> Satellite.Kind.STATION;
			default -> Satellite.Kind.RECON;
		};
	}

	/** Rockets that climb straight up out of the atmosphere (satellites and the anti-satellite rocket) and have no ground target. */
	public boolean orbital() {
		return satellite() || this == ASAT;
	}

	/** Missiles that fit on a normal launch pad or the missile truck. */
	public boolean tactical() {
		return this == CRUISE || this == BALLISTIC;
	}

	/** Interceptors an air defense battery commits against one of these. */
	public int interceptorsPerThreat() {
		return switch (this) {
			case BALLISTIC -> 2;
			case ICBM -> 4;
			default -> 1;
		};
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
