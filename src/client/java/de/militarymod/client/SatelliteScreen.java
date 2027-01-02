package de.militarymod.client;

import de.militarymod.MilitaryMod;
import de.militarymod.missile.SatelliteScanner;
import de.militarymod.network.ModNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.material.MapColor;
import org.jspecify.annotations.Nullable;

/** Satellite terminal: request a reconnaissance image, pick a target on it, hand it to the target designator. */
public class SatelliteScreen extends Screen {
	private static final Identifier IMAGE = MilitaryMod.id("dynamic/satellite_image");
	private static final int PANEL_W = 150;
	private static @Nullable DynamicTexture texture;
	private static ModNetworking.@Nullable SatelliteImagePayload lastImage;
	private static int scale = 1;
	private static int progress = -1;
	private static long progressAt;
	/** The server reports a running scan at least every second; no word for this long means the scan is lost. */
	private static final long PROGRESS_TIMEOUT_MS = 20000L;
	private static @Nullable Integer selectedX;
	private static @Nullable Integer selectedZ;
	/** Name of the tower that was picked, null for a bare point. */
	private static @Nullable Component selectedTower;
	private static @Nullable Component status;
	private static int statusColor;
	private static long statusUntil;

	// panel rows, relative to the image top
	private static final int ROW_LABEL = 0;
	private static final int ROW_X = 12;
	private static final int ROW_Z = 32;
	private static final int ROW_SCALE = 54;
	private static final int ROW_SCAN = 78;
	private static final int ROW_DESIGNATE = 102;
	private static final int ROW_TARGET = 128;
	private static final int ROW_STATUS = 140;
	private static final int ROW_HINT = 164;

	private final BlockPos pos;
	private final int satellites;
	private final int startX;
	private final int startZ;
	private EditBox xBox;
	private EditBox zBox;
	private Button scaleButton;
	private Button scanButton;
	private Button designateButton;

	public SatelliteScreen(ModNetworking.OpenSatellitePayload data) {
		super(Component.translatable("screen.militarymod.satellite"));
		this.pos = data.pos();
		this.satellites = data.satellites();
		this.startX = lastImage != null ? lastImage.x() : data.x();
		this.startZ = lastImage != null ? lastImage.z() : data.z();
	}

	// ------------------------------------------------------------------ incoming data

	public static void onProgress(ModNetworking.SatelliteProgressPayload payload) {
		progress = payload.percent();
		progressAt = net.minecraft.util.Util.getMillis();
	}

	/**
	 * Called every client tick: a scan that nobody reports on any more (the server dropped it, the connection or the world
	 * changed) must not leave the screen waiting for ever with a greyed-out "take image" button.
	 */
	public static void tickState(Minecraft mc) {
		if (progress < 0) {
			return;
		}
		if (mc.level == null) {
			progress = -1;
		} else if (net.minecraft.util.Util.getMillis() - progressAt > PROGRESS_TIMEOUT_MS) {
			progress = -1;
			showStatus(Component.translatable("message.militarymod.satellite_lost"), 0xFFFF6060);
		}
	}

	public static void onStatus(ModNetworking.SatelliteStatusPayload payload) {
		showStatus(payload.message(), payload.ok() ? 0xFF60FF60 : 0xFFFF6060);
	}

	private static void showStatus(Component message, int color) {
		status = message;
		statusColor = color;
		statusUntil = net.minecraft.util.Util.getMillis() + 10000L;
	}

