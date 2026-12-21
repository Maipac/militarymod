package de.militarymod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.militarymod.MilitaryMod;
import de.militarymod.entity.OrbitalBeamEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/**
 * Draws the orbital laser (a glowing column from the ground into the sky) and the falling rod of god (a white-hot rod
 * with a fiery trail). Only translucent prisms and discs in a plain white texture, tinted by the vertex colours,
 * drawn at full brightness like a beacon beam.
 */
public class OrbitalBeamRenderer extends EntityRenderer<OrbitalBeamEntity, OrbitalBeamRenderState> {
	private static final Identifier TEXTURE = MilitaryMod.id("textures/entity/orbital_beam.png");
	private static final int FULL_BRIGHT = 0xF000F0;
	private static final int SIDES = 10;
	/** Height of the column of light (the satellites are above all of it). */
	private static final float SKY = 320.0F;
	/** The rod starts this high above the ground and falls this many blocks per tick (matches OrbitalStrikes). */
	private static final float ROD_START = 352.0F;
	private static final int ROD_FALL_TICKS = 40;

	public OrbitalBeamRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public OrbitalBeamRenderState createRenderState() {
		return new OrbitalBeamRenderState();
	}

	@Override
	public void extractRenderState(OrbitalBeamEntity entity, OrbitalBeamRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.kind = entity.kind();
		state.phase = entity.phase();
		state.phaseTicks = entity.phaseTicks() + partialTicks;
	}

	@Override
	protected int getBlockLightLevel(OrbitalBeamEntity entity, net.minecraft.core.BlockPos pos) {
		return 15;
	}

	@Override
	protected AABB getBoundingBoxForCulling(OrbitalBeamEntity entity, float partialTicks) {
		return new AABB(entity.getX() - 8, entity.getY() - 4, entity.getZ() - 8, entity.getX() + 8, entity.getY() + 520, entity.getZ() + 8);
	}

	@Override
	public void submit(OrbitalBeamRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		poseStack.pushPose();
		collector.submitCustomGeometry(poseStack, RenderTypes.beaconBeam(TEXTURE, true), (pose, buffer) -> {
			if (state.kind == OrbitalBeamEntity.LASER) {
				laser(pose, buffer, state);
			} else {
				rod(pose, buffer, state);
			}
		});
		poseStack.popPose();
		super.submit(state, poseStack, collector, camera);
	}

	// ------------------------------------------------------------------ laser

	private static void laser(PoseStack.Pose pose, VertexConsumer vc, OrbitalBeamRenderState st) {
		float t = st.phaseTicks;
		float pulse = 1.0F + 0.07F * Mth.sin(t * 0.9F) + 0.04F * Mth.sin(t * 2.3F);
		if (st.phase == OrbitalBeamEntity.CHARGE) {
			float p = Mth.clamp(t / 100.0F, 0.0F, 1.0F);
			float flicker = 0.75F + 0.25F * Mth.sin(t * 1.7F);
			// a thin guide beam that gets brighter and thicker
			prism(pose, vc, 0.1F + 0.35F * p, 0.1F + 0.35F * p, 0.0F, SKY, 0x9CD2FF, (0.45F + 0.45F * p) * flicker, 0.15F * flicker);
			prism(pose, vc, 0.3F + 1.0F * p, 0.3F + 1.0F * p, 0.0F, SKY, 0x5C9CFF, 0.18F * p * flicker, 0.0F);
			// the warning ring on the ground, and a second ring that closes in on the target
			ring(pose, vc, 4.5F, 0.35F, 0.12F, 0xFF5030, 0.55F * flicker);
			float inner = 4.5F * (1.0F - p) + 0.4F;
			ring(pose, vc, inner, 0.3F, 0.14F, 0xFFE0B0, 0.7F);
			disc(pose, vc, 4.5F * (1.0F - p) + 1.0F, 0.1F, 0xFF8040, 0.25F * p, 0.0F);
			return;
		}
		float fade = 1.0F;
		float grow = 1.0F;
		if (st.phase == OrbitalBeamEntity.FADE) {
			fade = Mth.clamp(1.0F - t / OrbitalBeamEntity.FADE_TICKS, 0.0F, 1.0F);
			grow = 0.4F + 0.6F * fade;
		} else {
			grow = Mth.clamp(0.3F + t / 5.0F, 0.0F, 1.0F);
		}
		float k = pulse * grow;
		// white core, blue-white glow, wide faint halo
		prism(pose, vc, 1.2F * k, 1.0F * k, -2.0F, SKY, 0xFFFFFF, 0.97F * fade, 0.6F * fade);
		prism(pose, vc, 2.3F * k, 1.9F * k, -2.0F, SKY, 0xB4DCFF, 0.55F * fade, 0.2F * fade);
		prism(pose, vc, 3.8F * k, 3.0F * k, -2.0F, SKY, 0x4C8CFF, 0.3F * fade, 0.06F * fade);
		prism(pose, vc, 5.4F * k, 4.2F * k, -2.0F, SKY * 0.6F, 0x3A6CFF, 0.13F * fade, 0.0F);
		// glowing ground under the beam, with a white-hot centre
		disc(pose, vc, 7.0F * k, 0.12F, 0x9CD0FF, 0.5F * fade, 0.0F);
		disc(pose, vc, 3.4F * k, 0.16F, 0xFFFFFF, 0.9F * fade, 0.1F * fade);
		ring(pose, vc, 4.6F * grow, 0.4F, 0.2F, 0xFF7A30, 0.6F * fade);
	}

