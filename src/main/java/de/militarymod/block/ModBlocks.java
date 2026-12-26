package de.militarymod.block;

import de.militarymod.MilitaryMod;
import de.militarymod.item.ModItems;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

public final class ModBlocks {
	public static final Block LAUNCH_PAD = register("launch_pad", LaunchPadBlock::new,
		BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(5.0F, 12.0F).sound(SoundType.METAL).noOcclusion(), Rarity.RARE);
	public static final Block COMMAND_CENTER = register("command_center", CommandCenterBlock::new,
		BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(5.0F, 12.0F).sound(SoundType.METAL).lightLevel(s -> 7), Rarity.EPIC);

	public static final Block AIR_DEFENSE = register("air_defense", AirDefenseBlock::new,
		BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(5.0F, 12.0F).sound(SoundType.METAL).noOcclusion(), Rarity.EPIC);
	public static final Block ICBM_COMPLEX = register("icbm_complex", IcbmComplexBlock::new,
		BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(25.0F, 1200.0F).sound(SoundType.NETHERITE_BLOCK).lightLevel(s -> 4), Rarity.EPIC);
	public static final Block LAUNCH_FRAME = registerNoItem("launch_frame", LaunchFrameBlock::new,
		BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(10.0F, 1200.0F).sound(SoundType.METAL).noLootTable());

	public static final Block MISSILE_SILO = register("missile_silo", MissileSiloBlock::new,
		BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(25.0F, 1200.0F).sound(SoundType.NETHERITE_BLOCK).lightLevel(s -> 4), Rarity.EPIC);
	public static final Block SILO_PART = registerNoItem("silo_part", SiloPartBlock::new,
		BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(15.0F, 1200.0F).sound(SoundType.STONE).noLootTable()
			.lightLevel(s -> s.getValue(SiloPartBlock.PART) == SiloPartBlock.Part.LAMP ? 13 : 0));
	// low blast resistance on purpose: one rocket has to take the gun out
	public static final Block SENTRY_TURRET = register("sentry_turret", SentryTurretBlock::new,
		BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(6.0F, 1.0F).sound(SoundType.METAL).noOcclusion(), Rarity.RARE);
	public static final Block RADAR_STATION = register("radar_station", RadarStationBlock::new,
		BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(5.0F, 12.0F).sound(SoundType.METAL).noOcclusion().lightLevel(s -> 5), Rarity.RARE);
	public static final Block LONG_RADAR = register("long_radar", LongRadarBlock::new,
		BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(6.0F, 20.0F).sound(SoundType.METAL).noOcclusion().lightLevel(s -> 4), Rarity.EPIC,
		(block, p) -> new de.militarymod.item.TooltipBlockItem(block, p, "long_radar", 3));
	public static final Block SATELLITE_TERMINAL = register("satellite_terminal", SatelliteTerminalBlock::new,
		BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(5.0F, 12.0F).sound(SoundType.METAL).lightLevel(s -> 7), Rarity.EPIC);
	public static final Block SUPPLY_TERMINAL = register("supply_terminal", SupplyTerminalBlock::new,
		BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).strength(3.0F, 8.0F).sound(SoundType.METAL).lightLevel(s -> 7), Rarity.UNCOMMON);
	public static final Block CATAPULT = register("catapult", CatapultBlock::new,
		BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(5.0F, 12.0F).sound(SoundType.METAL), Rarity.UNCOMMON);

	public static final Block SAM_SITE = register("sam_site", SamSiteBlock::new,
		BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).strength(5.0F, 12.0F).sound(SoundType.METAL).noOcclusion(), Rarity.EPIC);

	public static final Block CRAM = register("cram", CramBlock::new,
		BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(6.0F, 20.0F).sound(SoundType.METAL).noOcclusion(), Rarity.EPIC,
		(block, p) -> new de.militarymod.item.TooltipBlockItem(block, p, "cram", 3));

	public static final Block LANDMINE = register("landmine", LandmineBlock::new,
		BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(0.5F, 3.0F).sound(SoundType.METAL).noCollision().noOcclusion()
			.pushReaction(net.minecraft.world.level.material.PushReaction.POPPED), Rarity.UNCOMMON,
		(block, p) -> new de.militarymod.item.TooltipBlockItem(block, p, "landmine", 3));

	public static final Block CLAYMORE = register("claymore", ClaymoreBlock::new,
		BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).strength(0.5F, 3.0F).sound(SoundType.METAL).noCollision().noOcclusion()
			.pushReaction(net.minecraft.world.level.material.PushReaction.POPPED), Rarity.UNCOMMON,
		(block, p) -> new de.militarymod.item.TooltipBlockItem(block, p, "claymore", 3));
	public static final Block C4 = register("c4", C4Block::new,
		BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(0.5F, 3.0F).sound(SoundType.WOOL).noOcclusion()
			.pushReaction(net.minecraft.world.level.material.PushReaction.POPPED), Rarity.UNCOMMON,
		(block, p) -> new de.militarymod.item.TooltipBlockItem(block, p, "c4", 3));

	public static final BlockEntityType<AirDefenseBlockEntity> AIR_DEFENSE_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, MilitaryMod.id("air_defense"),
		new BlockEntityType<>(AirDefenseBlockEntity::new, Set.of(AIR_DEFENSE)));
	public static final BlockEntityType<IcbmComplexBlockEntity> ICBM_COMPLEX_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, MilitaryMod.id("icbm_complex"),
		new BlockEntityType<>(IcbmComplexBlockEntity::new, Set.of(ICBM_COMPLEX, MISSILE_SILO)));
	public static final BlockEntityType<SentryTurretBlockEntity> SENTRY_TURRET_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, MilitaryMod.id("sentry_turret"),
		new BlockEntityType<>(SentryTurretBlockEntity::new, Set.of(SENTRY_TURRET)));
	public static final BlockEntityType<RadarStationBlockEntity> RADAR_STATION_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, MilitaryMod.id("radar_station"),
		new BlockEntityType<>(RadarStationBlockEntity::new, Set.of(RADAR_STATION)));

	public static final BlockEntityType<LongRadarBlockEntity> LONG_RADAR_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, MilitaryMod.id("long_radar"),
		new BlockEntityType<>(LongRadarBlockEntity::new, Set.of(LONG_RADAR)));

	public static final BlockEntityType<CommandCenterBlockEntity> COMMAND_CENTER_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, MilitaryMod.id("command_center"),
		new BlockEntityType<>(CommandCenterBlockEntity::new, Set.of(COMMAND_CENTER)));

	public static final BlockEntityType<CramBlockEntity> CRAM_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, MilitaryMod.id("cram"),
		new BlockEntityType<>(CramBlockEntity::new, Set.of(CRAM)));

	public static final BlockEntityType<SamSiteBlockEntity> SAM_SITE_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, MilitaryMod.id("sam_site"),
		new BlockEntityType<>(SamSiteBlockEntity::new, Set.of(SAM_SITE)));

	private ModBlocks() {}

	private static Block register(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties, Rarity rarity) {
		return register(name, factory, properties, rarity, (block, p) -> new BlockItem(block, p));
	}

	private static Block register(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties, Rarity rarity,
		BiFunction<Block, Item.Properties, Item> itemFactory) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, MilitaryMod.id(name));
		Block block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
		ModItems.register(name, p -> itemFactory.apply(block, p), new Item.Properties().useBlockDescriptionPrefix().rarity(rarity));
		return block;
	}

	private static Block registerNoItem(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, MilitaryMod.id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
	}

	public static void init() {}
}
