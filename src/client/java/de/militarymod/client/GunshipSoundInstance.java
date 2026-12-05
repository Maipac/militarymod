package de.militarymod.client;

import de.militarymod.entity.GunshipEntity;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

/** Deep turboprop drone that follows a gunship; it rises with the throttle. */
public class GunshipSoundInstance extends AbstractTickableSoundInstance {
	private final GunshipEntity ship;
	private int quiet;

	public GunshipSoundInstance(GunshipEntity ship) {
		super(SoundEvents.ELYTRA_FLYING, SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
		this.ship = ship;
		this.looping = true;
		this.delay = 0;
		this.volume = 0.1F;
		this.pitch = 0.4F;
		this.x = ship.getX();
		this.y = ship.getY();
		this.z = ship.getZ();
	}

	@Override
	public boolean canStartSilent() {
		return true;
	}

	@Override
	public void tick() {
		if (ship.isRemoved()) {
			ship.soundPlaying = false;
			this.stop();
			return;
		}
		this.x = ship.getX();
		this.y = ship.getY() + 3.0;
		this.z = ship.getZ();
		float throttle = ship.shownThrottle();
		if (throttle < 0.01F && ship.onGround()) {
			if (++quiet > 60) {
				ship.soundPlaying = false;
				this.stop();
				return;
			}
		} else {
			quiet = 0;
		}
		this.volume = Mth.clamp(0.6F + throttle * 1.6F, 0.0F, 2.4F);
		this.pitch = Mth.clamp(0.32F + throttle * 0.2F, 0.3F, 0.6F);
	}
}