	public static void onImage(ModNetworking.SatelliteImagePayload payload) {
		progress = -1;
		lastImage = payload;
		selectedX = null;
		selectedZ = null;
		selectedTower = null;
		if (texture == null) {
			texture = new DynamicTexture(() -> "militarymod satellite image", SatelliteScanner.SIZE, SatelliteScanner.SIZE, true);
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

	// ------------------------------------------------------------------ layout

	private int imageSize() {
		int s = Math.min(this.height - 40, this.width - PANEL_W - 40);
		return Math.max(128, s);
	}

	private int imageLeft() {
		return (this.width - imageSize() - PANEL_W - 12) / 2;
	}

	private int imageTop() {
		return (this.height - imageSize()) / 2 + 6;
	}

	/** The done button sits at the bottom of the image, but never on top of the panel text. */
	private int doneTop() {
		return imageTop() + Math.max(imageSize() - 20, ROW_HINT + 22);
	}

	@Override
	protected void init() {
		int l = imageLeft() + imageSize() + 12;
		int t = imageTop();
		xBox = new EditBox(this.font, l + 12, t + ROW_X, PANEL_W - 12, 16, Component.literal("X"));
		xBox.setMaxLength(9);
		xBox.setValue(String.valueOf(startX));
		zBox = new EditBox(this.font, l + 12, t + ROW_Z, PANEL_W - 12, 16, Component.literal("Z"));
		zBox.setMaxLength(9);
		zBox.setValue(String.valueOf(startZ));
		this.addRenderableWidget(xBox);
		this.addRenderableWidget(zBox);
		scaleButton = this.addRenderableWidget(Button.builder(scaleLabel(), b -> {
			scale = scale == 1 ? 2 : 1;
			b.setMessage(scaleLabel());
		}).bounds(l, t + ROW_SCALE, PANEL_W, 20).build());
		scanButton = this.addRenderableWidget(Button.builder(Component.translatable("screen.militarymod.satellite.scan"), b -> scan())
			.bounds(l, t + ROW_SCAN, PANEL_W, 20).build());
		designateButton = this.addRenderableWidget(Button.builder(Component.translatable("screen.militarymod.satellite.designate"), b -> designate())
			.bounds(l, t + ROW_DESIGNATE, PANEL_W, 20).build());
		this.addRenderableWidget(Button.builder(Component.translatable("screen.militarymod.satellite.orbit"), b ->
				ClientPlayNetworking.send(new ModNetworking.OrbitActionPayload(pos, ModNetworking.ORBIT_OPEN, 0)))
			.bounds(l, doneTop(), PANEL_W - 58, 20).build());
		this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> this.onClose())
			.bounds(l + PANEL_W - 54, doneTop(), 54, 20).build());
	}

	private static Component scaleLabel() {
		return Component.translatable("screen.militarymod.satellite.scale", SatelliteScanner.SIZE * scale);
	}

