package de.militarymod.client;

import de.militarymod.entity.ExplosiveProjectile;
import de.militarymod.entity.FighterJetEntity;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * Continuously computed impact point (CCIP) for the jet's bombs: simulates the bomb with the same ballistics as
 * {@link ExplosiveProjectile} from the jet's current position and velocity and marks the impact point on the HUD.
 */
final class BombSight {
	private static final int MAX_TICKS = 400;

	private BombSight() {}

	static void draw(GuiGraphicsExtractor g, Minecraft mc, FighterJetEntity jet, float partialTick) {
		Vec3 impact = impactPoint(jet.level(), jet, partialTick);
		if (impact == null) {
			return;
		}
		Camera camera = mc.gameRenderer.mainCamera();
		Vec3 toImpact = impact.subtract(camera.position());
		Vector3fc forward = camera.forwardVector();
		if (toImpact.x * forward.x() + toImpact.y * forward.y() + toImpact.z * forward.z() <= 0.5) {
			return; // behind the camera
		}
		Vec3 ndc = mc.gameRenderer.projectPointToScreen(impact);
		int w = g.guiWidth();
		int h = g.guiHeight();
		int x = (int) Math.round((ndc.x + 1.0) * 0.5 * w);
		int y = (int) Math.round((1.0 - ndc.y) * 0.5 * h);
		int distance = (int) Math.round(Math.sqrt(Math.pow(impact.x - jet.getX(), 2) + Math.pow(impact.z - jet.getZ(), 2)));
		int color = 0xFFFF4040;
		if (x < 0 || x >= w || y < 0 || y >= h) {
			// impact point off screen: pin the marker to the edge so the pilot knows where to look
			x = Math.max(8, Math.min(w - 9, x));
			y = Math.max(8, Math.min(h - 9, y));
			color = 0xFFFFA040;
		}
		// diamond with a centre dot
		for (int i = 0; i <= 6; i++) {
			g.fill(x - 6 + i, y - i, x - 5 + i, y - i + 1, color);
			g.fill(x - 6 + i, y + i, x - 5 + i, y + i + 1, color);
			g.fill(x + 6 - i, y - i, x + 7 - i, y - i + 1, color);
			g.fill(x + 6 - i, y + i, x + 7 - i, y + i + 1, color);
		}
		g.fill(x - 1, y - 1, x + 2, y + 2, color);
		g.text(mc.font, Component.translatable("hud.militarymod.bomb_sight", distance), x + 10, y - 4, color, true);
	}

	private static @Nullable Vec3 impactPoint(Level level, FighterJetEntity jet, float partialTick) {
		Vec3 pos = jet.getPosition(partialTick).add(0.0, FighterJetEntity.BOMB_DROP_Y, 0.0);
		Vec3 vel = new Vec3(jet.getX() - jet.xo, jet.getY() - jet.yo, jet.getZ() - jet.zo).add(0.0, FighterJetEntity.BOMB_DROP_VY, 0.0);
		for (int i = 0; i < MAX_TICKS; i++) {
			// same order as ThrowableProjectile.tick: gravity, drag, then move
			vel = vel.add(0.0, -ExplosiveProjectile.BOMB_GRAVITY, 0.0).scale(ExplosiveProjectile.BOMB_DRAG);
			Vec3 next = pos.add(vel);
			if (next.y < level.getMinY()) {
				return null;
			}
			BlockHitResult hit = level.clip(new ClipContext(pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, CollisionContext.empty()));
			if (hit.getType() != HitResult.Type.MISS) {
				return hit.getLocation();
			}
			pos = next;
		}
		return null;
	}
}
