package de.militarymod.client;

import de.militarymod.MilitaryMod;
import de.militarymod.entity.GuidedNukeEntity;
import de.militarymod.entity.StealthBomberEntity;
import de.militarymod.missile.SatelliteScanner;
import de.militarymod.network.ModNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.level.material.MapColor;
import org.jspecify.annotations.Nullable;

/**
 * Satellite view of the stealth bomber: a reconnaissance picture of the land below and around the aircraft (the same
 * service the satellite terminal gives, see {@link SatelliteScanner}), with the aircraft, the reach of the glide bomb
 * and the contacts drawn on top. A click on the map picks the target, the red button releases a guided nuclear bomb.
 * Once the bomb is away the picture follows it: a click on the map points the bomb at another place, and for the last
 * stretch the view zooms in on the target by itself. While the view is open the aircraft holds heading and a level nose.
 */
public class StealthStrikeScreen extends Screen {
	private static final Identifier IMAGE = MilitaryMod.id("dynamic/stealth_image");
	private static final int PANEL_W = 170;
	private static final int[] SCALES = {4, 2, 1};
	private static @Nullable DynamicTexture texture;
	private static ModNetworking.@Nullable SatelliteImagePayload image;
	private static int scale = 4;
	private static int progress = -1;
	private static long progressAt;
	private static @Nullable Component status;
	private static int statusColor;
	private static long statusUntil;
	private static @Nullable Integer targetX;
	private static @Nullable Integer targetZ;

	// the bomb in flight (updates arrive every other tick while it flies)
	private static int bombId = -1;
	private static float bombX;
	private static float bombY;
	private static float bombZ;
	private static int bombTargetX;
	private static int bombTargetZ;
	private static int bombGround;
	private static int bombPhase;
	private static long bombSeen;
	private static long flashUntil;
	private static boolean closeUpDone;
	private static boolean confirm;
	private static long confirmUntil;

	private Button scaleButton;
	private Button hereButton;
	private Button targetButton;
	private Button dropButton;

	public StealthStrikeScreen() {
		super(Component.translatable("screen.militarymod.stealth"));
	}

	// ------------------------------------------------------------------ data from the server

	public static void onProgress(ModNetworking.SatelliteProgressPayload payload) {
		progress = payload.percent();
		progressAt = Util.getMillis();
	}

	public static void onStatus(ModNetworking.SatelliteStatusPayload payload) {
		showStatus(payload.message(), payload.ok() ? 0xFF60FF60 : 0xFFFF6060);
		if (!payload.ok()) {
			progress = -1;
		}
	}

	private static void showStatus(Component message, int color) {
		status = message;
		statusColor = color;
		statusUntil = Util.getMillis() + 9000L;
	}

	public static void onImage(ModNetworking.SatelliteImagePayload payload) {
		progress = -1;
		image = payload;
		if (texture == null) {
			texture = new DynamicTexture(() -> "militarymod stealth image", SatelliteScanner.SIZE, SatelliteScanner.SIZE, true);
			Minecraft.getInstance().getTextureManager().register(IMAGE, texture);
		}
		byte[] colors = payload.colors();
		for (int z = 0; z < SatelliteScanner.SIZE; z++) {
			for (int x = 0; x < SatelliteScanner.SIZE; x++) {
				int i = z * SatelliteScanner.SIZE + x;
				int argb = i < colors.length ? MapColor.getColorFromPackedId(colors[i]) : 0;
				texture.getPixels().setPixel(x, z, argb == 0 ? 0xFF000000 : argb);
			}
		}
		texture.upload();
	}