	// ------------------------------------------------------------------ rod of god

	private static void rod(PoseStack.Pose pose, VertexConsumer vc, OrbitalBeamRenderState st) {
		float t = st.phaseTicks;
		if (st.phase == OrbitalBeamEntity.WARNING) {
			float flicker = 0.6F + 0.4F * Mth.sin(t * 0.5F);
			ring(pose, vc, 14.0F, 0.6F, 0.15F, 0xFF3A20, 0.65F * flicker);
			ring(pose, vc, 7.0F, 0.4F, 0.15F, 0xFF3A20, 0.5F * flicker);
			disc(pose, vc, 14.0F, 0.1F, 0xFF3010, 0.16F * flicker, 0.04F * flicker);
			// a faint streak in the sky where the rod will come down
			prism(pose, vc, 0.25F, 0.25F, 0.0F, SKY, 0xFF8050, 0.55F * flicker, 0.1F);
			return;
		}
		float head = Math.max(0.0F, (ROD_FALL_TICKS - t) * (ROD_START / ROD_FALL_TICKS));
		// Drawn from the inside out: the translucent layers write depth, so a wide layer drawn first would hide the core.
		// the rod itself: white-hot, a pointed tip at the bottom
		cone(pose, vc, 1.6F, head, head + 5.0F, 0xFFFFFF, 1.0F);
		prism(pose, vc, 1.6F, 1.4F, head + 5.0F, head + 40.0F, 0xFFF4D0, 1.0F, 0.9F);
		// glow around the rod
		prism(pose, vc, 4.2F, 4.2F, head + 2.0F, head + 44.0F, 0xFFAA50, 0.45F, 0.2F);
		// long fiery trail above the rod, fading out upwards
		prism(pose, vc, 1.8F, 4.0F, head + 36.0F, head + 200.0F, 0xFFD890, 0.6F, 0.0F);
		prism(pose, vc, 3.2F, 9.0F, head + 36.0F, head + 170.0F, 0xFF6A20, 0.6F, 0.0F);
		// the air in front of it lights up the ground
		if (head < 90.0F) {
			float f = 1.0F - head / 90.0F;
			disc(pose, vc, 10.0F + 20.0F * f, 0.12F, 0xFFC070, 0.45F * f, 0.0F);
		}
	}

	// ------------------------------------------------------------------ shapes

