package de.militarymod.entity;

import de.militarymod.item.ModItems;
import de.militarymod.team.Teams;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Tank destroyer: low, fast and with a long gun that sits in the front plate, so it only swings a few degrees to
 * either side. To bring it on a target the whole hull has to turn (A/D). It fires armour-piercing shells (very fast,
 * very hard-hitting, hardly any crater) and has strong front armour, but its flanks and rear are weak. The second seat
 * is the loader: with a loader on board the gun reloads almost twice as fast. Right click throws a smoke screen.
 */
public class TankDestroyerEntity extends ConvoyVehicleEntity implements CrewCannon {
	public static final int CAPACITY = 10;
	public static final int RELOAD = 46;
	public static final int RELOAD_WITH_LOADER = 26;
	/** How far the gun swings to either side of the hull, and how far it goes up and down. */
	public static final float TRAVERSE = 16.0F;
	public static final float ELEVATION = 14.0F;
	public static final float DEPRESSION = 8.0F;
	public static final int SMOKE_COOLDOWN = 600;
	public static final double SHELL_SPEED = 6.5;
	/** Damage that gets through the front, the flanks and the rear. */
	private static final float FRONT_FACTOR = 0.55F;
	private static final float REAR_FACTOR = 1.4F;
	/** The gun's pivot in local coordinates and the length of the barrel in front of it. */
	private static final Vec3 PIVOT = new Vec3(0.0, 1.5, 1.5);
	private static final double BARREL = 3.4;

	/** A soldier gunner fires nowhere nearer than this to own players and vehicles: the small blast of an AP shell. */
	private static final double BLAST = 3.0;
	/** Ticks without a shot at the foe the crew fights, after which the driver moves to get one. */
	private static final int BLIND_AFTER = 30;

	private int cooldown;
	/** What a soldier gunner has picked, when he looks again, and how long he has had nothing to shoot at in a fight. */
	private int aiTargetId = -1;
	private int aiTimer;
	private int blindTicks;

	public TankDestroyerEntity(EntityType<? extends TankDestroyerEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return attributes(150.0, 7.0, 0.27, 1.1);
	}

	@Override
	public Item packItem() {
		return ModItems.TANK_DESTROYER;
	}

	@Override
	public String key() {
		return "tank_destroyer";
	}

	@Override
	public int seatCount() {
		return 2;
	}

	@Override
	public Vec3 seatOffset(int seat) {
		return seat == 0 ? new Vec3(0.0, 1.3, 0.3) : new Vec3(0.0, 1.3, -0.9);
	}

	@Override
	protected Vec3 exhaustOffset() {
		return new Vec3(0.7, 1.0, -2.2);
	}

	@Override
	protected float turnRate() {
		return 3.3F;
	}

	@Override
	protected float bulletFactor() {
		return 0.12F;
	}

	@Override
	public boolean usesPrimary(int seat) {
		return seat == 0;
	}

	@Override
	public boolean usesSecondary(int seat) {
		return seat == 0;
	}

	/** Remaining ticks until the smoke launchers are loaded again (kept in the mode value: it is synced and saved). */
	public int smokeCooldown() {
		return mode();
	}

	/** Anybody in the second seat loads. */
	private boolean hasLoader() {
		return this.getPassengers().size() > 1;
	}

	/** Whether the driver looks further to the side than the gun can follow. */
	public boolean gunAtLimit() {
		Player driver = occupant(0);
		return driver != null && Math.abs(Mth.wrapDegrees(driver.getYRot() - this.getYRot())) > TRAVERSE + 1.0F;
	}

