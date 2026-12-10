package de.militarymod.client;

import de.militarymod.MilitaryMod;
import de.militarymod.entity.AntiAirEntity;
import de.militarymod.entity.CommandVehicleEntity;
import de.militarymod.entity.ConvoyVehicleEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** Renders every convoy vehicle: the model (see {@link ConvoyModel}) is picked by the vehicle kind. */
public class ConvoyRenderer<T extends ConvoyVehicleEntity> extends MobRenderer<T, ConvoyRenderState, ConvoyModel> {
	private final Identifier texture;
	private final ConvoyModel.Kind kind;

	public ConvoyRenderer(EntityRendererProvider.Context context, ConvoyModel.Kind kind) {
		super(context, new ConvoyModel(context.bakeLayer(ConvoyModel.layer(kind)), kind), kind.shadow);
		this.kind = kind;
		this.texture = MilitaryMod.id("textures/entity/" + kind.id + ".png");
	}

	@Override
	public ConvoyRenderState createRenderState() {
		return new ConvoyRenderState();
	}

	@Override
	public Identifier getTextureLocation(ConvoyRenderState state) {
		return texture;
	}

	@Override
	public void extractRenderState(T entity, ConvoyRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.turretYaw = Mth.wrapDegrees(entity.aimYaw() - state.bodyRot);
		state.gunPitch = entity.aimPitch();
		state.recoil = Math.max(0.0F, entity.recoil() - partialTicks) / ConvoyVehicleEntity.RECOIL_TICKS;
		state.mast = 1.0F;
		state.dishSpin = state.ageInTicks * 0.18F;
		if (entity instanceof CommandVehicleEntity command) {
			state.mast = command.mast();
			if (state.mast < 1.0F) {
				state.dishSpin = 0.0F;
			}
		} else if (entity instanceof AntiAirEntity && entity.targetId() >= 0) {
			state.dishSpin = state.ageInTicks * 0.5F; // tracking: the radar runs faster
		}
	}

	@Override
	protected float getFlipDegrees() {
		return 0.0F;
	}
}
