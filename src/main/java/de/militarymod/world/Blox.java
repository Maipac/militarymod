package de.militarymod.world;

import de.militarymod.MilitaryMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;

/** Short names for the blocks and loot tables of the city builders. */
final class Blox {
	private Blox() {}

	static final int G = WorldLayout.SURFACE_Y + 1;

	static final ResourceKey<LootTable> HOME = loot("home");
	static final ResourceKey<LootTable> SHOP = loot("shop");
	static final ResourceKey<LootTable> OFFICE = loot("office");
	static final ResourceKey<LootTable> POLICE = loot("police");
	static final ResourceKey<LootTable> HOSPITAL = loot("hospital");
	static final ResourceKey<LootTable> WAREHOUSE = loot("warehouse");
	static final ResourceKey<LootTable> COMMAND = loot("command");

	static final BlockState AIR = Blocks.AIR.defaultBlockState();

	private static ResourceKey<LootTable> loot(String name) {
		return ResourceKey.create(Registries.LOOT_TABLE, MilitaryMod.id("chests/city_" + name));
	}

	static BlockState of(Block block) {
		return block.defaultBlockState();
	}

	static BlockState concrete(DyeColor color) {
		return Blocks.CONCRETE.pick(color).defaultBlockState();
	}

	static BlockState terracotta(DyeColor color) {
		return Blocks.DYED_TERRACOTTA.pick(color).defaultBlockState();
	}

	static BlockState glass(DyeColor color) {
		return Blocks.STAINED_GLASS.pick(color).defaultBlockState();
	}

	static BlockState glassPane(DyeColor color) {
		return Blocks.STAINED_GLASS_PANE.pick(color).defaultBlockState();
	}

	static BlockState wool(DyeColor color) {
		return Blocks.WOOL.pick(color).defaultBlockState();
	}

	static BlockState carpet(DyeColor color) {
		return Blocks.CARPET.pick(color).defaultBlockState();
	}

	/** Leaves that stay: hand planted trees have no log next to all of them. */
	static BlockState leaves(Block block) {
		return block.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
	}
}
