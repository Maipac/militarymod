package de.militarymod.client;

import de.militarymod.ModSounds;
import de.militarymod.entity.AttackHelicopterEntity;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

/** The beat of the rotor: blade slaps ten times a second, faster and louder the faster the rotor turns. */
public class HelicopterSoundInstance extends AbstractTickableSoundInstance {
	private final AttackHelicopterEntity heli;
	private int quiet;

	public HelicopterSoundInstance(AttackHelicopterEntity heli) {
		super(ModSounds.HELICOPTER_ROTOR_LOOP, SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
		this.heli = heli;
		this.looping = true;
		this.delay = 0;
		this.volume = 0.1F;
		this.pitch = 0.8F;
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
		// the "wop wop wop" is in the sound itself; the turning rotor makes it faster
		this.volume = Mth.clamp(0.15F + rotor * 1.7F, 0.0F, 2.2F);
		this.pitch = Mth.clamp(0.8F + rotor * 0.25F, 0.8F, 1.1F);
	}
}
