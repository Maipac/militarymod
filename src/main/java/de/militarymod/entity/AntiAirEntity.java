package de.militarymod.entity;

import de.militarymod.block.SamSiteBlockEntity;
import de.militarymod.item.ModItems;
import de.militarymod.network.ModNetworking;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Mobile air defence: a tracked vehicle with a search radar and four SAM tubes. It follows the rules of the SAM site
 * ({@link AirTargeting}, the four modes of {@link SamSiteBlockEntity}) and fires on the move. Key X changes the mode.
 */
public class AntiAirEntity extends ConvoyVehicleEntity {
	public static final int CAPACITY = 8;
	public static final int SEARCH_RANGE = 140;
	public static final int ENGAGE_RANGE = 124;
	private static final int LOCK_TICKS = 30;
	private static final int RELOAD_TICKS = 50;

	private int lockTicks;
	private int cooldown;
	private int searchTimer;
	private int missileId = -1;

	public AntiAirEntity(EntityType<? extends AntiAirEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return attributes(150.0, 7.0, 0.22, 1.1);
	}

	@Override
	public Item packItem() {
		return ModItems.ANTI_AIR_VEHICLE;
	}

	@Override
	public String key() {
		return "anti_air";
	}

	@Override
	public int seatCount() {
		return 1;
	}

	@Override
	public Vec3 seatOffset(int seat) {
		return new Vec3(0.0, 1.05, 1.3);
	}

	@Override
	protected Vec3 exhaustOffset() {
		return new Vec3(0.8, 1.2, -1.9);
	}

	@Override
	public boolean usesMode() {
		return true;
	}

	@Override
	public Component statusLine() {
		return Component.translatable("hud.militarymod.convoy.anti_air", Component.translatable("message.militarymod.sam_mode." + mode()), ammo(), CAPACITY,
			(int) this.getHealth(), (int) this.getMaxHealth());
	}

	@Override
	protected @Nullable InteractionResult interactWithItem(Player player, ItemStack held) {
		return held.is(ModItems.SAM_MISSILE) ? load(player, held, CAPACITY) : null;
	}

	@Override
	protected void refund(Player player) {
		if (ammo() > 0) {
			give(player, new ItemStack(ModItems.SAM_MISSILE, ammo()));
			setAmmo(0);
		}
	}

	@Override
	protected void onMode(ServerPlayer player, int seat) {
		setMode((mode() + 1) % 4);
		setTargetId(-1);
		lockTicks = 0;
		player.sendOverlayMessage(Component.translatable("message.militarymod.convoy_aa_mode", Component.translatable("message.militarymod.sam_mode." + mode()))
			.withStyle(mode() == SamSiteBlockEntity.MODE_OFF ? ChatFormatting.GOLD : ChatFormatting.GREEN));
	}

	/** Where the missiles leave the tubes. */
	private Vec3 launcher() {
		return toWorld(new Vec3(0.0, 2.5, 0.2));
	}

	private @Nullable UUID shooter() {
		if (owner != null) {
			return owner;
		}
		return this.getFirstPassenger() != null ? this.getFirstPassenger().getUUID() : null;
	}

