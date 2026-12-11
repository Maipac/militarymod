package de.militarymod.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * One box of a ship's hull. Minecraft hitboxes are axis-aligned and cannot turn, so a ship is covered by a chain of
 * these boxes (see {@link ShipEntity.Piece}): each one follows its place on the hull and gets the tightest axis-aligned
 * box around its rotated rectangle. Everything that hits an entity (bullets, cannon fire, explosions, the crosshair)
 * finds the parts like any other entity, and whatever happens to a part happens to the ship.
 *
 * <p>The ship moves its parts every tick, on the server and on the client (so the crosshair meets what is drawn). They are
 * never saved: the ship creates them again.
 */
public class ShipPart extends Entity {
	private static final EntityDataAccessor<Integer> DATA_SHIP = SynchedEntityData.defineId(ShipPart.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_INDEX = SynchedEntityData.defineId(ShipPart.class, EntityDataSerializers.INT);

	private @Nullable ShipEntity ship;
	private ShipEntity.@Nullable Piece piece;
	private float shipYaw;

	public ShipPart(EntityType<? extends ShipPart> type, Level level) {
		super(type, level);
		this.noPhysics = true;
		this.setNoGravity(true);
	}

	/** Server side: this box covers piece {@code index} of {@code owner}. */
	void bind(ShipEntity owner, int index) {
		this.ship = owner;
		this.piece = owner.type().pieces()[index];
		this.entityData.set(DATA_SHIP, owner.getId());
		this.entityData.set(DATA_INDEX, index);
		place();
	}

	/** The ship this box belongs to; on the client it is looked up (and the ship told about its part) as soon as both exist. */
	public @Nullable ShipEntity ship() {
		if (ship != null && !ship.isRemoved()) {
			return ship;
		}
		int id = this.entityData.get(DATA_SHIP);
		if (id >= 0 && this.level().getEntity(id) instanceof ShipEntity found) {
			int index = this.entityData.get(DATA_INDEX);
			ShipEntity.Piece[] pieces = found.type().pieces();
			if (index >= 0 && index < pieces.length) {
				this.ship = found;
				this.piece = pieces[index];
				found.registerPart(index, this);
				return found;
			}
		}
		return null;
	}

	/** The ship behind a part, or the entity itself. */
	public static Entity resolve(Entity entity) {
		if (entity instanceof ShipPart part) {
			ShipEntity owner = part.ship();
			return owner != null ? owner : entity;
		}
		return entity;
	}

	/** Moves the box to its place on the hull and turns it with the ship. */
	void place() {
		ShipEntity.Piece p = this.piece;
		ShipEntity owner = this.ship;
		if (p == null || owner == null) {
			return;
		}
		this.shipYaw = owner.getYRot();
		Vec3 base = owner.toWorld(p.x(), -ShipEntity.DRAFT, p.z());
		this.setPos(base.x, base.y, base.z);
		this.setYRot(shipYaw);
		this.yRotO = shipYaw;
	}

	/** The smallest axis-aligned box around the piece's rectangle, turned by the ship's course. */
	@Override
	protected AABB makeBoundingBox(Vec3 position) {
		ShipEntity.Piece p = this.piece;
		if (p == null) {
			return super.makeBoundingBox(position);
		}
		double rad = shipYaw * Mth.DEG_TO_RAD;
		double cos = Math.abs(Math.cos(rad));
		double sin = Math.abs(Math.sin(rad));
		double halfX = cos * p.hx() + sin * p.hz();
		double halfZ = sin * p.hx() + cos * p.hz();
		return new AABB(position.x - halfX, position.y, position.z - halfZ, position.x + halfX, position.y + ShipEntity.DRAFT + p.top(), position.z + halfZ);
	}

	@Override
	public void tick() {
		if (this.level().isClientSide()) {
			// the client binds the box to its ship as soon as both exist, so that the box gets its real size
			if (this.piece == null && ship() != null) {
				place();
			}
			return;
		}
		// the ship moves its parts; a part whose ship is gone goes with it
		if (ship == null || ship.isRemoved()) {
			this.discard();
		}
	}

	// ------------------------------------------------------------------ what happens to a part happens to the ship

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		ShipEntity owner = ship();
		return owner != null && owner.isAlive() && owner.hurtServer(level, source, damage);
	}

	/** Weapons clear the invulnerability of what they hit before they hurt it: that must reach the ship. */
	@Override
	public void setInvulnerableTime(int time) {
		ShipEntity owner = ship();
		if (owner != null) {
			owner.setInvulnerableTime(time);
		}
	}

	@Override
	public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
		ShipEntity owner = ship();
		return owner != null ? owner.interact(player, hand, location) : InteractionResult.PASS;
	}

	@Override
	public @Nullable ItemStack getPickResult() {
		ShipEntity owner = ship();
		return owner != null ? owner.getPickResult() : null;
	}

	/** Whoever rides the ship is on the same vehicle as its parts: their shots and shells do not hit their own hull. */
	@Override
	public Entity getRootVehicle() {
		ShipEntity owner = ship();
		return owner != null ? owner.getRootVehicle() : this;
	}

	@Override
	public boolean isPickable() {
		ShipEntity owner = ship();
		return owner != null && owner.isAlive();
	}

	@Override
	public boolean canBeHitByProjectile() {
		return isPickable();
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public boolean isIgnoringBlockTriggers() {
		return true;
	}

	// ------------------------------------------------------------------ plumbing

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DATA_SHIP, -1);
		builder.define(DATA_INDEX, 0);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {}
}