	@Override
	public Component statusLine() {
		Component gun = reload() > 0 ? Component.translatable("hud.militarymod.convoy.tank_destroyer_reload", (reload() + 19) / 20)
			: Component.translatable("hud.militarymod.convoy.tank_destroyer_ready");
		Component smoke = smokeCooldown() > 0 ? Component.translatable("hud.militarymod.convoy.tank_destroyer_smoke_wait", (smokeCooldown() + 19) / 20)
			: Component.translatable("hud.militarymod.convoy.tank_destroyer_smoke_ready");
		Component line = Component.translatable("hud.militarymod.convoy.tank_destroyer", ammo(), CAPACITY, gun, smoke, (int) this.getHealth(), (int) this.getMaxHealth());
		if (gunAtLimit()) {
			line = line.copy().append(Component.translatable("hud.militarymod.convoy.tank_destroyer_limit").withStyle(ChatFormatting.RED));
		}
		return line;
	}

	// ------------------------------------------------------------------ interaction

	@Override
	protected @Nullable InteractionResult interactWithItem(Player player, ItemStack held) {
		if (held.is(ModItems.AP_SHELL)) {
			return load(player, held, CAPACITY);
		}
		return null;
	}

	@Override
	protected void refund(Player player) {
		if (ammo() > 0) {
			give(player, new ItemStack(ModItems.AP_SHELL, ammo()));
			setAmmo(0);
		}
	}

	// ------------------------------------------------------------------ gun and smoke

	private Vec3 pivot() {
		return toWorld(PIVOT);
	}

	@Override
	public double standoff() {
		return 30.0;
	}

	/**
	 * A soldier at the gun: picks a foe he can see from the gun, lays it on them and fires. Like the crew of a battle
	 * tank he needs no shells in the racks; those are for a player at the gun.
	 */
	private void soldierGunnery(ServerLevel level, SoldierEntity gunner) {
		Vec3 pivot = pivot();
		if (--aiTimer <= 0) {
			aiTimer = 8 + this.random.nextInt(5);
			LivingEntity found = CrewGunnery.target(level, this, gunner, pivot, TankEntity.GARRISON_RANGE, BLAST,
				point -> inElevation(point.subtract(pivot)));
			aiTargetId = found == null ? -1 : found.getId();
		}
		LivingEntity foe = hullTarget();
		Vec3 point = foe == null ? null : CrewGunnery.visiblePoint(level, this, pivot, foe);
		if (point == null) {
			aiTargetId = -1;
			setAim(this.getYRot(), 0.0F);
			return;
		}
		Vec3 line = point.subtract(pivot);
		float relative = Mth.wrapDegrees(Sonar.yawTo(pivot, point) - this.getYRot());
		boolean reachable = Math.abs(relative) <= TRAVERSE && inElevation(line);
		setAim(Mth.wrapDegrees(this.getYRot() + Mth.clamp(relative, -TRAVERSE, TRAVERSE)), Mth.clamp(elevation(line), -DEPRESSION, ELEVATION));
		if (reachable && cooldown <= 0) {
			shoot(level, gunner);
		}
	}

	private static float elevation(Vec3 line) {
		return (float) (Mth.atan2(line.y, line.horizontalDistance()) * Mth.RAD_TO_DEG);
	}

	private static boolean inElevation(Vec3 line) {
		float elevation = elevation(line);
		return elevation <= ELEVATION && elevation >= -DEPRESSION;
	}

	/** Left click: fire the gun along the barrel. */
	@Override
	protected void onPrimary(ServerPlayer player, int seat) {
		if (seat != 0 || !(this.level() instanceof ServerLevel level) || cooldown > 0) {
			return;
		}
		boolean creative = player.getAbilities().instabuild;
		if (!creative && ammo() <= 0) {
			cooldown = 10;
			player.sendOverlayMessage(Component.translatable("message.militarymod.no_ammo", ModItems.AP_SHELL.getDefaultInstance().getHoverName()).withStyle(ChatFormatting.RED));
			return;
		}
		if (!creative) {
			setAmmo(ammo() - 1);
		}
		shoot(level, player);
	}

