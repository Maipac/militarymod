package de.militarymod.structure;

import de.militarymod.MilitaryMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.storage.loot.LootTable;

/** The loot tables of the chests at airports, harbours, naval bases and islands (the same ones the cities and bases use). */
final class SiteLoot {
	private SiteLoot() {}

	static final ResourceKey<LootTable> MILITARY = BasePiece.LOOT;
	static final ResourceKey<LootTable> SHOP = loot("shop");
	static final ResourceKey<LootTable> OFFICE = loot("office");
	static final ResourceKey<LootTable> WAREHOUSE = loot("warehouse");
	static final ResourceKey<LootTable> COMMAND = loot("command");
	static final ResourceKey<LootTable> HOME = loot("home");

	private static ResourceKey<LootTable> loot(String name) {
		return ResourceKey.create(Registries.LOOT_TABLE, MilitaryMod.id("chests/city_" + name));
	}
}
