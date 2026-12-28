package de.militarymod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import de.militarymod.MilitaryMod;
import de.militarymod.item.ModItems;
import de.militarymod.item.ProtectiveGear;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Draws helmet, vest and goggles on players, armour stands and other humanoids with the 3D model {@link GearModel}. */
public class GearRenderer implements ArmorRenderer {
	private static final Identifier TEXTURE = MilitaryMod.id("textures/entity/protective_gear.png");

	private final GearModel off;
	private final GearModel on;

	private GearRenderer(EntityRendererProvider.Context context, GearModel.Piece off, GearModel.Piece on) {
		this.off = new GearModel(context.bakeLayer(off.layer));
		this.on = off == on ? this.off : new GearModel(context.bakeLayer(on.layer));
	}

	static void register() {
		for (GearModel.Piece piece : GearModel.Piece.values()) {
			ModelLayerRegistry.registerModelLayer(piece.layer, () -> GearModel.createLayer(piece));
		}
		register(GearModel.Piece.HELMET, GearModel.Piece.HELMET, ModItems.COMBAT_HELMET);
		register(GearModel.Piece.HELMET_GOGGLES_UP, GearModel.Piece.HELMET_GOGGLES_DOWN, ModItems.COMBAT_HELMET_NVG);
		register(GearModel.Piece.GOGGLES_UP, GearModel.Piece.GOGGLES_DOWN, ModItems.NIGHT_VISION_GOGGLES);
		register(GearModel.Piece.VEST, GearModel.Piece.VEST, ModItems.KEVLAR_VEST);
	}

	private static void register(GearModel.Piece off, GearModel.Piece on, net.minecraft.world.item.Item item) {
		ArmorRenderer.register((ArmorRenderer.Factory) context -> new GearRenderer(context, off, on), item);
	}

	@Override
	public void render(PoseStack pose, SubmitNodeCollector collector, ItemStack stack, HumanoidRenderState state, EquipmentSlot slot, int light,
		HumanoidModel<HumanoidRenderState> wearer) {
		GearModel model = ProtectiveGear.gogglesOn(stack) ? on : off;
		ArmorRenderer.submitTransformCopyingModel(wearer, state, model, state, false, collector, pose,
			RenderTypes.armorCutoutNoCull(TEXTURE), light, OverlayTexture.NO_OVERLAY, state.outlineColor);
		if (stack.hasFoil()) {
			ArmorRenderer.submitTransformCopyingModel(wearer, state, model, state, false, collector, pose,
				RenderTypes.armorCutoutNoCullGlint(TEXTURE), light, OverlayTexture.NO_OVERLAY, state.outlineColor);
		}
	}

	/** The goggles and the helmet are the whole head gear: no flat item on top of the head. */
	@Override
	public boolean shouldRenderDefaultHeadItem(LivingEntity entity, ItemStack stack) {
		return false;
	}
}
