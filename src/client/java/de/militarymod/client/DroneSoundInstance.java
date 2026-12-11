package de.militarymod.client;

import de.militarymod.ModSounds;
import de.militarymod.entity.DroneEntity;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

/**
 * The engine of a drone as a loop that follows it: the quadcopter hums, the kamikaze drone buzzes like a two-stroke
 * moped, the falcon whistles like a small turbojet. Pitch and volume follow the speed; when the battery is empty
 * the motors wind down. The pilot hears the same engine, quieter (and, for the falcon, the wind on top: {@link #wind}).
 */
public class DroneSoundInstance extends AbstractTickableSoundInstance {
	private static final int WIND_DOWN_TICKS = 30;

	private final DroneEntity drone;
	private final boolean wind;
	private double lastX;
	private double lastY;
	private double lastZ;
	private float speed;
	private int dying;

	/** @param wind the rush of air that the pilot of a falcon hears instead of a distant engine */
	public DroneSoundInstance(DroneEntity drone, boolean wind) {
		super(wind ? ModSounds.DRONE_WIND_LOOP : loop(drone), SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
		this.drone = drone;
		this.wind = wind;
		this.looping = true;
		this.delay = 0;
		this.volume = 0.05F;
		this.x = drone.getX();
		this.y = drone.getY();
		this.z = drone.getZ();
		this.lastX = x;
		this.lastY = y;
		this.lastZ = z;
		if (wind) {
			// no distance at all: it is the air around the camera
			this.relative = true;
			this.attenuation = SoundInstance.Attenuation.NONE;
			this.x = 0.0;
			this.y = 0.0;
			this.z = 0.0;
		}
	}

	private static SoundEvent loop(DroneEntity drone) {
		return drone.falcon() ? ModSounds.DRONE_FALCON_LOOP : drone.kamikaze() ? ModSounds.DRONE_KAMIKAZE_LOOP : ModSounds.DRONE_RECON_LOOP;
	}

	@Override
	public boolean canStartSilent() {
		return true;
	}

	@Override
	public void tick() {
		if (drone.isRemoved() || wind && drone.getId() != DroneEntity.clientDroneId) {
			this.stop();
			return;
		}
		double px = drone.getX();
		double py = drone.getY();
		double pz = drone.getZ();
		double dx = px - lastX;
		double dy = py - lastY;
		double dz = pz - lastZ;
		lastX = px;
		lastY = py;
		lastZ = pz;
		float raw = (float) Math.min(Math.sqrt(dx * dx + dy * dy + dz * dz), 5.0);
		// the client sees the position in small uneven steps: smooth them, an engine does not change its note at once either
		speed += (raw - speed) * 0.12F;
		if (!wind) {
			this.x = px;
			this.y = py;
			this.z = pz;
		}
		if (drone.battery() <= 0 && ++dying > WIND_DOWN_TICKS) {
			this.stop();
			return;
		}
		float alive = 1.0F - (float) dying / WIND_DOWN_TICKS;
		boolean mine = drone.getId() == DroneEntity.clientDroneId;
		float vol;
		float pit;
		if (wind) {
			vol = Mth.clamp((speed - 0.5F) / 3.0F, 0.0F, 1.0F) * 0.6F;
			pit = 0.65F + speed * 0.18F;
		} else if (drone.falcon()) {
			// the booster covers the first moments after the launch
			float ramp = Mth.clamp(0.35F + drone.tickCount / 24.0F * 0.65F, 0.0F, 1.0F);
			vol = (0.95F + speed * 0.08F) * ramp * (mine ? 0.5F : 1.0F);
			pit = 0.60F + speed * 0.27F;
		} else if (drone.kamikaze()) {
			vol = (0.85F + speed * 0.30F) * (mine ? 0.5F : 1.0F);
			pit = 0.78F + speed * 0.62F;
		} else {
			vol = (0.55F + speed * 0.55F) * (mine ? 0.5F : 1.0F);
			pit = 0.72F + speed * 1.05F + (drone.piloted() ? 0.04F : 0.0F);
		}
		// out of battery: the motors wind down
		this.volume = Mth.clamp(vol * alive, 0.0F, 2.0F);
		this.pitch = Mth.clamp(pit * (0.55F + 0.45F * alive), 0.5F, 2.0F);
	}
}
