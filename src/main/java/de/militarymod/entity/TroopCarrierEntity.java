package de.militarymod.entity;

import de.militarymod.item.ModItems;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Armoured personnel carrier: the driver, a gunner at the roof machine gun (left click, 5.56 mm rounds from the
 * gunner's inventory) and three more seats. Everyone inside is patched up while the APC stands in the field.
 */
public class TroopCarrierEntity extends ConvoyVehicleEntity {
	public static final int SEATS = 5;
	private static final int HEAL_INTERVAL = 50;
	private static final Vec3[] SEAT = {
		new Vec3(0.5, 1.15, 1.45), new Vec3(0.0, 1.45, 0.35), new Vec3(0.55, 0.95, -0.55), new Vec3(-0.55, 0.95, -0.55), new Vec3(0.0, 0.95, -1.7)
	};

	public TroopCarrierEntity(EntityType<? extends TroopCarrierEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return attributes(170.0, 6.0, 0.3, 1.1);
	}

	@Override
	public Item packItem() {
		return ModItems.TROOP_CARRIER;
	}

	@Override
	public String key() {
		return "troop_carrier";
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
	public int gunnerSeat() {
		return 1;
	}

	@Override
	protected Vec3 mgMuzzle() {
		return new Vec3(0.0, 2.2, 1.8);
	}

	@Override
	protected Vec3 exhaustOffset() {
		return new Vec3(0.9, 1.1, -2.6);
	}

	@Override
	protected float bulletFactor() {
		return 0.15F;
	}

	@Override
	public Component statusLine() {
		return Component.translatable("hud.militarymod.convoy.troop_carrier", this.getPassengers().size(), SEATS, (int) this.getHealth(), (int) this.getMaxHealth());
	}

	@Override
	protected void serverTick(ServerLevel level) {
		if (this.tickCount % HEAL_INTERVAL == 0 && standing()) {
			for (Entity e : this.getPassengers()) {
				if (e instanceof Player p && p.getHealth() < p.getMaxHealth() && p.isAlive()) {
					p.heal(1.0F);
				}
			}
		}
	}
}
