package de.militarymod.entity;

import de.militarymod.item.ModItems;
import de.militarymod.network.ModNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Heavy bomber: big, slow and tough, with no guns. Its only job is to drop heavy bombs exactly where the pilot wants
 * them, using the bomb sight. Three kinds of bomb share the bay (see {@link ExplosiveProjectile.Kind}): giant bombs
 * (huge crater), incendiary bombs (sea of fire) and bunker busters (go off deep under the ground).
 * Left click (hold) drops a carpet of the selected bomb, right click drops a single one, V switches the bomb.
 */
public class HeavyBomberEntity extends FighterJetEntity {
	public static final int GIANT = 0;
	public static final int INCENDIARY = 1;
	public static final int BUNKER = 2;
	public static final int KINDS = 3;
	/** Bombs in the bay, all kinds together. */
	public static final int BAY_CAPACITY = 24;
	/** Ticks between two bombs of a carpet, per kind (the heavier, the further apart). */
	private static final int[] CARPET_INTERVAL = {10, 5, 8};
	private static final int SINGLE_INTERVAL = 4;

	private static final EntityDataAccessor<Integer> DATA_GIANT = SynchedEntityData.defineId(HeavyBomberEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_INCENDIARY = SynchedEntityData.defineId(HeavyBomberEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_BUNKER = SynchedEntityData.defineId(HeavyBomberEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_SELECTED = SynchedEntityData.defineId(HeavyBomberEntity.class, EntityDataSerializers.INT);
	/** Pilot's eye above the glazed cockpit, up in the nose. */
	private static final Vec3 BOMBER_EYE = new Vec3(0.0, 4.95, 7.1);

	private int dropCooldown;

	public HeavyBomberEntity(EntityType<? extends HeavyBomberEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return FighterJetEntity.createAttributes()
			.add(Attributes.MAX_HEALTH, 200.0)
			.add(Attributes.ARMOR, 8.0)
			.add(Attributes.CAMERA_DISTANCE, 26.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_GIANT, 0);
		builder.define(DATA_INCENDIARY, 0);
		builder.define(DATA_BUNKER, 0);
		builder.define(DATA_SELECTED, GIANT);
	}

	// ------------------------------------------------------------------ bay

	private static EntityDataAccessor<Integer> data(int kind) {
		return kind == GIANT ? DATA_GIANT : kind == INCENDIARY ? DATA_INCENDIARY : DATA_BUNKER;
	}

	public int count(int kind) {
		return this.entityData.get(data(kind));
	}

	public int total() {
		return count(GIANT) + count(INCENDIARY) + count(BUNKER);
	}

	public int selected() {
		return this.entityData.get(DATA_SELECTED);
	}

	public static Item itemOf(int kind) {
		return kind == GIANT ? ModItems.GIANT_BOMB : kind == INCENDIARY ? ModItems.INCENDIARY_BOMB : ModItems.BUNKER_BUSTER;
	}

	private static int kindOf(ItemStack stack) {
		if (stack.is(ModItems.GIANT_BOMB)) {
			return GIANT;
		}
		if (stack.is(ModItems.INCENDIARY_BOMB)) {
			return INCENDIARY;
		}
		return stack.is(ModItems.BUNKER_BUSTER) ? BUNKER : -1;
	}

	private static EntityType<ExplosiveProjectile> bombType(int kind) {
		return kind == GIANT ? ModEntities.GIANT_BOMB : kind == INCENDIARY ? ModEntities.INCENDIARY_BOMB : ModEntities.BUNKER_BUSTER;
	}

	private static ExplosiveProjectile.Kind bombKind(int kind) {
		return kind == GIANT ? ExplosiveProjectile.Kind.GIANT_BOMB : kind == INCENDIARY ? ExplosiveProjectile.Kind.INCENDIARY_BOMB
			: ExplosiveProjectile.Kind.BUNKER_BUSTER;
	}

	@Override
	protected boolean loadStores(Player player, ItemStack held) {
		int kind = kindOf(held);
		if (kind < 0) {
			if (held.is(ModItems.ROCKET) || held.is(ModItems.AIRCRAFT_BOMB) || held.is(ModItems.CRUISE_MISSILE)) {
				if (!this.level().isClientSide()) {
					player.sendOverlayMessage(Component.translatable("message.militarymod.bomber_only_bombs").withStyle(ChatFormatting.RED));
				}
				return true;
			}
			return false;
		}
		if (!this.level().isClientSide()) {
			int taken = Math.min(held.getCount(), BAY_CAPACITY - total());
			if (taken > 0) {
				this.entityData.set(data(kind), count(kind) + taken);
				if (!player.getAbilities().instabuild) {
					held.shrink(taken);
				}
				this.playSound(SoundEvents.IRON_DOOR_CLOSE, 1.2F, 0.7F);
			}
			player.sendOverlayMessage(Component.translatable("message.militarymod.bomber_stores", count(GIANT), count(INCENDIARY), count(BUNKER), total(), BAY_CAPACITY)
				.withStyle(taken > 0 ? ChatFormatting.GREEN : ChatFormatting.YELLOW));
		}
		return true;
	}

	@Override
	protected void packUp(Player player, ServerLevel level) {
		give(player, level, new ItemStack(ModItems.HEAVY_BOMBER));
		for (int kind = 0; kind < KINDS; kind++) {
			int left = count(kind);
			while (left > 0) {
				int n = Math.min(left, itemOf(kind).getDefaultMaxStackSize());
				give(player, level, new ItemStack(itemOf(kind), n));
				left -= n;
			}
		}
	}

	// ------------------------------------------------------------------ flight characteristics

	@Override
	protected double maxSpeed() {
		return 0.9;
	}

	@Override
	protected double takeoffSpeed() {
		return 0.45;
	}

	@Override
	public double stallSpeed() {
		return 0.3;
	}

	@Override
	protected float agility() {
		return 0.45F;
	}

	@Override
	protected float maxPitch() {
		return 32.0F;
	}

	@Override
	protected Vec3 pilotEye() {
		return BOMBER_EYE;
	}

	@Override
	protected Vec3 modelPivot() {
		return new Vec3(0.0, 2.0, 0.0);
	}

	@Override
	protected float bulletFactor() {
		return 0.2F;
	}

	@Override
	public float engineLoudness() {
		return 1.4F;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 512.0 * 512.0;
	}

	// ------------------------------------------------------------------ controls (server)

	@Override
	public void control(Player pilot, int action) {
		if (!(this.level() instanceof ServerLevel level) || pilot != this.getControllingPassenger()) {
			return;
		}
		switch (action) {
			case ModNetworking.JET_CANNON -> {
				// held left click: a carpet of the selected bomb
				if (dropCooldown <= 0) {
					release(level, pilot, CARPET_INTERVAL[Mth.clamp(selected(), 0, KINDS - 1)]);
				}
			}
			case ModNetworking.JET_SECONDARY -> {
				if (dropCooldown <= 0) {
					release(level, pilot, SINGLE_INTERVAL);
				}
			}
			case ModNetworking.JET_SWITCH -> {
				int next = (selected() + 1) % KINDS;
				this.entityData.set(DATA_SELECTED, next);
				pilot.sendOverlayMessage(Component.translatable("message.militarymod.bomber_selected", Component.translatable("item.militarymod." + BOMB_NAMES[next]))
					.withStyle(ChatFormatting.YELLOW));
				this.playSound(SoundEvents.LEVER_CLICK, 0.8F, 1.4F);
			}
			default -> super.control(pilot, action); // crash report, flares
		}
	}

	@Override
	public boolean aiHasCannon() {
		return false;
	}

	@Override
	public int aiOrdnance() {
		return total();
	}

	@Override
	public int aiBombsLeft() {
		return total();
	}

	/** A soldier at the controls drops a bomb from the bay (the kind that is left, giant bombs first). */
	@Override
	public boolean aiBomb(ServerLevel level, SoldierEntity pilot) {
		if (dropCooldown > 0 || total() <= 0 || this.onGround() || groundBelow(2)) {
			return false;
		}
		int kind = count(GIANT) > 0 ? GIANT : count(INCENDIARY) > 0 ? INCENDIARY : BUNKER;
		this.entityData.set(DATA_SELECTED, kind);
		release(level, pilot, CARPET_INTERVAL[kind]);
		return true;
	}

	private void release(ServerLevel level, LivingEntity pilot, int interval) {
		int kind = selected();
		Player human = pilot instanceof Player p ? p : null;
		if (total() <= 0) {
			dropCooldown = 20;
			if (human != null) {
				human.sendOverlayMessage(Component.translatable("message.militarymod.bomber_empty").withStyle(ChatFormatting.RED));
			}
			return;
		}
		if (count(kind) <= 0) {
			// the selected kind is used up: go on with the next one that is left
			for (int i = 1; i < KINDS; i++) {
				int other = (kind + i) % KINDS;
				if (count(other) > 0) {
					kind = other;
					this.entityData.set(DATA_SELECTED, kind);
					if (human != null) {
						human.sendOverlayMessage(Component.translatable("message.militarymod.bomber_switched", Component.translatable("item.militarymod." + BOMB_NAMES[kind]))
							.withStyle(ChatFormatting.YELLOW));
					}
					break;
				}
			}
		}
		if (this.onGround() || groundBelow(2)) {
			dropCooldown = 20;
			if (human != null) {
				human.sendOverlayMessage(Component.translatable("message.militarymod.jet_bomb_ground").withStyle(ChatFormatting.RED));
			}
			return;
		}
		this.entityData.set(data(kind), count(kind) - 1);
		dropCooldown = interval;
		Vec3 pos = this.position().add(0, BOMB_DROP_Y, 0);
		ExplosiveProjectile bomb = ExplosiveProjectile.create(bombType(kind), level, bombKind(kind), pilot, pos);
		bomb.setDeltaMovement(serverVelocity().add(0, BOMB_DROP_VY, 0));
		level.addFreshEntity(bomb);
		level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.PISTON_CONTRACT, SoundSource.PLAYERS, 2.0F, 0.4F);
		level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.0F, 0.3F);
		if (human != null) {
			human.sendOverlayMessage(Component.translatable("message.militarymod.bomber_away", Component.translatable("item.militarymod." + BOMB_NAMES[kind]), total())
				.withStyle(ChatFormatting.YELLOW));
		}
	}

	private static final String[] BOMB_NAMES = {"giant_bomb", "incendiary_bomb", "bunker_buster"};

	// ------------------------------------------------------------------ ticking, damage

	@Override
	public void tick() {
		super.tick();
		if (dropCooldown > 0) {
			dropCooldown--;
		}
	}

	/** The bombs in the bay go off with the aircraft. */
	private float cargoBlast() {
		return Math.min(9.0F, total() * 0.4F);
	}

	@Override
	public void crash(ServerLevel level) {
		if (this.isRemoved()) {
			return;
		}
		float extra = cargoBlast();
		Vec3 p = this.position();
		super.crash(level);
		if (extra > 0.0F) {
			level.explode(null, p.x, p.y + 1.0, p.z, extra, false, Level.ExplosionInteraction.TNT);
		}
	}

	@Override
	public void die(DamageSource source) {
		float extra = cargoBlast();
		super.die(source);
		if (extra > 0.0F && this.level() instanceof ServerLevel level) {
			level.explode(null, this.getX(), this.getY() + 1.0, this.getZ(), extra, false, Level.ExplosionInteraction.NONE);
		}
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("GiantBombs", count(GIANT));
		output.putInt("IncendiaryBombs", count(INCENDIARY));
		output.putInt("BunkerBusters", count(BUNKER));
		output.putInt("Selected", selected());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.entityData.set(DATA_GIANT, Mth.clamp(input.getIntOr("GiantBombs", 0), 0, BAY_CAPACITY));
		this.entityData.set(DATA_INCENDIARY, Mth.clamp(input.getIntOr("IncendiaryBombs", 0), 0, BAY_CAPACITY));
		this.entityData.set(DATA_BUNKER, Mth.clamp(input.getIntOr("BunkerBusters", 0), 0, BAY_CAPACITY));
		this.entityData.set(DATA_SELECTED, Mth.clamp(input.getIntOr("Selected", GIANT), 0, KINDS - 1));
	}
}