	public static void onTrack(ModNetworking.StealthTrackPayload payload) {
		Minecraft mc = Minecraft.getInstance();
		if (payload.bombId() != bombId) {
			// a new bomb: forget the picture of the previous strike, show the bomb from the start
			closeUpDone = false;
			confirm = false;
		}
		bombId = payload.bombId();
		bombX = payload.x();
		bombY = payload.y();
		bombZ = payload.z();
		bombTargetX = payload.targetX();
		bombTargetZ = payload.targetZ();
		bombGround = payload.groundY();
		bombPhase = payload.phase();
		bombSeen = mc.level != null ? mc.level.getGameTime() : 0L;
		if (bombPhase == 2) {
			flashUntil = Util.getMillis() + 3500L;
			showStatus(Component.translatable("message.militarymod.nuke_detonated", bombTargetX, bombTargetZ), 0xFFFFE060);
		}
	}

	/** Is a guided bomb flying right now (for the HUD and for steering)? */
	public static boolean bombFlying() {
		return bombId >= 0 && bombPhase < 2;
	}

	/** Blocks between the flying bomb and its target on the ground, or -1. */
	public static int bombDistance() {
		return bombFlying() ? (int) Math.round(Math.hypot(bombTargetX + 0.5 - bombX, bombTargetZ + 0.5 - bombZ)) : -1;
	}

	/** Called every client tick: forgets a bomb that has not reported for a while (the server stopped, the pilot left). */
	public static void tickState(Minecraft mc) {
		// a scan that nobody reports on any more (the server dropped it) must not keep the buttons locked for ever
		if (progress >= 0 && (mc.level == null || Util.getMillis() - progressAt > 20000L)) {
			progress = -1;
			if (mc.level != null) {
				showStatus(Component.translatable("message.militarymod.satellite_lost"), 0xFFFF6060);
			}
		}
		if (bombId >= 0 && mc.level != null && mc.level.getGameTime() - bombSeen > 80 && bombPhase < 2) {
			bombId = -1;
		}
		if (bombId >= 0 && bombPhase == 2 && Util.getMillis() > flashUntil + 20000L) {
			bombId = -1;
		}
	}

	// ------------------------------------------------------------------ geometry

	private int mapSize() {
		return Math.max(128, Math.min(this.height - 40, this.width - PANEL_W - 40));
	}

	private int mapLeft() {
		return (this.width - mapSize() - PANEL_W - 12) / 2;
	}

	private int mapTop() {
		return (this.height - mapSize()) / 2 + 6;
	}

	private @Nullable StealthBomberEntity jet() {
		Minecraft mc = Minecraft.getInstance();
		return mc.player != null && mc.player.getVehicle() instanceof StealthBomberEntity j && j.getControllingPassenger() == mc.player ? j : null;
	}

	private double span() {
		return image == null ? SatelliteScanner.SIZE * scale : SatelliteScanner.SIZE * image.scale();
	}

	/** Screen x of a world x, screen y of a world z (the picture is north-up: z grows downwards). */
	private double px(double wx) {
		return mapLeft() + (wx - (image.x() - span() / 2)) / span() * mapSize();
	}

	private double pz(double wz) {
		return mapTop() + (wz - (image.z() - span() / 2)) / span() * mapSize();
	}

	private int @Nullable [] worldAt(double mx, double my) {
		if (image == null) {
			return null;
		}
		double fx = (mx - mapLeft()) / mapSize();
		double fz = (my - mapTop()) / mapSize();
		if (fx < 0 || fx >= 1 || fz < 0 || fz >= 1) {
			return null;
		}
		return new int[] {(int) Math.floor(image.x() - span() / 2 + fx * span()), (int) Math.floor(image.z() - span() / 2 + fz * span())};
	}

	/** Estimated glide reach of the aircraft (the ground at the target is not known to the client: sea level is assumed). */
	private double reach(StealthBomberEntity jet) {
		Minecraft mc = Minecraft.getInstance();
		int sea = mc.level != null ? mc.level.getSeaLevel() : 63;
		return Math.min(StealthBomberEntity.MAX_REACH, GuidedNukeEntity.reach(jet.getY() - sea));
	}

	// ------------------------------------------------------------------ widgets

