package de.militarymod.client;

import de.militarymod.entity.DroneEntity;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.world.entity.Entity;

/**
 * Keeps one engine loop per drone that this client sees. A loop that the sound engine skipped (the drone was too far
 * away when it appeared), that ended or that was cut by a sound reload is started again a moment later; the drone's
 * pilot also gets the wind of a falcon.
 */
final class DroneSounds {
	private static final Map<Integer, Entry> ENTRIES = new HashMap<>();

	private static final class Entry {
		DroneSoundInstance engine;
		DroneSoundInstance wind;
		int cooldown;
	}

	private DroneSounds() {}

	static void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		if (level == null) {
			ENTRIES.clear();
			return;
		}
		SoundManager sounds = mc.getSoundManager();
		for (Entity e : level.entitiesForRendering()) {
			if (!(e instanceof DroneEntity drone) || drone.isRemoved() || drone.battery() <= 0) {
				continue;
			}
			Entry entry = ENTRIES.computeIfAbsent(drone.getId(), id -> new Entry());
			if (!active(sounds, entry.engine)) {
				if (entry.cooldown > 0) {
					entry.cooldown--;
				} else {
					// a failed start (too far away) is tried again every half second
					entry.cooldown = 10;
					entry.engine = new DroneSoundInstance(drone, false);
					sounds.play(entry.engine);
				}
			}
			if (drone.falcon() && drone.getId() == DroneEntity.clientDroneId && !active(sounds, entry.wind)) {
				entry.wind = new DroneSoundInstance(drone, true);
				sounds.play(entry.wind);
			}
		}
		ENTRIES.keySet().removeIf(id -> !(level.getEntity(id) instanceof DroneEntity drone) || drone.isRemoved());
	}

	private static boolean active(SoundManager sounds, DroneSoundInstance instance) {
		return instance != null && !instance.isStopped() && sounds.isActive(instance);
	}
}
