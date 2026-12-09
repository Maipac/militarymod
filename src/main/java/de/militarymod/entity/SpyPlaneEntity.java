package de.militarymod.entity;

import de.militarymod.ModComponents;
import de.militarymod.block.RadarStationBlockEntity;
import de.militarymod.block.SamSiteBlockEntity;
import de.militarymod.item.ModItems;
import de.militarymod.item.TargetDesignatorItem;
import de.militarymod.missile.Emitters;
import de.militarymod.network.ModNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * High-altitude reconnaissance aircraft in the spirit of the U-2: long glider wings, one engine, no weapons. It is
 * slow to turn but flies high and quietly, and because of its small radar signature ({@link Stealth#SPY_PLANE}) SAM
 * sites and radar stations only pick it up from a quarter of their range. Its own radar reaches {@link #RADAR_RANGE}
 * blocks, down to the ground, and the pilot can copy any contact, SAM site or ground point onto the target designator.
 */
public class SpyPlaneEntity extends FighterJetEntity {
	/** Radius of the search radar. */
	public static final int RADAR_RANGE = 448;
	/** The radar warning receiver hears SAM sites and radars this far out. */
	public static final int EMITTER_RANGE = 640;
	public static final int MAX_CONTACTS = 200;
	/** The radar looks this far below the plane. */
	public static final int RADAR_DEPTH = 420;

	private int radarTimer;

	public SpyPlaneEntity(EntityType<? extends SpyPlaneEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return FighterJetEntity.createAttributes()
			.add(Attributes.MAX_HEALTH, 60.0)
			.add(Attributes.ARMOR, 2.0)
			.add(Attributes.CAMERA_DISTANCE, 16.0);
	}

	// ------------------------------------------------------------------ flight characteristics

	@Override
	protected double maxSpeed() {
		return 1.5;
	}

	@Override
	protected double takeoffSpeed() {
		return 0.6;
	}

	@Override
	public double stallSpeed() {
		return 0.38;
	}

	@Override
	protected float agility() {
		return 0.65F;
	}

	@Override
	protected float maxPitch() {
		return 42.0F;
	}

	@Override
	protected boolean leavesContrails() {
		return false;
	}

	@Override
	public float engineLoudness() {
		return 0.45F;
	}

	// ------------------------------------------------------------------ stores: none

	@Override
	protected boolean loadStores(Player player, ItemStack held) {
		if (held.is(ModItems.ROCKET) || held.is(ModItems.AIRCRAFT_BOMB) || held.is(ModItems.CRUISE_MISSILE)) {
			if (!this.level().isClientSide()) {
				player.sendOverlayMessage(Component.translatable("message.militarymod.spy_unarmed").withStyle(ChatFormatting.RED));
			}
			return true;
		}
		return false;
	}

	@Override
	protected void packUp(Player player, ServerLevel level) {
		give(player, level, new ItemStack(ModItems.SPY_PLANE));
	}

	// ------------------------------------------------------------------ controls (server)

	@Override
	public void control(Player pilot, int action) {
		// no weapons, no flares: the only thing the client reports is a crash
		if (action == ModNetworking.JET_CRASH) {
			super.control(pilot, action);
		}
	}

	/**
	 * The pilot copies a marked target onto the target designator in the inventory, like the satellite terminal does.
	 * {@code entityId} is the marked contact (-1 for a point); {@code point} its last known position (y may be NaN).
	 */
	public void designate(ServerPlayer pilot, int entityId, Vec3 point) {
		if (!(this.level() instanceof ServerLevel level) || pilot != this.getControllingPassenger()) {
			return;
		}
		Entity e = entityId >= 0 ? level.getEntity(entityId) : null;
		Vec3 aim = point;
		boolean flying = false;
		if (e != null && e.isAlive() && e != this && e.getRootVehicle() != this) {
			aim = e.position();
			flying = SamSiteBlockEntity.isAircraft(e);
		}
		if (!Double.isFinite(aim.x) || !Double.isFinite(aim.z) || !level.getWorldBorder().isWithinBounds(aim.x, aim.z)) {
			return;
		}
		int x = Mth.floor(aim.x);
		int z = Mth.floor(aim.z);
		int y;
		if (flying || !Double.isFinite(aim.y)) {
			y = level.hasChunk(x >> 4, z >> 4) ? level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) : level.getSeaLevel();
		} else {
			y = Mth.floor(aim.y);
		}
		ItemStack designator = TargetDesignatorItem.find(pilot);
		if (designator == null) {
			pilot.sendOverlayMessage(Component.translatable("message.militarymod.spy_no_designator").withStyle(ChatFormatting.RED));
			return;
		}
		designator.set(ModComponents.TARGET, new BlockPos(x, y, z));
		pilot.getInventory().setChanged();
		int dist = (int) Math.sqrt(Mth.square(x + 0.5 - this.getX()) + Mth.square(z + 0.5 - this.getZ()));
		pilot.sendOverlayMessage(Component.translatable("message.militarymod.spy_designated", x, y, z, dist).withStyle(ChatFormatting.GREEN));
		level.playSound(null, pilot.getX(), pilot.getY(), pilot.getZ(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.8F, 1.8F);
	}

	// ------------------------------------------------------------------ ticking

	@Override
	public void tick() {
		super.tick();
		if (this.level() instanceof ServerLevel level && this.getControllingPassenger() instanceof ServerPlayer pilot && ++radarTimer >= 10) {
			radarTimer = 0;
			Vec3 c = this.position();
			ServerPlayNetworking.send(pilot, new ModNetworking.StrikeRadarPayload(this.getId(), c.x, c.y, c.z,
				RadarStationBlockEntity.scanTracks(level, c, this, RADAR_RANGE, MAX_CONTACTS, RADAR_DEPTH), Emitters.around(level, c, EMITTER_RANGE)));
		}
	}
}
