package de.militarymod;

import com.mojang.serialization.Codec;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;

/** Item stack data: loaded rounds and whether a magazine is inserted. */
public final class ModComponents {
	/** Rounds currently loaded (guns, launchers) or held (magazines). */
	public static final DataComponentType<Integer> AMMO = Registry.register(
		BuiltInRegistries.DATA_COMPONENT_TYPE, MilitaryMod.id("ammo"),
		DataComponentType.<Integer>builder().persistent(Codec.intRange(0, 10000)).networkSynchronized(ByteBufCodecs.VAR_INT).build()
	);
	/** Whether a magazine is currently inserted in a magazine-fed gun. */
	public static final DataComponentType<Boolean> MAG_INSERTED = Registry.register(
		BuiltInRegistries.DATA_COMPONENT_TYPE, MilitaryMod.id("mag_inserted"),
		DataComponentType.<Boolean>builder().persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL).build()
	);

	/** Whether the night vision goggles on this item are switched on. */
	public static final DataComponentType<Boolean> NVG_ON = Registry.register(
		BuiltInRegistries.DATA_COMPONENT_TYPE, MilitaryMod.id("nvg_on"),
		DataComponentType.<Boolean>builder().persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL).build()
	);

	/** Target marked with the target designator. */
	public static final DataComponentType<net.minecraft.core.BlockPos> TARGET = Registry.register(
		BuiltInRegistries.DATA_COMPONENT_TYPE, MilitaryMod.id("target"),
		DataComponentType.<net.minecraft.core.BlockPos>builder().persistent(net.minecraft.core.BlockPos.CODEC).networkSynchronized(net.minecraft.core.BlockPos.STREAM_CODEC).build()
	);

	/** Order mode chosen on the command tablet (index into {@code CommandTabletItem.Mode}). */
	public static final DataComponentType<Integer> TABLET_MODE = Registry.register(
		BuiltInRegistries.DATA_COMPONENT_TYPE, MilitaryMod.id("tablet_mode"),
		DataComponentType.<Integer>builder().persistent(Codec.intRange(0, 16)).networkSynchronized(ByteBufCodecs.VAR_INT).build()
	);
	/** Patrol route recorded on the command tablet. */
	public static final DataComponentType<java.util.List<net.minecraft.core.BlockPos>> TABLET_ROUTE = Registry.register(
		BuiltInRegistries.DATA_COMPONENT_TYPE, MilitaryMod.id("tablet_route"),
		DataComponentType.<java.util.List<net.minecraft.core.BlockPos>>builder()
			.persistent(net.minecraft.core.BlockPos.CODEC.listOf())
			.networkSynchronized(net.minecraft.core.BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(16))).build()
	);

	/** The vehicles and ships the command tablet holds together as a unit, in the order of the column. */
	public static final DataComponentType<java.util.List<java.util.UUID>> TABLET_UNIT = Registry.register(
		BuiltInRegistries.DATA_COMPONENT_TYPE, MilitaryMod.id("tablet_unit"),
		DataComponentType.<java.util.List<java.util.UUID>>builder()
			.persistent(net.minecraft.core.UUIDUtil.CODEC.listOf())
			.networkSynchronized(net.minecraft.core.UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list(16))).build()
	);

	/** Soldiers that belong to the tablet's unit, also while they are not sitting in one of its vehicles. */
	public static final DataComponentType<java.util.List<java.util.UUID>> TABLET_SQUAD = Registry.register(
		BuiltInRegistries.DATA_COMPONENT_TYPE, MilitaryMod.id("tablet_squad"),
		DataComponentType.<java.util.List<java.util.UUID>>builder()
			.persistent(net.minecraft.core.UUIDUtil.CODEC.listOf())
			.networkSynchronized(net.minecraft.core.UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list(64))).build()
	);

	/** Charges (C4, claymores) linked to a detonator. */
	public static final DataComponentType<java.util.List<net.minecraft.core.GlobalPos>> CHARGES = Registry.register(
		BuiltInRegistries.DATA_COMPONENT_TYPE, MilitaryMod.id("charges"),
		DataComponentType.<java.util.List<net.minecraft.core.GlobalPos>>builder()
			.persistent(net.minecraft.core.GlobalPos.CODEC.listOf())
			.networkSynchronized(net.minecraft.core.GlobalPos.STREAM_CODEC.apply(ByteBufCodecs.list(16))).build()
	);

	/** The room below the deck that belongs to a packed-up ship ({@code ShipInteriors} plot number). */
	public static final DataComponentType<Integer> INTERIOR = Registry.register(
		BuiltInRegistries.DATA_COMPONENT_TYPE, MilitaryMod.id("interior"),
		DataComponentType.<Integer>builder().persistent(Codec.intRange(1, 1000000)).networkSynchronized(ByteBufCodecs.VAR_INT).build()
	);

	private ModComponents() {}

	public static void init() {}
}
