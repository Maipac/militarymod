package de.militarymod.entity;

import de.militarymod.block.RadarStationBlockEntity;
import de.militarymod.network.ModNetworking;
import de.militarymod.item.ModItems;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Radar and command vehicle: a truck with a folding radar mast. Once it stands still the mast goes up and the radar
 * works like a radar station: right click opens the radar screen (everything within
 * {@link RadarStationBlockEntity#RANGE} blocks) and an alarm warns the crew of incoming long-range missiles.
 */
public class CommandVehicleEntity extends ConvoyVehicleEntity {
	public static final int SEATS = 2;
	/** Ticks the mast needs to go up; {@code mode()} counts from 0 (stowed) to this. */
	public static final int DEPLOY_TICKS = 30;
	private static final Vec3[] SEAT = {new Vec3(0.4, 1.35, 1.9), new Vec3(-0.4, 1.35, 1.9)};

	private boolean alarm;

	public CommandVehicleEntity(EntityType<? extends CommandVehicleEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return attributes(130.0, 5.0, 0.27, 1.1);
	}

	@Override
	public Item packItem() {
		return ModItems.COMMAND_VEHICLE;
	}

	@Override
	public String key() {
		return "command_vehicle";
	}

	@Override
	public int seatCount() {
		return SEATS;
	}

	@Override
	public Vec3 seatOffset(int seat) {
		return SEAT[seat];
	}

	@Override
	protected Vec3 exhaustOffset() {
		return new Vec3(0.9, 1.0, 1.2);
	}

	@Override
	protected float bulletFactor() {
		return 0.25F;
	}

	@Override
	public boolean usesSecondary(int seat) {
		return true;
	}

	/** The mast is up and the radar is working. */
	public boolean deployed() {
		return mode() >= DEPLOY_TICKS;
	}

	/** 0 = mast stowed, 1 = fully up. */
	public float mast() {
		return Math.min(1.0F, mode() / (float) DEPLOY_TICKS);
	}

	@Override
	public Component statusLine() {
		Component state = deployed() ? Component.translatable("hud.militarymod.convoy.command_up")
			: mode() > 0 ? Component.translatable("hud.militarymod.convoy.command_raising", (int) (mast() * 100.0F))
			: Component.translatable("hud.militarymod.convoy.command_down");
		return Component.translatable("hud.militarymod.convoy.command_vehicle", state, (int) this.getHealth(), (int) this.getMaxHealth());
	}

	// ------------------------------------------------------------------ radar

	@Override
	protected void onSecondary(ServerPlayer player, int seat) {
		if (!deployed()) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.convoy_mast_down").withStyle(ChatFormatting.RED));
			return;
		}
		sendRadar(player);
	}

	public void sendRadar(ServerPlayer player) {
		if (deployed() && player.level() instanceof ServerLevel level) {
			ServerPlayNetworking.send(player, new ModNetworking.RadarDataPayload(this.blockPosition(),
				RadarStationBlockEntity.scanAround(level, this.position().add(0, 2.0, 0), this, player), this.getId(), Float.NaN, Float.NaN, 0.0F));
		}
	}

	@Override
	protected void serverTick(ServerLevel level) {
		int up = mode();
		if (standing()) {
			if (up < DEPLOY_TICKS) {
				setMode(up + 1);
				if (up == 0) {
					this.playSound(SoundEvents.PISTON_EXTEND, 0.8F, 0.6F);
				}
			}
		} else if (up > 0) {
			setMode(Math.max(0, up - 3));
		}
		if (!deployed()) {
			alarm = false;
			return;
		}
		if (level.getGameTime() % 20 == 0) {
			int r = RadarStationBlockEntity.RANGE;
			AABB box = new AABB(getX() - r, getY() - 96, getZ() - r, getX() + r, getY() + 640, getZ() + r);
			boolean threat = !level.getEntitiesOfClass(LongRangeMissile.class, box, Entity::isAlive).isEmpty();
			if (threat && (!alarm || level.getGameTime() % 40 == 0)) {
				level.playSound(null, this.blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.NEUTRAL, 2.0F, 0.5F);
				if (!alarm) {
					for (Entity crew : this.getPassengers()) {
						if (crew instanceof Player p) {
							p.sendOverlayMessage(Component.translatable("message.militarymod.radar_alert").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
						}
					}
				}
			}
			alarm = threat;
		}
	}
}
