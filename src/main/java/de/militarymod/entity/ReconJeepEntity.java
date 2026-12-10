package de.militarymod.entity;

import de.militarymod.ModComponents;
import de.militarymod.item.ModItems;
import de.militarymod.item.TargetDesignatorItem;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Fast reconnaissance jeep: the driver marks targets with the laser rangefinder (right click, copied onto the target
 * designator in the inventory, so mobile artillery and missile trucks can take them over); the second seat works the
 * mounted machine gun (left click, 5.56 mm rounds from the gunner's inventory).
 */
public class ReconJeepEntity extends ConvoyVehicleEntity {
	public static final int SEATS = 2;
	private static final Vec3[] SEAT = {new Vec3(0.35, 0.55, 0.45), new Vec3(0.0, 0.8, -0.85)};

	public ReconJeepEntity(EntityType<? extends ReconJeepEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return attributes(70.0, 3.0, 0.42, 1.0);
	}

	@Override
	public Item packItem() {
		return ModItems.RECON_JEEP;
	}

	@Override
	public String key() {
		return "recon_jeep";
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
		return new Vec3(0.0, 1.9, 0.0);
	}

	@Override
	protected Vec3 exhaustOffset() {
		return new Vec3(0.5, 0.5, -1.8);
	}

	@Override
	protected float bulletFactor() {
		return 0.6F;
	}

	@Override
	protected float turnRate() {
		return 3.6F;
	}

	@Override
	public boolean usesSecondary(int seat) {
		return seat == 0;
	}

	@Override
	public Component statusLine() {
		return Component.translatable("hud.militarymod.convoy.recon_jeep", (int) this.getHealth(), (int) this.getMaxHealth());
	}

	/** Right click of the driver: mark what the crosshair points at. */
	@Override
	protected void onSecondary(ServerPlayer player, int seat) {
		if (seat == 0) {
			TargetDesignatorItem.mark(player, true);
		}
	}
}
