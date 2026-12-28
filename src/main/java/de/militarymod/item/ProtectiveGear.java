package de.militarymod.item;

import de.militarymod.MilitaryMod;
import de.militarymod.ModComponents;
import de.militarymod.ModDamageTypes;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;

/**
 * Helmet, Kevlar vest and night vision goggles. Helmet and vest are ordinary armour that, on top of their armour points,
 * take part of the damage out of every bullet. The goggles sit on the head, alone or mounted on the helmet.
 */
public final class ProtectiveGear {
	/** Share of bullet damage the vest takes away. */
	public static final float VEST_BULLET_PROTECTION = 0.30F;
	/** Share of bullet damage the helmet takes away (it also cancels the headshot bonus). */
	public static final float HELMET_BULLET_PROTECTION = 0.15F;

	public static final TagKey<Item> REPAIRS_COMBAT_GEAR = TagKey.create(Registries.ITEM, MilitaryMod.id("repairs_combat_gear"));

	// durability is multiplied by the base value of the slot (helmet 11, chest 16)
	public static final ArmorMaterial HELMET_MATERIAL = new ArmorMaterial(25, Map.of(ArmorType.HELMET, 2), 9,
		SoundEvents.ARMOR_EQUIP_IRON, 1.0F, 0.0F, REPAIRS_COMBAT_GEAR, EquipmentAssets.createId("militarymod_combat_helmet"));
	public static final ArmorMaterial VEST_MATERIAL = new ArmorMaterial(25, Map.of(ArmorType.CHESTPLATE, 5), 9,
		SoundEvents.ARMOR_EQUIP_LEATHER, 1.0F, 0.0F, REPAIRS_COMBAT_GEAR, EquipmentAssets.createId("militarymod_kevlar_vest"));

	private ProtectiveGear() {}

	/** Whether the head is covered by a helmet (with or without goggles). */
	public static boolean wearsHelmet(LivingEntity entity) {
		ItemStack head = entity.getItemBySlot(EquipmentSlot.HEAD);
		return head.is(ModItems.COMBAT_HELMET) || head.is(ModItems.COMBAT_HELMET_NVG);
	}

	/** Whether the item carries night vision goggles (alone or on a helmet). */
	public static boolean hasGoggles(ItemStack stack) {
		return stack.is(ModItems.NIGHT_VISION_GOGGLES) || stack.is(ModItems.COMBAT_HELMET_NVG);
	}

	/** Whether the goggles on the item are switched on. */
	public static boolean gogglesOn(ItemStack stack) {
		return hasGoggles(stack) && stack.getOrDefault(ModComponents.NVG_ON, false);
	}

	/** The damage of a hit after helmet and vest; only bullets are affected. */
	public static float afterProtection(LivingEntity wearer, DamageSource source, float damage) {
		if (!source.is(ModDamageTypes.BULLET)) {
			return damage;
		}
		float protection = 0.0F;
		if (wearer.getItemBySlot(EquipmentSlot.CHEST).is(ModItems.KEVLAR_VEST)) {
			protection += VEST_BULLET_PROTECTION;
		}
		if (wearsHelmet(wearer)) {
			protection += HELMET_BULLET_PROTECTION;
		}
		return damage * (1.0F - protection);
	}
}