	private void shoot(ServerLevel level, LivingEntity shooter) {
		cooldown = hasLoader() ? RELOAD_WITH_LOADER : RELOAD;
		kick();
		Vec3 dir = Vec3.directionFromRotation(-aimPitch(), aimYaw());
		Vec3 muzzle = pivot().add(dir.scale(BARREL));
		ExplosiveProjectile shell = ExplosiveProjectile.create(ModEntities.AP_SHELL, level, ExplosiveProjectile.Kind.AP_SHELL, shooter, muzzle);
		shell.setDeltaMovement(dir.scale(SHELL_SPEED));
		level.addFreshEntity(shell);
		level.playSound(null, muzzle.x, muzzle.y, muzzle.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 3.5F, 0.8F);
		level.playSound(null, muzzle.x, muzzle.y, muzzle.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 3.0F, 0.6F);
		level.sendParticles(ParticleTypes.EXPLOSION, muzzle.x, muzzle.y, muzzle.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, muzzle.x, muzzle.y, muzzle.z, 14, 0.25, 0.25, 0.25, 0.05);
		level.sendParticles(ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, 6, 0.1, 0.1, 0.1, 0.06);
	}

	/** Right click: the smoke launchers put a screen around the vehicle. */
	@Override
	protected void onSecondary(ServerPlayer player, int seat) {
		if (seat != 0 || !(this.level() instanceof ServerLevel level)) {
			return;
		}
		if (smokeCooldown() > 0) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.tank_destroyer_smoke_wait", (smokeCooldown() + 19) / 20).withStyle(ChatFormatting.RED));
			return;
		}
		setMode(SMOKE_COOLDOWN);
		ArtilleryFire.smoke(level, this.position());
		level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 2.0F, 0.7F);
		player.sendOverlayMessage(Component.translatable("message.militarymod.tank_destroyer_smoke").withStyle(ChatFormatting.GOLD));
	}

	@Override
	protected void serverTick(ServerLevel level) {
		if (cooldown > 0) {
			cooldown--;
		}
		setCooldown(cooldown);
		if (smokeCooldown() > 0 && this.tickCount % 5 == 0) {
			setMode(Math.max(0, smokeCooldown() - 5));
		}
		// the gun follows the driver's view, but only as far as the front plate lets it
		Player driver = occupant(0);
		SoldierEntity chauffeur = npcDriver();
		if (driver != null || chauffeur == null) {
			aiTargetId = -1;
		}
		if (driver != null) {
			float relative = Mth.clamp(Mth.wrapDegrees(driver.getYRot() - this.getYRot()), -TRAVERSE, TRAVERSE);
			setAim(Mth.wrapDegrees(this.getYRot() + relative), Mth.clamp(-driver.getXRot(), -DEPRESSION, ELEVATION));
		} else if (chauffeur != null) {
			soldierGunnery(level, chauffeur);
		} else {
			setAim(this.getYRot(), 0.0F);
		}
		// monsters do not count: the cannon leaves them to the rifles anyway
		boolean blind = chauffeur != null && aiTargetId < 0 && chauffeur.aiming() && Teams.of(chauffeur.getTarget()) != null;
		blindTicks = blind ? blindTicks + 1 : 0;
	}

	@Override
	public boolean gunBlind() {
		return blindTicks > BLIND_AFTER;
	}

	@Override
	public @Nullable LivingEntity hullTarget() {
		return aiTargetId >= 0 && this.level().getEntity(aiTargetId) instanceof LivingEntity target && target.isAlive() ? target : null;
	}

	// ------------------------------------------------------------------ armour

	/** Strong front, ordinary flanks, weak rear: judged by where the blow came from. */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		Vec3 from = source.getSourcePosition();
		if (from != null && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			Vec3 away = from.subtract(this.position()).multiply(1.0, 0.0, 1.0);
			if (away.lengthSqr() > 0.25) {
				double cos = Vec3.directionFromRotation(0.0F, this.getYRot()).dot(away.normalize());
				damage *= cos > 0.5 ? FRONT_FACTOR : cos < -0.5 ? REAR_FACTOR : 1.0F;
			}
		}
		return super.hurtServer(level, source, damage);
	}
}
