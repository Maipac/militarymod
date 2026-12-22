package de.militarymod.world;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;

/** What a civilian has to say, which depends on the state of the city around them. */
public final class CivilianTalk {
	private CivilianTalk() {}

	public static Component line(ServerLevel level, BlockPos at, RandomSource random) {
		WorldLayout layout = CityWatcher.layout(level);
		if (layout != null) {
			WorldLayout.City here = layout.cityAt(at.getX(), at.getZ(), 32);
			if (here != null && here.occupied) {
				return CityState.isLiberated(here.id()) ? pick("freed", 3, random) : pick("occupied", 4, random);
			}
			if (random.nextInt(3) == 0) {
				Component news = news(layout, at);
				if (news != null) {
					return news;
				}
			}
		}
		return level.isBrightOutside() ? pick("peace", 6, random) : pick("night", 2, random);
	}

	private static Component pick(String kind, int count, RandomSource random) {
		return Component.translatable("civilian.militarymod." + kind + "." + random.nextInt(count));
	}

	/** Word of the nearest city the enemy still holds. */
	private static Component news(WorldLayout layout, BlockPos at) {
		WorldLayout.City nearest = null;
		double best = 2500.0;
		for (WorldLayout.City city : layout.citiesAround(at.getX(), at.getZ(), 3)) {
			double distance = Math.hypot(city.x - at.getX(), city.z - at.getZ());
			if (city.occupied && !CityState.isLiberated(city.id()) && distance < best) {
				best = distance;
				nearest = city;
			}
		}
		if (nearest == null) {
			return null;
		}
		int heading = Math.floorMod((int) Math.round(Math.atan2(nearest.x - at.getX(), at.getZ() - nearest.z) / (Math.PI / 4.0)), 8);
		return Component.translatable("civilian.militarymod.news", nearest.name, (int) (Math.round(best / 50.0) * 50),
			Component.translatable("civilian.militarymod.direction." + heading));
	}
}
