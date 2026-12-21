package de.militarymod.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The picture of an orbital strike: a column of light for the orbital laser, a falling rod of glowing metal for the rod
 * of god. It only carries the look (the client draws it, see the beam renderer); damage, sound and craters are done by
 * {@link de.militarymod.missile.OrbitalStrikes}, which creates the entity, sets its phase and removes it again.
 * The entity stands on the ground at the target and never moves; the client animates it from the time since the last phase.
 */
public class OrbitalBeamEntity extends Entity {
	public static final int LASER = 0;
	public static final int ROD = 1;
	/** Laser: first a thin guide beam, then the burning beam, then it dies out. */
	public static final int CHARGE = 0;
	public static final int BURN = 1;
	public static final int FADE = 2;
	/** Rod: first the warning ring on the ground, then the fall. */
	public static final int WARNING = 0;
	public static final int FALL = 1;
	public static final int FADE_TICKS = 14;
	/** An entity that nobody removed (a strike that was dropped) removes itself after this long. */
	private static final int MAX_LIFE = 700;

	private static final EntityDataAccessor<Integer> DATA_KIND = SynchedEntityData.defineId(OrbitalBeamEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_PHASE = SynchedEntityData.defineId(OrbitalBeamEntity.class, EntityDataSerializers.INT);

	private int phaseTicks;

	public OrbitalBeamEntity(EntityType<? extends OrbitalBeamEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
		this.setNoGravity(true);
	}

	public static OrbitalBeamEntity create(ServerLevel level, int kind, double x, double y, double z) {
		OrbitalBeamEntity e = new OrbitalBeamEntity(ModEntities.ORBITAL_BEAM, level);
		e.setPos(x, y, z);
		e.entityData.set(DATA_KIND, kind);
		return e;
	}

	public int kind() {
		return this.entityData.get(DATA_KIND);
	}

	public int phase() {
		return this.entityData.get(DATA_PHASE);
	}

	/** Ticks since the phase began (the client counts them itself). */
	public int phaseTicks() {
		return this.phaseTicks;
	}

	public void setPhase(int phase) {
		this.entityData.set(DATA_PHASE, phase);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DATA_KIND, LASER);
		builder.define(DATA_PHASE, CHARGE);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);
		if (DATA_PHASE.equals(accessor)) {
			this.phaseTicks = 0;
		}
	}

	@Override
	public void tick() {
		super.tick();
		this.phaseTicks++;
		if (!this.level().isClientSide() && (this.tickCount > MAX_LIFE || (kind() == LASER && phase() == FADE && this.phaseTicks > FADE_TICKS))) {
			this.discard();
		}
	}

	/** Visible from far away: the column reaches into the sky. */
	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 700.0 * 700.0;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		return false;
	}

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	public boolean ignoreExplosion(net.minecraft.world.level.Explosion explosion) {
		return true;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {}
}
