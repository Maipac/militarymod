package de.militarymod.mixin.client;

import de.militarymod.MilitaryMod;
import de.militarymod.client.ScopeState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mil-dot reticle with zoom level and laser range finder instead of the spyglass overlay. */
@Mixin(Hud.class)
public abstract class SniperScopeOverlayMixin {
	private static final Identifier SNIPER_SCOPE = MilitaryMod.id("textures/misc/sniper_scope.png");

	@Inject(method = "extractSpyglassOverlay", at = @At("HEAD"), cancellable = true)
	private void militarymod$sniperScope(GuiGraphicsExtractor graphics, float scale, CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		if (!ScopeState.sniperScoped(mc.player)) {
			return;
		}
		ci.cancel();
		float src = Math.min(graphics.guiWidth(), graphics.guiHeight());
		float ratio = Math.min(graphics.guiWidth() / src, graphics.guiHeight() / src) * scale;
		int size = Mth.floor(src * ratio);
		int left = (graphics.guiWidth() - size) / 2;
		int top = (graphics.guiHeight() - size) / 2;
		int right = left + size;
		int bottom = top + size;
		graphics.blit(RenderPipelines.GUI_TEXTURED, SNIPER_SCOPE, left, top, 0.0F, 0.0F, size, size, size, size);
		graphics.fill(RenderPipelines.GUI, 0, bottom, graphics.guiWidth(), graphics.guiHeight(), 0xFF000000);
		graphics.fill(RenderPipelines.GUI, 0, 0, graphics.guiWidth(), top, 0xFF000000);
		graphics.fill(RenderPipelines.GUI, 0, top, left, bottom, 0xFF000000);
		graphics.fill(RenderPipelines.GUI, right, top, graphics.guiWidth(), bottom, 0xFF000000);

		HitResult hit = mc.player.pick(512.0, 1.0F, false);
		Component range = hit.getType() == HitResult.Type.MISS
			? Component.translatable("hud.militarymod.scope_range_none")
			: Component.translatable("hud.militarymod.scope_range", (int) Math.round(hit.getLocation().distanceTo(mc.player.getEyePosition())));
		int cx = graphics.guiWidth() / 2;
		int cy = graphics.guiHeight() / 2;
		int textY = cy + size / 5;
		graphics.centeredText(mc.font, Component.literal(ScopeState.zoom() + "x"), cx, textY, 0xFFFF4040);
		graphics.centeredText(mc.font, range, cx, textY + 11, 0xFFFF4040);
		graphics.centeredText(mc.font, Component.translatable("hud.militarymod.scope_hint"), cx, bottom - 14 > textY + 30 ? bottom - 14 : textY + 24, 0xA0C0C0C0);
	}
}
