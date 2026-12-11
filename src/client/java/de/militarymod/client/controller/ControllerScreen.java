package de.militarymod.client.controller;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * Calibration of the USB radio: the wizard assigns the axes by watching which one moves, the overview shows live
 * bars to test them and lets the pilot invert a channel, redo it or change dead zone, expo and rate.
 */
public class ControllerScreen extends Screen {
	private static final int W = 340;
	private static final int H = 232;
	private static final int ROW = 19;

	private Calibration working;
	private CalibrationWizard wizard;
	private int left;
	private int top;
	private Button next;
	private Button skip;
	private Button otherDevice;
	private Button centerButton;
	private long centerSetAt;
	/** The wizard was started because the saved calibration does not fit the way the radio is read now. */
	private boolean wizardOffered;
	private final Map<Channel, Button> invertButtons = new EnumMap<>(Channel.class);

	public ControllerScreen() {
		super(Component.translatable("screen.militarymod.controller.title"));
	}

	private void startWizard(Channel only) {
		wizard = only == null ? new CalibrationWizard(working) : new CalibrationWizard(working, only);
		rebuildWidgets();
	}

	/** The new calibration is used and saved right away. */
	private void commit() {
		ControllerInput.apply(working);
	}

	@Override
	protected void init() {
		left = (this.width - W) / 2;
		top = (this.height - H) / 2;
		invertButtons.clear();
		next = null;
		skip = null;
		centerButton = null;
		if (working == null) {
			working = ControllerInput.calibration().copy();
			if (!ControllerInput.calibrated()) {
				wizard = new CalibrationWizard(working);
			}
		}
		otherDevice = this.addRenderableWidget(Button.builder(Component.translatable("screen.militarymod.controller.other_device"), b -> {
			ControllerInput.nextDevice();
			working.device = ControllerInput.deviceName();
		}).bounds(left + W - 8 - 100, top + 17, 100, 14).build());
		if (wizard != null) {
			int w = (W - 16 - 8) / 3;
			next = this.addRenderableWidget(Button.builder(Component.translatable("screen.militarymod.controller.next"), b -> advance())
				.bounds(left + 8, top + H - 26, w, 20).build());
			skip = this.addRenderableWidget(Button.builder(Component.translatable("screen.militarymod.controller.skip"), b -> {
				if (wizard.skip()) {
					afterStep();
				}
			}).bounds(left + 8 + w + 4, top + H - 26, w, 20).build());
			this.addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> cancelWizard())
				.bounds(left + 8 + 2 * (w + 4), top + H - 26, w, 20).build());
			return;
		}
		for (Channel c : Channel.values()) {
			int y = rowY(c);
			if (!c.isSwitch()) {
				invertButtons.put(c, this.addRenderableWidget(Button.builder(invertLabel(c), b -> {
					Calibration.Axis a = working.axis(c);
					a.invert = !a.invert;
					b.setMessage(invertLabel(c));
					commit();
				}).bounds(left + 236, y - 3, 52, 14).build()));
			}
			this.addRenderableWidget(Button.builder(Component.translatable("screen.militarymod.controller.redo"), b -> startWizard(c))
				.bounds(left + 292, y - 3, 40, 14).build());
		}
		int w3 = (W - 16 - 8) / 3;
		int y = top + 44 + Channel.values().length * ROW + 4;
		this.addRenderableWidget(cycle("dead", w3, left + 8, y, Calibration.DEADZONES, () -> working.deadzone, v -> working.deadzone = v));
		this.addRenderableWidget(cycle("expo", w3, left + 8 + w3 + 4, y, Calibration.EXPOS, () -> working.expo, v -> working.expo = v));
		this.addRenderableWidget(cycle("rate", w3, left + 8 + 2 * (w3 + 4), y, Calibration.SENSITIVITIES, () -> working.sensitivity, v -> working.sensitivity = v));
		centerButton = this.addRenderableWidget(Button.builder(Component.translatable("screen.militarymod.controller.set_center"), b -> {
			// the sticks rest where they are: that is their middle
			ControllerInput.captureCenter(working);
			centerSetAt = System.currentTimeMillis();
			commit();
		}).bounds(left + 8, top + H - 26, w3, 20).build());
		this.addRenderableWidget(Button.builder(Component.translatable("screen.militarymod.controller.recalibrate"), b -> startWizard(null))
			.bounds(left + 8 + w3 + 4, top + H - 26, w3, 20).build());
		this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> this.onClose())
			.bounds(left + 8 + 2 * (w3 + 4), top + H - 26, w3, 20).build());
	}

	private Component invertLabel(Channel c) {
		return Component.translatable(working.axis(c).invert ? "screen.militarymod.controller.inverted" : "screen.militarymod.controller.normal");
	}

	private interface FloatGetter {
		float get();
	}

	private interface FloatSetter {
		void set(float v);
	}

	/** A button that steps through a list of values. */
	private Button cycle(String key, int width, int x, int y, float[] values, FloatGetter get, FloatSetter set) {
		return Button.builder(cycleLabel(key, get.get()), b -> {
			int index = 0;
			for (int i = 0; i < values.length; i++) {
				if (Math.abs(values[i] - get.get()) < Math.abs(values[index] - get.get())) {
					index = i;
				}
			}
			set.set(values[(index + 1) % values.length]);
			b.setMessage(cycleLabel(key, get.get()));
			commit();
		}).bounds(x, y, width, 20).build();
	}

	private static Component cycleLabel(String key, float v) {
		return Component.translatable("screen.militarymod.controller." + key, Math.round(v * 100.0F));
	}

	private int rowY(Channel c) {
		return top + 44 + c.ordinal() * ROW;
	}

	private void advance() {
		if (wizard != null && wizard.advance()) {
			afterStep();
		}
	}

	private void afterStep() {
		if (wizard.finished()) {
			working = wizard.result();
			working.device = ControllerInput.deviceName();
			commit();
			wizard = null;
			rebuildWidgets();
		}
	}

	private void cancelWizard() {
		wizard = null;
		working = ControllerInput.calibration().copy();
		if (ControllerInput.calibrated()) {
			rebuildWidgets();
		} else {
			this.onClose();
		}
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (wizard != null && (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN
			|| event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_SPACE)) {
			advance();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void onClose() {
		if (wizard != null && ControllerInput.calibrated()) {
			// leave the wizard first, then the screen
			cancelWizard();
			return;
		}
		super.onClose();
	}

	@Override
	public void tick() {
		boolean connected = ControllerInput.status() == ControllerInput.Status.NOT_CALIBRATED || ControllerInput.status() == ControllerInput.Status.ACTIVE;
		if (wizard == null && !wizardOffered && ControllerInput.status() == ControllerInput.Status.NOT_CALIBRATED) {
			wizardOffered = true;
			startWizard(null);
		}
		if (wizard != null && connected) {
			wizard.tick(ControllerInput.raw());
		}
		if (next != null) {
			next.active = connected && wizard != null && wizard.canAdvance();
		}
		if (skip != null) {
			skip.visible = wizard != null && wizard.canSkip();
		}
		otherDevice.visible = ControllerInput.deviceCount() > 1;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	// ------------------------------------------------------------------ drawing

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		g.fill(left - 4, top - 4, left + W + 4, top + H + 4, 0xE0101418);
		g.fill(left - 4, top - 4, left + W + 4, top - 3, 0xFF3A5A40);
		g.fill(left - 4, top + H + 3, left + W + 4, top + H + 4, 0xFF3A5A40);
		g.centeredText(this.font, this.title, left + W / 2, top + 4, 0xFFFFFFFF);

		ControllerInput.Status status = ControllerInput.status();
		Component deviceLine;
		int deviceColor = 0xFFB0D0B0;
		switch (status) {
			case UNAVAILABLE -> {
				deviceLine = Component.translatable("screen.militarymod.controller.unavailable", String.valueOf(ControllerInput.error()));
				deviceColor = 0xFFFF6060;
			}
			case NO_DEVICE -> {
				deviceLine = Component.translatable("screen.militarymod.controller.no_device");
				deviceColor = 0xFFFFB040;
			}
			default -> deviceLine = Component.translatable("screen.militarymod.controller.device",
				ControllerInput.deviceName() + ("hid".equals(ControllerInput.source()) ? " [HID]" : ""), ControllerInput.raw().length);
		}
		int deviceWidth = ControllerInput.deviceCount() > 1 ? W - 124 : W - 16;
		g.text(this.font, this.font.plainSubstrByWidth(deviceLine.getString(), deviceWidth), left + 8, top + 20, deviceColor, false);

		if (wizard != null) {
			drawWizard(g, status);
		} else {
			drawOverview(g, status);
		}
		super.extractRenderState(g, mouseX, mouseY, a);
	}

	private void drawWizard(GuiGraphicsExtractor g, ControllerInput.Status status) {
		float[] raw = ControllerInput.raw();
		int candidate = wizard.candidate();
		g.text(this.font, Component.translatable("screen.militarymod.controller.raw"), left + 8, top + 34, 0xFF80A080, false);
		for (int i = 0; i < Math.min(raw.length, 8); i++) {
			int y = top + 46 + i * 13;
			boolean taken = wizard.result().axisTaken(i, wizard.channel());
			int color = i == candidate ? 0xFFFFD040 : taken ? 0xFF506050 : 0xFF60C070;
			g.text(this.font, "A" + i, left + 8, y, color, false);
			bar(g, left + 28, y + 1, 86, 8, raw[i], color);
			Channel used = wizard.result().channelOf(i);
			if (used != null) {
				g.text(this.font, Component.translatable("screen.militarymod.controller.short." + used.id), left + 118, y, 0xFF708070, false);
			}
		}
		int x = left + 168;
		int width = W - 176;
		int y = top + 34;
		g.text(this.font, Component.translatable("screen.militarymod.controller.step", wizard.stepNumber(), wizard.stepCount()), x, y, 0xFF80A080, false);
		y += 12;
		Channel c = wizard.channel();
		String key = c == null ? "screen.militarymod.controller.center" : "screen.militarymod.controller.step." + c.id;
		g.text(this.font, Component.translatable(key + ".title"), x, y, 0xFFFFFFFF, false);
		y += 12;
		for (FormattedCharSequence line : this.font.split(Component.translatable(key), width)) {
			g.text(this.font, line, x, y, 0xFFC0D0C0, false);
			y += 10;
		}
		y += 6;
		if (c == null) {
			return;
		}
		if (status == ControllerInput.Status.NO_DEVICE || status == ControllerInput.Status.UNAVAILABLE) {
			return;
		}
		Component hint;
		int color;
		if (candidate < 0) {
			hint = Component.translatable("screen.militarymod.controller.nothing");
			color = 0xFFFFB040;
		} else if (!wizard.canAdvance()) {
			hint = Component.translatable("screen.militarymod.controller.more", candidate, Math.round(wizard.candidateRange() * 50.0F));
			color = 0xFFFFB040;
		} else {
			hint = Component.translatable("screen.militarymod.controller.detected", candidate, Math.round(wizard.candidateRange() * 50.0F));
			color = 0xFF60FF60;
		}
		for (FormattedCharSequence line : this.font.split(hint, width)) {
			g.text(this.font, line, x, y, color, false);
			y += 10;
		}
	}

	private void drawOverview(GuiGraphicsExtractor g, ControllerInput.Status status) {
		float[] raw = ControllerInput.raw();
		g.text(this.font, Component.translatable("screen.militarymod.controller.test_title"), left + 8, top + 34, 0xFF80A080, false);
		for (Channel c : Channel.values()) {
			int y = rowY(c);
			Calibration.Axis axis = working.axis(c);
			boolean on = axis.assigned();
			g.text(this.font, Component.translatable("screen.militarymod.controller.channel." + c.id), left + 8, y, on ? 0xFFE0F0E0 : 0xFF808080, false);
			g.text(this.font, on ? Component.translatable("screen.militarymod.controller.axis", axis.index) : Component.translatable("screen.militarymod.controller.unassigned"),
				left + 108, y, on ? 0xFFB0D0B0 : 0xFF808080, false);
			float v = !on ? 0.0F : c.isSwitch() ? axis.position(raw) * 2.0F - 1.0F : axis.scale(raw);
			bar(g, left + 142, y + 1, 88, 8, v, on ? 0xFF60E070 : 0xFF404040);
			Button invert = invertButtons.get(c);
			if (invert != null) {
				invert.active = on;
			}
		}
		if (centerButton != null) {
			boolean justSet = System.currentTimeMillis() - centerSetAt < 1500L;
			centerButton.setMessage(Component.translatable(justSet ? "screen.militarymod.controller.center_set" : "screen.militarymod.controller.set_center"));
		}
		int hintY = top + 44 + Channel.values().length * ROW + 28;
		int lines = 0;
		for (FormattedCharSequence line : this.font.split(Component.translatable("screen.militarymod.controller.test_hint"), W - 16)) {
			if (lines++ >= 2) {
				break;
			}
			g.text(this.font, line, left + 8, hintY, 0xFF90A890, false);
			hintY += 10;
		}
	}

	/** A bar that grows from the middle to the left or right. */
	private static void bar(GuiGraphicsExtractor g, int x, int y, int w, int h, float value, int color) {
		g.fill(x, y, x + w, y + h, 0xFF202820);
		int mid = x + w / 2;
		int end = mid + Math.round(Math.max(-1.0F, Math.min(1.0F, value)) * (w / 2.0F));
		g.fill(Math.min(mid, end), y, Math.max(mid, end) + 1, y + h, color);
		g.fill(mid, y - 1, mid + 1, y + h + 1, 0xFFC0C0C0);
	}
}