	private @Nullable Integer parse(EditBox box) {
		try {
			return Integer.parseInt(box.getValue().trim());
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private void scan() {
		Integer x = parse(xBox);
		Integer z = parse(zBox);
		if (x == null || z == null || progress >= 0) {
			return;
		}
		progress = 0;
		progressAt = net.minecraft.util.Util.getMillis();
		ClientPlayNetworking.send(new ModNetworking.SatelliteActionPayload(pos, ModNetworking.SAT_SCAN, x, z, scale));
	}

	/** Clicked point on the image, otherwise the coordinates typed into the X/Z boxes. */
	private int @Nullable [] designationTarget() {
		if (selectedX != null && selectedZ != null) {
			return new int[] {selectedX, selectedZ};
		}
		Integer x = parse(xBox);
		Integer z = parse(zBox);
		return x == null || z == null ? null : new int[] {x, z};
	}

	private static boolean hasMemory() {
		var player = Minecraft.getInstance().player;
		if (player == null) {
			return false;
		}
		if (player.getOffhandItem().is(de.militarymod.item.ModItems.TARGET_MEMORY)) {
			return true;
		}
		for (var stack : player.getInventory().getNonEquipmentItems()) {
			if (stack.is(de.militarymod.item.ModItems.TARGET_MEMORY)) {
				return true;
			}
		}
		return false;
	}

	private void designate() {
		int[] t = designationTarget();
		if (t == null) {
			return;
		}
		if (!hasMemory()) {
			showStatus(Component.translatable("message.militarymod.satellite_no_designator"), 0xFFFF6060);
			return;
		}
		ClientPlayNetworking.send(new ModNetworking.SatelliteActionPayload(pos, ModNetworking.SAT_DESIGNATE, t[0], t[1], 0));
	}

	/** World block under a screen position, or null outside the image. */
	private int @Nullable [] worldAt(double mx, double my) {
		if (lastImage == null) {
			return null;
		}
		int size = imageSize();
		double fx = (mx - imageLeft()) / size;
		double fz = (my - imageTop()) / size;
		if (fx < 0 || fx >= 1 || fz < 0 || fz >= 1) {
			return null;
		}
		double span = SatelliteScanner.SIZE * lastImage.scale();
		int x = (int) Math.floor(lastImage.x() - span / 2 + fx * span);
		int z = (int) Math.floor(lastImage.z() - span / 2 + fz * span);
		return new int[] {x, z};
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		int[] w = worldAt(event.x(), event.y());
		if (w != null) {
			// any mouse button picks the target; next to a tower marker it is the tower
			ModNetworking.RadarContact tower = ContactStyle.towerAt(lastImage, event.x(), event.y(), imageLeft(), imageTop(), imageSize());
			selectedX = tower == null ? w[0] : (int) Math.floor(lastImage.x() + tower.dx());
			selectedZ = tower == null ? w[1] : (int) Math.floor(lastImage.z() + tower.dz());
			selectedTower = tower == null ? null : ContactStyle.name(tower);
			Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.6F));
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	// ------------------------------------------------------------------ drawing

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		int size = imageSize();
		int left = imageLeft();
		int top = imageTop();
		int l = left + size + 12;
		g.fill(left - 4, top - 18, l + PANEL_W + 4, Math.max(top + size, doneTop() + 20) + 4, 0xE0081018);
		g.fill(left - 1, top - 1, left + size + 1, top + size + 1, 0xFF40B0E0);
		g.fill(left, top, left + size, top + size, 0xFF000000);
		g.text(this.font, Component.translatable("screen.militarymod.satellite.title", satellites), left, top - 14, 0xFF70D0FF, false);

		ModNetworking.SatelliteImagePayload img = lastImage;
		ModNetworking.RadarContact hoveredMarker = null;
		if (img != null && texture != null) {
			g.blit(IMAGE, left, top, left + size, top + size, 0.0F, 1.0F, 0.0F, 1.0F);
			double span = SatelliteScanner.SIZE * img.scale();
			for (ModNetworking.RadarContact c : ContactStyle.layered(img.markers())) {
				int px = left + (int) Math.round((c.dx() / span + 0.5) * size);
				int pz = top + (int) Math.round((c.dz() / span + 0.5) * size);
				if (px < left || px >= left + size || pz < top || pz >= top + size) {
					continue;
				}
				int color = ContactStyle.color(c.type());
				if (ContactStyle.isTower(c.type())) {
					ContactStyle.towerIcon(g, px, pz, color);
				} else {
					g.fill(px - 2, pz - 2, px + 3, pz + 3, 0xFF000000);
					g.fill(px - 1, pz - 1, px + 2, pz + 2, color);
				}
				if (Math.abs(mouseX - px) <= 3 && Math.abs(mouseY - pz) <= 3) {
					hoveredMarker = c;
				}
			}
			// grid every 64 blocks for orientation
			int gridStep = 64;
			double x0 = img.x() - span / 2;
			double z0 = img.z() - span / 2;
			for (int gx = (int) Math.ceil(x0 / gridStep) * gridStep; gx < x0 + span; gx += gridStep) {
				int px = left + (int) Math.round((gx - x0) / span * size);
				g.fill(px, top, px + 1, top + size, 0x3040B0E0);
			}
			for (int gz = (int) Math.ceil(z0 / gridStep) * gridStep; gz < z0 + span; gz += gridStep) {
				int pz = top + (int) Math.round((gz - z0) / span * size);
				g.fill(left, pz, left + size, pz + 1, 0x3040B0E0);
			}
			if (selectedX != null && selectedZ != null) {
				int px = left + (int) Math.round((selectedX + 0.5 - x0) / span * size);
				int pz = top + (int) Math.round((selectedZ + 0.5 - z0) / span * size);
				g.fill(px - 6, pz, px + 7, pz + 1, 0xFFFF3030);
				g.fill(px, pz - 6, px + 1, pz + 7, 0xFFFF3030);
				g.fill(px - 3, pz - 3, px + 4, pz - 2, 0xFFFF3030);
				g.fill(px - 3, pz + 3, px + 4, pz + 4, 0xFFFF3030);
			}
			g.text(this.font, Component.translatable("screen.militarymod.satellite.center", img.x(), img.z(), (int) span), left + 3, top + size - 11, 0xFFFFFFFF, true);
		} else {
			g.centeredText(this.font, Component.translatable("screen.militarymod.satellite.no_image"), left + size / 2, top + size / 2 - 4, 0xFF70D0FF);
		}
		if (progress >= 0) {
			int barW = size - 40;
			int bx = left + 20;
			int by = top + size / 2 + 10;
			g.fill(bx - 1, by - 1, bx + barW + 1, by + 9, 0xFF40B0E0);
			g.fill(bx, by, bx + barW, by + 8, 0xFF000000);
			g.fill(bx, by, bx + barW * progress / 100, by + 8, 0xFF40B0E0);
			g.centeredText(this.font, Component.translatable("screen.militarymod.satellite.scanning", progress), left + size / 2, by - 12, 0xFFFFFFFF);
		}

		// panel
		g.text(this.font, Component.translatable("screen.militarymod.satellite.target_area"), l, top + ROW_LABEL, 0xFF70D0FF, false);
		g.text(this.font, "X", l + 2, top + ROW_X + 4, 0xFFFFFFFF, false);
		g.text(this.font, "Z", l + 2, top + ROW_Z + 4, 0xFFFFFFFF, false);
		scanButton.active = progress < 0 && parse(xBox) != null && parse(zBox) != null;
		int[] target = designationTarget();
		designateButton.active = target != null;
		Component sel;
		int selColor;
		if (selectedX != null) {
			sel = selectedTower == null ? Component.translatable("screen.militarymod.satellite.selected", selectedX, selectedZ)
				: Component.translatable("screen.militarymod.satellite.selected_tower", selectedTower, selectedX, selectedZ);
			selColor = 0xFFFF6060;
		} else if (target != null) {
			sel = Component.translatable("screen.militarymod.satellite.selected_fields", target[0], target[1]);
			selColor = 0xFFE0C060;
		} else {
			sel = Component.translatable("screen.militarymod.satellite.click_hint");
			selColor = 0xFF8090A0;
		}
		g.text(this.font, this.font.plainSubstrByWidth(sel.getString(), PANEL_W), l, top + ROW_TARGET, selColor, false);
		if (status != null && net.minecraft.util.Util.getMillis() < statusUntil) {
			int row = 0;
			for (var line : this.font.split(status, PANEL_W)) {
				if (row < 2) {
					g.text(this.font, line, l, top + ROW_STATUS + row * 10, statusColor, false);
				}
				row++;
			}
		}
		String hintKey = selectedX != null ? "screen.militarymod.satellite.designate_hint"
			: target != null ? "screen.militarymod.satellite.click_hint" : null;
		if (hintKey != null) {
			int row = 0;
			for (var line : this.font.split(Component.translatable(hintKey), PANEL_W)) {
				if (row < 2) {
					g.text(this.font, line, l, top + ROW_HINT + row * 10, 0xFF8090A0, false);
				}
				row++;
			}
		}
		super.extractRenderState(g, mouseX, mouseY, a);

		if (hoveredMarker != null) {
			g.setTooltipForNextFrame(Component.empty().append(ContactStyle.name(hoveredMarker)).append(" (Y " + hoveredMarker.y() + ")"), mouseX, mouseY);
		} else {
			int[] w = worldAt(mouseX, mouseY);
			if (w != null) {
				g.setTooltipForNextFrame(Component.literal("X " + w[0] + "  Z " + w[1]), mouseX, mouseY);
			}
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
