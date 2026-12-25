package de.militarymod.repair;

import java.util.function.Supplier;

/**
 * Says what is going on while blocks change, so that {@link Repairs} can tell battle damage from everything else. Only what
 * breaks inside {@link #run} (explosions, fire, the mod's weapons) is rebuilt; what a player takes down by hand stays down.
 * The second mark is for a player putting a block down: that spot is theirs.
 */
public final class Damage {
	private static final ThreadLocal<int[]> DAMAGE = ThreadLocal.withInitial(() -> new int[1]);
	private static final ThreadLocal<int[]> FIRE = ThreadLocal.withInitial(() -> new int[1]);
	private static final ThreadLocal<int[]> BUILDING = ThreadLocal.withInitial(() -> new int[1]);

	private Damage() {}

	/** Runs something that damages the world. */
	public static void run(Runnable blows) {
		inside(DAMAGE, () -> {
			blows.run();
			return null;
		});
	}

	public static <T> T call(Supplier<T> blows) {
		return inside(DAMAGE, blows);
	}

	/** Runs the spreading of a fire: damage, but no fighting, so it does not keep the builders (and firemen) away. */
	public static void burn(Runnable spreading) {
		inside(FIRE, () -> {
			run(spreading);
			return null;
		});
	}

	static boolean isFire() {
		return FIRE.get()[0] > 0;
	}

	/** Runs a player's placing of a block. */
	public static <T> T building(Supplier<T> placing) {
		return inside(BUILDING, placing);
	}

	/** Whether what is changing right now is damage. */
	public static boolean active() {
		return DAMAGE.get()[0] > 0;
	}

	static boolean isBuilding() {
		return BUILDING.get()[0] > 0;
	}

	private static <T> T inside(ThreadLocal<int[]> mark, Supplier<T> action) {
		int[] depth = mark.get();
		depth[0]++;
		try {
			return action.get();
		} finally {
			depth[0]--;
		}
	}
}