	@Override
	protected void init() {
		StealthBomberEntity.clientHoldLevel = true;
		int l = mapLeft() + mapSize() + 12;
		int t = mapTop();
		int y = t + 78;
		scaleButton = this.addRenderableWidget(Button.builder(scaleLabel(), b -> {
			scale = scale == 4 ? 2 : scale == 2 ? 1 : 4;
			b.setMessage(scaleLabel());
		}).bounds(l, y, PANEL_W, 20).build());
		hereButton = this.addRenderableWidget(Button.builder(Component.translatable("screen.militarymod.stealth.scan_here"), b -> {
			StealthBomberEntity j = jet();
			if (j != null) {
				scanAt(Mth.floor(j.getX()), Mth.floor(j.getZ()), scale);
			}
		}).bounds(l, y + 24, PANEL_W, 20).build());
		targetButton = this.addRenderableWidget(Button.builder(Component.translatable("screen.militarymod.stealth.scan_target"), b -> {
			if (targetX != null && targetZ != null) {
				scanAt(targetX, targetZ, scale);
			}
		}).bounds(l, y + 48, PANEL_W, 20).build());
		dropButton = this.addRenderableWidget(Button.builder(dropLabel(), b -> drop()).bounds(l, y + 76, PANEL_W, 22).build());
		this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> this.onClose())
			.bounds(l, Math.max(y + 164, t + mapSize() - 20), PANEL_W, 20).build());
		StealthBomberEntity j = jet();
		if (j != null && progress < 0 && (image == null || !covers(j.getX(), j.getZ()))) {
			scanAt(Mth.floor(j.getX()), Mth.floor(j.getZ()), scale);
		}
	}

	private boolean covers(double wx, double wz) {
		if (image == null) {
			return false;
		}
		double half = span() / 2;
		return Math.abs(wx - image.x()) < half && Math.abs(wz - image.z()) < half;
	}

	private static Component scaleLabel() {
		return Component.translatable("screen.militarymod.stealth.scale", SatelliteScanner.SIZE * scale);
	}

	private Component dropLabel() {
		return Component.translatable(confirm && Util.getMillis() < confirmUntil ? "screen.militarymod.stealth.drop_confirm" : "screen.militarymod.stealth.drop")
			.withStyle(net.minecraft.ChatFormatting.BOLD);
	}

	private void scanAt(int x, int z, int s) {
		if (progress >= 0) {
			return;
		}
		progress = 0;
		progressAt = Util.getMillis();
		ClientPlayNetworking.send(new ModNetworking.StealthActionPayload(ModNetworking.STEALTH_SCAN, x, z, s));
	}

	/** First click arms the button, the second one within three seconds releases the bomb. */
	private void drop() {
		if (targetX == null || targetZ == null || bombFlying()) {
			return;
		}
		if (!confirm || Util.getMillis() > confirmUntil) {
			confirm = true;
			confirmUntil = Util.getMillis() + 3000L;
			dropButton.setMessage(dropLabel());
			return;
		}
		confirm = false;
		dropButton.setMessage(dropLabel());
		ClientPlayNetworking.send(new ModNetworking.StealthActionPayload(ModNetworking.STEALTH_DROP, targetX, targetZ, 0));
	}

	// ------------------------------------------------------------------ input

	@Override
	public void tick() {
		StealthBomberEntity j = jet();
		if (j == null) {
			this.onClose();
			return;
		}
		if (confirm && Util.getMillis() > confirmUntil) {
			confirm = false;
			dropButton.setMessage(dropLabel());
		}
		// the last stretch: a sharp picture of the target area, taken once
		if (bombFlying() && !closeUpDone && progress < 0 && bombDistance() < 200 && bombY - bombGround < 160) {
			closeUpDone = true;
			scanAt(bombTargetX, bombTargetZ, 1);
		}
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (MilitaryModClient.jetWeaponKey.matches(event)) {
			this.onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		int[] w = worldAt(event.x(), event.y());
		if (w != null) {
			// next to a tower marker it is the tower that is meant
			ModNetworking.RadarContact tower = ContactStyle.towerAt(image, event.x(), event.y(), mapLeft(), mapTop(), mapSize());
			if (tower != null) {
				w = new int[] {(int) Math.floor(image.x() + tower.dx()), (int) Math.floor(image.z() + tower.dz())};
			}
			if (bombFlying()) {
				// steer the bomb in flight to the clicked place
				ClientPlayNetworking.send(new ModNetworking.StealthActionPayload(ModNetworking.STEALTH_STEER, w[0], w[1], bombId));
			} else {
				targetX = w[0];
				targetZ = w[1];
				confirm = false;
				dropButton.setMessage(dropLabel());
			}
			Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.6F));
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public void removed() {
		StealthBomberEntity.clientHoldLevel = false;
		confirm = false;
		super.removed();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	// ------------------------------------------------------------------ drawing

	private static void dot(GuiGraphicsExtractor g, int x, int y, int r, int color) {
		g.fill(x - r, y - r, x + r + 1, y + r + 1, color);
	}

	private void line(GuiGraphicsExtractor g, double x0, double y0, double x1, double y1, int color) {
		int steps = (int) Math.max(1, Math.ceil(Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0))));
		int left = mapLeft();
		int top = mapTop();
		int size = mapSize();
		for (int i = 0; i <= steps; i++) {
			int x = (int) Math.round(x0 + (x1 - x0) * i / steps);
			int y = (int) Math.round(y0 + (y1 - y0) * i / steps);
			if (x >= left && x < left + size && y >= top && y < top + size) {
				g.fill(x, y, x + 1, y + 1, color);
			}
		}
	}

	private void ring(GuiGraphicsExtractor g, double cx, double cy, double radius, int color, int dash) {
		int left = mapLeft();
		int top = mapTop();
		int size = mapSize();
		int steps = (int) Math.max(24, radius * 2.0);
		for (int i = 0; i < steps; i++) {
			if (dash > 0 && i / dash % 2 == 1) {
				continue;
			}
			double a = Math.PI * 2 * i / steps;
			int x = (int) Math.round(cx + Math.cos(a) * radius);
			int y = (int) Math.round(cy + Math.sin(a) * radius);
			if (x >= left && x < left + size && y >= top && y < top + size) {
				g.fill(x, y, x + 1, y + 1, color);
			}
		}
	}

	private void cross(GuiGraphicsExtractor g, int x, int y, int color) {
		g.fill(x - 9, y, x - 2, y + 1, color);
		g.fill(x + 3, y, x + 10, y + 1, color);
		g.fill(x, y - 9, x + 1, y - 2, color);
		g.fill(x, y + 3, x + 1, y + 10, color);
		ring(g, x, y, 5, color, 0);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		int size = mapSize();
		int left = mapLeft();
		int top = mapTop();
		int l = left + size + 12;
		StealthBomberEntity jet = jet();
		g.fill(left - 4, top - 18, l + PANEL_W + 4, top + size + 4, 0xE0081018);
		g.fill(left - 1, top - 1, left + size + 1, top + size + 1, 0xFF40E0A0);
		g.fill(left, top, left + size, top + size, 0xFF000000);
		g.text(this.font, Component.translatable("screen.militarymod.stealth.title"), left, top - 14, 0xFF70FFC0, false);

		ModNetworking.SatelliteImagePayload img = image;
		ModNetworking.RadarContact hovered = null;
		if (img != null && texture != null) {
			g.blit(IMAGE, left, top, left + size, top + size, 0.0F, 1.0F, 0.0F, 1.0F);
			double span = span();
			// contacts of the picture
			for (ModNetworking.RadarContact c : ContactStyle.layered(img.markers())) {
				int x = left + (int) Math.round((c.dx() / span + 0.5) * size);
				int y = top + (int) Math.round((c.dz() / span + 0.5) * size);
				if (x < left || x >= left + size || y < top || y >= top + size) {
					continue;
				}
				if (ContactStyle.isTower(c.type())) {
					ContactStyle.towerIcon(g, x, y, ContactStyle.color(c.type()));
				} else {
					g.fill(x - 2, y - 2, x + 3, y + 3, 0xFF000000);
					g.fill(x - 1, y - 1, x + 2, y + 2, ContactStyle.color(c.type()));
				}
				if (Math.abs(mouseX - x) <= 3 && Math.abs(mouseY - y) <= 3) {
					hovered = c;
				}
			}
			// grid every 64 blocks
			double x0 = img.x() - span / 2;
			double z0 = img.z() - span / 2;
			for (int gx = (int) Math.ceil(x0 / 64) * 64; gx < x0 + span; gx += 64) {
				int x = left + (int) Math.round((gx - x0) / span * size);
				g.fill(x, top, x + 1, top + size, 0x2840E0A0);
			}
			for (int gz = (int) Math.ceil(z0 / 64) * 64; gz < z0 + span; gz += 64) {
				int y = top + (int) Math.round((gz - z0) / span * size);
				g.fill(left, y, left + size, y + 1, 0x2840E0A0);
			}
			if (jet != null) {
				drawAircraft(g, jet, span);
			}
			drawBomb(g);
			if (targetX != null && targetZ != null && !bombFlying()) {
				cross(g, (int) Math.round(px(targetX + 0.5)), (int) Math.round(pz(targetZ + 0.5)), 0xFFFF3030);
			}
			g.text(this.font, Component.translatable("screen.militarymod.satellite.center", img.x(), img.z(), (int) span), left + 3, top + size - 11, 0xFFFFFFFF, true);
			g.text(this.font, "N", left + size / 2 - 2, top + 3, 0xFFFFFFFF, true);
		} else {
			g.centeredText(this.font, Component.translatable("screen.militarymod.satellite.no_image"), left + size / 2, top + size / 2 - (progress >= 0 ? 30 : 4), 0xFF70FFC0);
		}
		if (progress >= 0) {
			int barW = size - 40;
			int bx = left + 20;
			int by = top + size / 2 + 10;
			g.fill(bx - 1, by - 1, bx + barW + 1, by + 9, 0xFF40E0A0);
			g.fill(bx, by, bx + barW, by + 8, 0xFF000000);
			g.fill(bx, by, bx + barW * progress / 100, by + 8, 0xFF40E0A0);
			g.centeredText(this.font, Component.translatable("screen.militarymod.satellite.scanning", progress), left + size / 2, by - 12, 0xFFFFFFFF);
		}
		// the flash of the detonation covers the picture for a moment
		long now = Util.getMillis();
		if (now < flashUntil) {
			int alpha = (int) (255 * Math.min(1.0, (flashUntil - now) / 2000.0));
			g.fill(left, top, left + size, top + size, (alpha << 24) | 0xFFFFFF);
		}

		drawPanel(g, jet, l, top, size);
		super.extractRenderState(g, mouseX, mouseY, a);

		if (hovered != null) {
			g.setTooltipForNextFrame(Component.empty().append(ContactStyle.name(hovered)).append(" (Y " + hovered.y() + ")"), mouseX, mouseY);
		} else {
			int[] w = worldAt(mouseX, mouseY);
			if (w != null && jet != null) {
				int dist = (int) Math.round(Math.hypot(w[0] + 0.5 - jet.getX(), w[1] + 0.5 - jet.getZ()));
				g.setTooltipForNextFrame(Component.literal("X " + w[0] + "  Z " + w[1] + "  ·  " + dist + " m"), mouseX, mouseY);
			}
		}
	}

	private void drawAircraft(GuiGraphicsExtractor g, StealthBomberEntity jet, double span) {
		int size = mapSize();
		double ax = px(jet.getX());
		double az = pz(jet.getZ());
		double pxPerBlock = size / span;
		// the reach of the glide bomb and the circle inside which a target is too close (blast wave)
		double reach = reach(jet);
		ring(g, ax, az, reach * pxPerBlock, 0x9040E0FF, 0);
		ring(g, ax, az, StealthBomberEntity.MIN_TARGET_DISTANCE * pxPerBlock, 0x90FF4040, 3);
		int x = (int) Math.round(ax);
		int y = (int) Math.round(az);
		if (x >= mapLeft() && x < mapLeft() + size && y >= mapTop() && y < mapTop() + size) {
			double yaw = Math.toRadians(jet.getYRot());
			line(g, ax, az, ax - Math.sin(yaw) * 16, az + Math.cos(yaw) * 16, 0xFFFFFFFF);
			dot(g, x, y, 2, 0xFF000000);
			dot(g, x, y, 1, 0xFF40E0FF);
		}
	}

	private void drawBomb(GuiGraphicsExtractor g) {
		if (bombId < 0 || bombPhase == 2) {
			return;
		}
		double bx = px(bombX);
		double bz = pz(bombZ);
		double tx = px(bombTargetX + 0.5);
		double tz = pz(bombTargetZ + 0.5);
		line(g, bx, bz, tx, tz, 0xA0FFE040);
		cross(g, (int) Math.round(tx), (int) Math.round(tz), 0xFFFF3030);
		int x = (int) Math.round(bx);
		int y = (int) Math.round(bz);
		if (x >= mapLeft() && x < mapLeft() + mapSize() && y >= mapTop() && y < mapTop() + mapSize()) {
			dot(g, x, y, 3, 0xFF000000);
			dot(g, x, y, 2, 0xFFFFE040);
		}
	}

	private void drawPanel(GuiGraphicsExtractor g, @Nullable StealthBomberEntity jet, int l, int top, int size) {
		int color = 0xFF70FFC0;
		g.text(this.font, Component.translatable("screen.militarymod.stealth.status"), l, top, color, false);
		int row = top + 12;
		if (jet != null) {
			Minecraft mc = Minecraft.getInstance();
			int sea = mc.level != null ? mc.level.getSeaLevel() : 63;
			g.text(this.font, Component.translatable("screen.militarymod.stealth.altitude", (int) jet.getY(), (int) (jet.getY() - sea)), l, row, 0xFFFFFFFF, false);
			g.text(this.font, Component.translatable("screen.militarymod.stealth.bombs", jet.nukes(), StealthBomberEntity.BAY_CAPACITY), l, row + 11,
				jet.nukes() > 0 ? 0xFFFFE060 : 0xFFFF6060, false);
			g.text(this.font, Component.translatable("screen.militarymod.stealth.reach", (int) reach(jet), (int) StealthBomberEntity.MIN_TARGET_DISTANCE), l, row + 22, 0xFFA0C0D0, false);
		}
		// what is selected / what the bomb does
		Component line;
		int lineColor;
		if (bombFlying()) {
			int dist = bombDistance();
			line = Component.translatable("screen.militarymod.stealth.in_flight", dist, (int) (bombY - bombGround));
			lineColor = 0xFFFFE040;
		} else if (targetX != null && targetZ != null) {
			line = Component.translatable("screen.militarymod.stealth.selected", targetX, targetZ);
			lineColor = 0xFFFF6060;
		} else {
			line = Component.translatable("screen.militarymod.stealth.click_hint");
			lineColor = 0xFF8090A0;
		}
		int rows = 0;
		for (var part : this.font.split(line, PANEL_W)) {
			if (rows < 3) {
				g.text(this.font, part, l, row + 36 + rows * 10, lineColor, false);
			}
			rows++;
		}
		boolean armed = jet != null && jet.nukes() > 0 && targetX != null && targetZ != null && !bombFlying();
		dropButton.active = armed;
		targetButton.active = targetX != null && progress < 0;
		hereButton.active = progress < 0;
		dropButton.setMessage(bombFlying() ? Component.translatable("screen.militarymod.stealth.steer_hint") : dropLabel());
		// result of the last action
		int statusTop = top + 78 + 104;
		if (status != null && Util.getMillis() < statusUntil) {
			int n = 0;
			for (var part : this.font.split(status, PANEL_W)) {
				if (n < 3) {
					g.text(this.font, part, l, statusTop + n * 10, statusColor, false);
				}
				n++;
			}
		}
	}
}
