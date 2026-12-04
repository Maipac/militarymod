package de.militarymod.block;

import de.militarymod.MilitaryMod;
import de.militarymod.item.ModItems;
import java.util.Set;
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

	public static final BlockEntityType<CommandCenterBlockEntity> COMMAND_CENTER_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, MilitaryMod.id("command_center"),
		new BlockEntityType<>(CommandCenterBlockEntity::new, Set.of(COMMAND_CENTER)));

	private ModBlocks() {}

	private static Block register(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties, Rarity rarity) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, MilitaryMod.id(name));
		Block block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
		ModItems.register(name, p -> new BlockItem(block, p), new Item.Properties().useBlockDescriptionPrefix().rarity(rarity));
		return block;
	}

	public static void init() {}
}
