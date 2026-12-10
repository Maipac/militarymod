package de.militarymod.client;

import de.militarymod.entity.AttackHelicopterEntity;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

/** The beat of the rotor: a low rushing loop whose volume pulses three times a second, louder the faster the rotor turns. */
public class HelicopterSoundInstance extends AbstractTickableSoundInstance {
	private final AttackHelicopterEntity heli;
	private int quiet;

	public HelicopterSoundInstance(AttackHelicopterEntity heli) {
		super(SoundEvents.ELYTRA_FLYING, SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
		this.heli = heli;
		this.looping = true;
		this.delay = 0;
		this.volume = 0.1F;
		this.pitch = 0.5F;
		this.x = heli.getX();
		this.y = heli.getY();
		this.z = heli.getZ();
	}

	@Override
	public boolean canStartSilent() {
		return true;
	}

	@Override
	public void tick() {
		if (heli.isRemoved()) {
			heli.soundPlaying = false;
			this.stop();
			return;
		}
		this.x = heli.getX();
		this.y = heli.getY() + 2.0;
		this.z = heli.getZ();
		float rotor = heli.rotor();
		if (rotor < 0.02F) {
			if (++quiet > 40) {
				heli.soundPlaying = false;
				this.stop();
				return;
			}
		} else {
			quiet = 0;
		}
		// two loud ticks and a quiet one: the "wop wop wop"
		float beat = heli.tickCount % 3 == 0 ? 0.45F : 1.0F;
		this.volume = Mth.clamp((0.15F + rotor * 1.9F) * beat, 0.0F, 2.4F);
		this.pitch = Mth.clamp(0.5F + rotor * 0.18F, 0.5F, 0.7F);
	}
}