	private static void vertex(PoseStack.Pose pose, VertexConsumer vc, float x, float y, float z, int rgb, float alpha) {
		int a = Mth.clamp((int) (alpha * 255.0F), 0, 255);
		vc.addVertex(pose, x, y, z).setColor((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF, a)
			.setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0.0F, 1.0F, 0.0F);
	}

	/** A quad that is visible from both sides. */
	private static void quad(PoseStack.Pose pose, VertexConsumer vc,
		float x0, float y0, float z0, int rgb0, float a0,
		float x1, float y1, float z1, int rgb1, float a1,
		float x2, float y2, float z2, int rgb2, float a2,
		float x3, float y3, float z3, int rgb3, float a3) {
		vertex(pose, vc, x0, y0, z0, rgb0, a0);
		vertex(pose, vc, x1, y1, z1, rgb1, a1);
		vertex(pose, vc, x2, y2, z2, rgb2, a2);
		vertex(pose, vc, x3, y3, z3, rgb3, a3);
		vertex(pose, vc, x3, y3, z3, rgb3, a3);
		vertex(pose, vc, x2, y2, z2, rgb2, a2);
		vertex(pose, vc, x1, y1, z1, rgb1, a1);
		vertex(pose, vc, x0, y0, z0, rgb0, a0);
	}

	/** A prism with the given radii at the bottom and at the top and the given opacity at both ends. */
	private static void prism(PoseStack.Pose pose, VertexConsumer vc, float rBottom, float rTop, float y0, float y1, int rgb, float aBottom, float aTop) {
		for (int i = 0; i < SIDES; i++) {
			float a = Mth.TWO_PI * i / SIDES;
			float b = Mth.TWO_PI * (i + 1) / SIDES;
			float ca = Mth.cos(a);
			float sa = Mth.sin(a);
			float cb = Mth.cos(b);
			float sb = Mth.sin(b);
			quad(pose, vc,
				ca * rBottom, y0, sa * rBottom, rgb, aBottom,
				cb * rBottom, y0, sb * rBottom, rgb, aBottom,
				cb * rTop, y1, sb * rTop, rgb, aTop,
				ca * rTop, y1, sa * rTop, rgb, aTop);
		}
	}

	/** A cone with its tip at y0 and the given radius at y1. */
	private static void cone(PoseStack.Pose pose, VertexConsumer vc, float radius, float y0, float y1, int rgb, float alpha) {
		prism(pose, vc, 0.0F, radius, y0, y1, rgb, alpha, alpha);
	}

	/** A flat disc on the ground: opacity {@code center} in the middle, {@code edge} at the rim. */
	private static void disc(PoseStack.Pose pose, VertexConsumer vc, float radius, float y, int rgb, float center, float edge) {
		int n = SIDES * 2;
		for (int i = 0; i < n; i++) {
			float a = Mth.TWO_PI * i / n;
			float b = Mth.TWO_PI * (i + 1) / n;
			quad(pose, vc,
				0.0F, y, 0.0F, rgb, center,
				Mth.cos(a) * radius, y, Mth.sin(a) * radius, rgb, edge,
				Mth.cos(b) * radius, y, Mth.sin(b) * radius, rgb, edge,
				0.0F, y, 0.0F, rgb, center);
		}
	}

	/** A flat ring on the ground. */
	private static void ring(PoseStack.Pose pose, VertexConsumer vc, float radius, float width, float y, int rgb, float alpha) {
		int n = SIDES * 4;
		float in = Math.max(0.0F, radius - width / 2.0F);
		float out = radius + width / 2.0F;
		for (int i = 0; i < n; i++) {
			float a = Mth.TWO_PI * i / n;
			float b = Mth.TWO_PI * (i + 1) / n;
			quad(pose, vc,
				Mth.cos(a) * in, y, Mth.sin(a) * in, rgb, alpha,
				Mth.cos(a) * out, y, Mth.sin(a) * out, rgb, alpha,
				Mth.cos(b) * out, y, Mth.sin(b) * out, rgb, alpha,
				Mth.cos(b) * in, y, Mth.sin(b) * in, rgb, alpha);
		}
	}
}
