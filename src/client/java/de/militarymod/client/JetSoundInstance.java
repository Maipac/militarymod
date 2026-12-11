package de.militarymod.client;

import de.militarymod.ModSounds;
import de.militarymod.entity.FighterJetEntity;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

/** Turbofan roar and whine that follow a jet; louder and higher the faster it flies. */
public class JetSoundInstance extends AbstractTickableSoundInstance {
	private final FighterJetEntity jet;
	private int quiet;

	public JetSoundInstance(FighterJetEntity jet) {
		super(ModSounds.JET_ENGINE_LOOP, SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
		this.jet = jet;
		this.looping = true;
		this.delay = 0;
		this.volume = 0.1F;
		this.x = jet.getX();
		this.y = jet.getY();
		this.z = jet.getZ();
	}

	@Override
	public boolean canStartSilent() {
		return true;
	}

	@Override
	public void tick() {
		if (jet.isRemoved()) {
			jet.soundPlaying = false;
			this.stop();
			return;
		}
		this.x = jet.getX();
		this.y = jet.getY();
		this.z = jet.getZ();
		float s = (float) jet.clientSpeed;
		if (s < 0.03F) {
			if (++quiet > 60) {
				jet.soundPlaying = false;
				this.stop();
				return;
			}
		} else {
			quiet = 0;
		}
		this.volume = Mth.clamp((0.25F + s * 0.6F) * jet.engineLoudness(), 0.0F, 1.4F);
		this.pitch = Mth.clamp(0.62F + s * 0.30F, 0.6F, 1.5F);
	}
}