	@Override
	protected void serverTick(ServerLevel level) {
		if (cooldown > 0) {
			cooldown--;
		}
		setCooldown(cooldown);
		if (ammo() <= 0 || mode() == SamSiteBlockEntity.MODE_OFF) {
			setTargetId(-1);
			lockTicks = 0;
			stow();
			return;
		}
		Vec3 site = launcher();
		Entity current = targetId() >= 0 ? level.getEntity(targetId()) : null;
		if (current != null && !AirTargeting.valid(level, site, mode(), SEARCH_RANGE, owner, team(), current)) {
			current = null;
		}
		if (current == null) {
			setTargetId(-1);
			lockTicks = 0;
			stow();
			if (--searchTimer > 0) {
				return;
			}
			searchTimer = 10;
			current = AirTargeting.find(level, site, mode(), SEARCH_RANGE, owner, team());
			if (current == null) {
				return;
			}
			setTargetId(current.getId());
			level.playSound(null, this.blockPosition(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.NEUTRAL, 1.5F, 0.6F);
		}
		lockTicks++;
		if (lockTicks % 20 == 1) {
			warnCrew(current);
		}
		Vec3 to = Guidance.center(current).subtract(site);
		float wantYaw = (float) (Mth.atan2(-to.x, to.z) * Mth.RAD_TO_DEG);
		float wantPitch = (float) Math.max(30.0, Mth.atan2(to.y, to.horizontalDistance()) * Mth.RAD_TO_DEG);
		setAim(approach(aimYaw(), wantYaw, 14.0F), approach(aimPitch(), wantPitch, 8.0F));
		Entity missile = missileId >= 0 ? level.getEntity(missileId) : null;
		if (missile instanceof SamMissile sam && sam.isAlive() && sam.trackedTarget() == current.getId()) {
			return; // one missile at a time per target
		}
		missileId = -1;
		double engage = Stealth.detectionRange(current, ENGAGE_RANGE);
		boolean laid = Math.abs(Mth.wrapDegrees(wantYaw - aimYaw())) < 20.0F;
		if (laid && lockTicks >= Stealth.lockTicks(current, LOCK_TICKS) && cooldown <= 0 && to.x * to.x + to.z * to.z <= engage * engage) {
			fire(level, current, site);
		}
	}

	/** No target: the turret and the tubes come back to travel position. */
	private void stow() {
		setAim(approach(aimYaw(), this.getYRot(), 4.0F), approach(aimPitch(), 12.0F, 3.0F));
	}

	private static float approach(float current, float wanted, float step) {
		return Mth.wrapDegrees(current + Mth.clamp(Mth.wrapDegrees(wanted - current), -step, step));
	}

	/** Radar warning for whoever sits in (or is) the target. */
	private void warnCrew(Entity target) {
		BlockPos at = this.blockPosition();
		if (target instanceof ServerPlayer p) {
			ServerPlayNetworking.send(p, new ModNetworking.SamLockPayload(at));
		}
		for (Entity e : target.getIndirectPassengers()) {
			if (e instanceof ServerPlayer p) {
				ServerPlayNetworking.send(p, new ModNetworking.SamLockPayload(at));
			}
		}
	}

	private void fire(ServerLevel level, Entity target, Vec3 site) {
		Vec3 to = Guidance.center(target).subtract(site);
		// the tubes are raised at least 30 degrees: the missile climbs out first
		double h = Math.max(1.0E-3, to.horizontalDistance());
		double elevation = Math.max(Math.toRadians(30.0), Math.atan2(to.y, h));
		Vec3 flat = new Vec3(to.x / h, 0, to.z / h);
		Vec3 dir = flat.scale(Math.cos(elevation)).add(0, Math.sin(elevation), 0);
		int tube = (CAPACITY - ammo()) % 4;
		Vec3 side = new Vec3(-flat.z, 0, flat.x).scale(tube % 2 == 0 ? -0.3 : 0.3);
		Vec3 start = site.add(side).add(0, tube / 2 * 0.3, 0).add(dir.scale(1.2));
		SamMissile missile = SamMissile.launch(level, start, dir, target, shooter());
		level.addFreshEntity(missile);
		missileId = missile.getId();
		setAmmo(ammo() - 1);
		cooldown = RELOAD_TICKS;
		kick();
		level.playSound(null, start.x, start.y, start.z, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.NEUTRAL, 4.0F, 0.6F);
		level.playSound(null, start.x, start.y, start.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 1.5F, 1.5F);
		Vec3 blast = start.subtract(dir.scale(1.8));
		level.sendParticles(ParticleTypes.CLOUD, blast.x, blast.y, blast.z, 25, 0.8, 0.3, 0.8, 0.08);
		level.sendParticles(ParticleTypes.FLAME, start.x, start.y, start.z, 8, 0.1, 0.1, 0.1, 0.05);
	}
}
