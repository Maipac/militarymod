package de.militarymod.client;

import de.militarymod.block.CommandCenterBlock;
import de.militarymod.missile.MissileType;
import de.militarymod.network.ModNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Console of the missile command center: enter target coordinates and launch. */
public class CommandCenterScreen extends Screen {
	private static final int W = 280;

	private int panelHeight() {
		return 196 + (strategicRow() ? 26 : 0) + (status.asat() > 0 ? 52 : 0);
	}

	/** Whether the ICBM / satellite launch button takes a row. */
	private boolean strategicRow() {
		return status.icbm() > 0 || status.satellites() > 0;
	}

	/** Satellites an anti-satellite rocket may go after: everyone's but the own team's. */
	private java.util.List<ModNetworking.SpaceTrack> asatTargets() {
		java.util.List<ModNetworking.SpaceTrack> out = new java.util.ArrayList<>();
		for (ModNetworking.SpaceTrack t : status.tracks()) {
			if (!(t.usable() && t.team() != de.militarymod.missile.Satellite.NO_TEAM)) {
				out.add(t);
			}
		}
		return out;
	}

	private final ModNetworking.OpenConsolePayload status;
	private EditBox xBox;
	private EditBox zBox;
	private Button fireOne;
	private Button salvo;
	private Button nuke;
	private boolean nukeArmed;
	private Button asatChoice;
	private Button asatFire;
	private int asatIndex;

	public CommandCenterScreen(ModNetworking.OpenConsolePayload status) {
		super(Component.translatable("screen.militarymod.console"));
		this.status = status;
	}

	private int left() {
		return (this.width - W) / 2;
	}

	private int top() {
		return (this.height - panelHeight()) / 2;
	}

