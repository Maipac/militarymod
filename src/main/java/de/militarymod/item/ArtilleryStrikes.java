package de.militarymod.item;

import de.militarymod.entity.ExplosiveProjectile;
import de.militarymod.entity.ModEntities;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Schedules rocket-artillery salvos (MLRS) called in with the field radio. */
public final class ArtilleryStrikes {
	private record Strike(ResourceKey<Level> dimension, Vec3 target, UUID caller, int rockets, int[] state) {}

	private static final List<Strike> STRIKES = new ArrayList<>();
	public static final int DELAY = 80;
	public static final int INTERVAL = 5;
	public static final double SPREAD = 7.0;

	private ArtilleryStrikes() {}

	public static void schedule(ServerLevel level, Vec3 target, Player caller, int rockets) {
		STRIKES.add(new Strike(level.dimension(), target, caller.getUUID(), rockets, new int[] {0, 0}));
	}

	public static void tick(MinecraftServer server) {
		Iterator<Strike> it = STRIKES.iterator();
		while (it.hasNext()) {
			Strike s = it.next();
			ServerLevel level = server.getLevel(s.dimension());
			if (level == null) {
				it.remove();
				continue;
			}
			int t = ++s.state()[0];
			if (t == DELAY - 30) {
				level.playSound(null, s.target().x, s.target().y + 20, s.target().z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.HOSTILE, 6.0F, 0.4F);
			}
			if (t >= DELAY && (t - DELAY) % INTERVAL == 0) {
				int fired = s.state()[1]++;
				Player caller = level.getPlayerByUUID(s.caller());
				double dx = (level.getRandom().nextDouble() * 2 - 1) * SPREAD;
				double dz = (level.getRandom().nextDouble() * 2 - 1) * SPREAD;
				Vec3 start = new Vec3(s.target().x + dx - 12, Math.min(s.target().y + 70, level.getMaxY() - 2), s.target().z + dz - 12);
				Vec3 impact = new Vec3(s.target().x + dx, s.target().y, s.target().z + dz);
				ExplosiveProjectile r = ExplosiveProjectile.create(ModEntities.ARTILLERY_ROCKET, level, ExplosiveProjectile.Kind.ARTILLERY_ROCKET, caller, start);
				r.setDeltaMovement(impact.subtract(start).normalize().scale(2.8));
				level.addFreshEntity(r);
				if (fired + 1 >= s.rockets()) {
					it.remove();
				}
			}
		}
	}
}
