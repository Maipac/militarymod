package de.militarymod.entity;

import de.militarymod.item.ModItems;
import de.militarymod.team.Teams;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
 * Mobile missile defence: a truck with a rack of interceptors that shoots down incoming long-range missiles whose
 * impact point lies near it, and rockets and shells that would come down on the truck itself. It works on the move.
 */
public class MissileDefenseEntity extends ConvoyVehicleEntity {
	public static final int CAPACITY = 12;
	/** Missiles aimed inside this horizontal radius are engaged; shells and rockets only when they come down this close. */
	public static final double ZONE = 64.0;
	private static final double SHELL_ZONE = 22.0;
	private static final int RELOAD = 5;

	/** Interceptors already sent at each threat (entity id). */
	private final Map<Integer, Integer> engaged = new HashMap<>();
	private int cooldown;

	public MissileDefenseEntity(EntityType<? extends MissileDefenseEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return attributes(140.0, 6.0, 0.26, 1.1);
	}

	@Override
	public Item packItem() {
		return ModItems.MISSILE_DEFENSE_VEHICLE;
	}

	@Override
	public String key() {
		return "missile_defense";
	}

	@Override
	public int seatCount() {
		return 1;
	}

	@Override
	public Vec3 seatOffset(int seat) {
		return new Vec3(0.0, 1.35, 1.9);
	}

	@Override
	protected Vec3 exhaustOffset() {
		return new Vec3(0.9, 2.0, 1.4);
	}

	@Override
	public Component statusLine() {
		return Component.translatable("hud.militarymod.convoy.missile_defense", ammo(), CAPACITY, (int) this.getHealth(), (int) this.getMaxHealth());
	}

	@Override
	protected @Nullable InteractionResult interactWithItem(Player player, ItemStack held) {
		return held.is(ModItems.INTERCEPTOR) ? load(player, held, CAPACITY) : null;
	}

	@Override
	protected void refund(Player player) {
		if (ammo() > 0) {
			give(player, new ItemStack(ModItems.INTERCEPTOR, ammo()));
			setAmmo(0);
		}
	}

	@Override
	protected void serverTick(ServerLevel level) {
		if (cooldown > 0) {
			cooldown--;
			return;
		}
		if (ammo() <= 0 || this.tickCount % 2 != 0) {
			return;
		}
		engaged.keySet().removeIf(id -> {
			Entity e = level.getEntity(id);
			return e == null || !e.isAlive();
		});
		Entity threat = MissileDefenses.pickThreat(level, this.position(), ZONE, SHELL_ZONE, engaged, this::friendlyShot, this::friendlyDrone);
		if (threat == null) {
			return;
		}
		Vec3 site = toWorld(new Vec3(0.0, 2.9, -1.0));
		level.addFreshEntity(InterceptorMissile.launch(level, site, threat));
		setAmmo(ammo() - 1);
		cooldown = RELOAD;
		kick();
		if (engaged.merge(threat.getId(), 1, Integer::sum) == 1) {
			for (Entity crew : this.getPassengers()) {
				if (crew instanceof Player player) {
					player.sendOverlayMessage(Component.translatable("message.militarymod.ship_intercept", ammo(), CAPACITY).withStyle(ChatFormatting.RED));
				}
			}
		}
		level.playSound(null, site.x, site.y, site.z, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.NEUTRAL, 4.0F, 1.2F);
		level.sendParticles(ParticleTypes.CLOUD, site.x, site.y, site.z, 10, 0.3, 0.1, 0.3, 0.05);
		level.sendParticles(ParticleTypes.FLAME, site.x, site.y, site.z, 6, 0.1, 0.1, 0.1, 0.05);
	}

	/** Flown by the crew, the owner or their team. */
	private boolean friendlyDrone(DroneEntity drone) {
		return AirTargeting.friendlyDrone((ServerLevel) this.level(), owner, team(), this.getPassengers(), drone);
	}

	/** Fired by the crew, the owner or their team. */
	private boolean friendlyShot(ExplosiveProjectile p) {
		return p.getOwner() instanceof Player shooter
			&& (shooter.getUUID().equals(owner) || this.getPassengers().contains(shooter) || Teams.isFriend(team(), shooter));
	}
}