	@Override
	protected void init() {
		int l = left();
		int t = top();
		xBox = new EditBox(this.font, l + 40, t + 76, 90, 18, Component.literal("X"));
		xBox.setMaxLength(9);
		xBox.setValue(String.valueOf(status.targetX()));
		zBox = new EditBox(this.font, l + 170, t + 76, 90, 18, Component.literal("Z"));
		zBox.setMaxLength(9);
		zBox.setValue(String.valueOf(status.targetZ()));
		this.addRenderableWidget(xBox);
		this.addRenderableWidget(zBox);

		this.addRenderableWidget(Button.builder(Component.translatable("screen.militarymod.console.save"), b -> send(CommandCenterBlock.ACTION_SAVE, false))
			.bounds(l + 20, t + 132, 116, 20).build());
		this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> this.onClose())
			.bounds(l + 144, t + 132, 116, 20).build());
		fireOne = this.addRenderableWidget(Button.builder(Component.translatable("screen.militarymod.console.fire_one"), b -> send(CommandCenterBlock.ACTION_FIRE_ONE, true))
			.bounds(l + 20, t + 158, 116, 20).build());
		salvo = this.addRenderableWidget(Button.builder(Component.translatable("screen.militarymod.console.salvo"), b -> send(CommandCenterBlock.ACTION_SALVO, true))
			.bounds(l + 144, t + 158, 116, 20).build());
		boolean loaded = status.cruise() + status.ballistic() > 0;
		fireOne.active = loaded;
		salvo.active = loaded;
		if (status.icbm() > 0) {
			nuke = this.addRenderableWidget(Button.builder(Component.translatable("screen.militarymod.console.icbm"), b -> {
				if (!nukeArmed) {
					nukeArmed = true;
					b.setMessage(Component.translatable("screen.militarymod.console.icbm_confirm").withStyle(net.minecraft.ChatFormatting.RED, net.minecraft.ChatFormatting.BOLD));
				} else {
					send(CommandCenterBlock.ACTION_ICBM, true);
				}
			}).bounds(l + 20, t + 184, 240, 20).build());
		} else if (status.satellites() > 0) {
			this.addRenderableWidget(Button.builder(Component.translatable("screen.militarymod.console.satellite"), b -> send(CommandCenterBlock.ACTION_ICBM, true))
				.bounds(l + 20, t + 184, 240, 20).build());
		}
		if (status.asat() > 0) {
			int y = t + (strategicRow() ? 210 : 184);
			asatChoice = this.addRenderableWidget(Button.builder(Component.empty(), b -> {
				int n = asatTargets().size();
				asatIndex = n == 0 ? 0 : (asatIndex + 1) % n;
			}).bounds(l + 20, y, 240, 20).build());
			asatFire = this.addRenderableWidget(Button.builder(Component.translatable("screen.militarymod.console.asat"), b -> {
				java.util.List<ModNetworking.SpaceTrack> targets = asatTargets();
				if (!targets.isEmpty()) {
					ClientPlayNetworking.send(new ModNetworking.ConsoleActionPayload(status.pos(), status.vehicleId(), targets.get(asatIndex % targets.size()).id(), 0, CommandCenterBlock.ACTION_ASAT));
					this.onClose();
				}
			}).bounds(l + 20, y + 26, 240, 20).build());
		}
		this.setInitialFocus(xBox);
	}

	private Integer parse(EditBox box) {
		try {
			return Integer.parseInt(box.getValue().trim());
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private void send(int action, boolean close) {
		Integer x = parse(xBox);
		Integer z = parse(zBox);
		if (x == null || z == null) {
			return;
		}
		ClientPlayNetworking.send(new ModNetworking.ConsoleActionPayload(status.pos(), status.vehicleId(), x, z, action));
		if (close) {
			this.onClose();
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		int l = left();
		int t = top();
		int H = panelHeight();
		int frame = status.icbm() > 0 ? 0xFFE04030 : status.satellites() > 0 || status.asat() > 0 ? 0xFF40B0E0 : 0xFF40C040;
		graphics.fill(l, t, l + W, t + H, 0xE0101810);
		graphics.fill(l, t, l + W, t + 1, frame);
		graphics.fill(l, t + H - 1, l + W, t + H, frame);
		graphics.fill(l, t, l + 1, t + H, frame);
		graphics.fill(l + W - 1, t, l + W, t + H, frame);
		super.extractRenderState(graphics, mouseX, mouseY, a);

		Component title = switch (status.mode()) {
			case ModNetworking.MODE_ICBM_COMPLEX -> Component.translatable("screen.militarymod.console.icbm_title");
			case ModNetworking.MODE_SILO -> Component.translatable("screen.militarymod.console.silo_title");
			case ModNetworking.MODE_TRUCK -> Component.translatable("screen.militarymod.console.truck_title");
			case ModNetworking.MODE_SUBMARINE -> Component.translatable("screen.militarymod.console.sub_title");
			default -> this.title;
		};
		graphics.centeredText(this.font, title, l + W / 2, t + 8, status.icbm() > 0 ? 0xFFFF6050 : status.satellites() > 0 || status.asat() > 0 ? 0xFF70D0FF : 0xFF60FF60);
		graphics.text(this.font, Component.translatable("screen.militarymod.console.position", status.pos().getX(), status.pos().getY(), status.pos().getZ()), l + 12, t + 24, 0xFFB0D0B0, false);
		Component padsLine = switch (status.mode()) {
			case ModNetworking.MODE_ICBM_COMPLEX -> Component.translatable("screen.militarymod.console.complex");
			case ModNetworking.MODE_SILO -> Component.translatable("screen.militarymod.console.silo");
			case ModNetworking.MODE_TRUCK -> Component.translatable("screen.militarymod.console.truck");
			case ModNetworking.MODE_SUBMARINE -> Component.translatable("screen.militarymod.console.sub");
			default -> Component.translatable("screen.militarymod.console.pads", status.pads(), CommandCenterBlock.RADIUS);
		};
		graphics.text(this.font, padsLine, l + 12, t + 36, 0xFFB0D0B0, false);
		Component loadedLine = status.stations() > 0
			? Component.translatable("screen.militarymod.console.loaded_station")
			: status.weaponSatellites() > 0
			? Component.translatable("screen.militarymod.console.loaded_weapon_satellite")
			: status.satellites() > 0
			? Component.translatable("screen.militarymod.console.loaded_satellite")
			: status.asat() > 0
			? Component.translatable("screen.militarymod.console.loaded_asat")
			: status.icbm() > 0
			? Component.translatable("screen.militarymod.console.loaded_icbm", status.cruise(), status.ballistic(), status.icbm())
			: Component.translatable("screen.militarymod.console.loaded", status.cruise(), status.ballistic());
		graphics.text(this.font, loadedLine, l + 12, t + 48, status.cruise() + status.ballistic() + status.icbm() + status.satellites() + status.asat() > 0 ? 0xFFFFD060 : 0xFFFF6060, false);
		graphics.text(this.font, Component.translatable("screen.militarymod.console.target"), l + 12, t + 64, 0xFF60FF60, false);
		graphics.text(this.font, "X", l + 28, t + 81, 0xFFFFFFFF, false);
		graphics.text(this.font, "Z", l + 158, t + 81, 0xFFFFFFFF, false);

		Integer x = parse(xBox);
		Integer z = parse(zBox);
		Component info;
		int color = 0xFFB0D0B0;
		if (x == null || z == null) {
			info = Component.translatable("screen.militarymod.console.invalid");
			color = 0xFFFF6060;
		} else {
			double dist = Math.sqrt(Math.pow(x + 0.5 - (status.pos().getX() + 0.5), 2) + Math.pow(z + 0.5 - (status.pos().getZ() + 0.5), 2));
			MissileType best = status.icbm() > 0 ? MissileType.ICBM : status.ballistic() > 0 ? MissileType.BALLISTIC : MissileType.CRUISE;
			boolean inRange = (status.cruise() > 0 && dist >= MissileType.CRUISE.minRange && dist <= MissileType.CRUISE.maxRange)
				|| (status.ballistic() > 0 && dist >= MissileType.BALLISTIC.minRange && dist <= MissileType.BALLISTIC.maxRange)
				|| (status.icbm() > 0 && dist >= MissileType.ICBM.minRange && dist <= MissileType.ICBM.maxRange);
			int seconds = best.flightSeconds(dist) + (best == MissileType.ICBM ? de.militarymod.block.StrategicLauncherBlock.COUNTDOWN / 20 : 0);
			info = Component.translatable("screen.militarymod.console.distance", (int) dist, seconds);
			if (status.cruise() + status.ballistic() + status.icbm() > 0 && !inRange) {
				info = Component.translatable("screen.militarymod.console.out_of_range", (int) dist);
				color = 0xFFFF6060;
			}
		}
		if (status.satellites() > 0 && status.icbm() + status.cruise() + status.ballistic() == 0) {
			info = Component.translatable("screen.militarymod.console.satellite_info");
			color = 0xFF70D0FF;
		} else if (status.asat() > 0 && status.icbm() + status.cruise() + status.ballistic() == 0) {
			info = Component.translatable("screen.militarymod.console.asat_info");
			color = 0xFF70D0FF;
		}
		if (asatChoice != null) {
			java.util.List<ModNetworking.SpaceTrack> targets = asatTargets();
			asatFire.active = !targets.isEmpty();
			if (targets.isEmpty()) {
				asatChoice.setMessage(Component.translatable("screen.militarymod.console.asat_none"));
				asatChoice.active = false;
			} else {
				ModNetworking.SpaceTrack chosen = targets.get(asatIndex % targets.size());
				asatChoice.setMessage(Component.translatable("screen.militarymod.console.asat_target", "SAT-" + chosen.id(),
					de.militarymod.missile.Satellite.Kind.byId(chosen.kind()).displayName(), de.militarymod.missile.Satellite.teamName(chosen.team())));
			}
		}
		graphics.text(this.font, info, l + 12, t + 104, color, false);
		graphics.text(this.font, Component.translatable("screen.militarymod.console.hint"), l + 12, t + 116, 0xFF708070, false);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
