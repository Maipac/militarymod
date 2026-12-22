"""Data files of the "Militärwelt": world preset, city biome, city loot tables and texts."""
import json
import os

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources")
DATA = os.path.join(ROOT, "data")


def write(path, content):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(content, f, indent=2, ensure_ascii=False)
        f.write("\n")


# ------------------------------------------------------------------ world type

write(os.path.join(DATA, "militarymod", "worldgen", "world_preset", "military_world.json"), {
    "dimensions": {
        "minecraft:overworld": {
            "type": "minecraft:overworld",
            "generator": {"type": "militarymod:military", "biome_source": {"type": "militarymod:military"}},
        },
        "minecraft:the_nether": {
            "type": "minecraft:the_nether",
            "generator": {
                "type": "minecraft:noise",
                "biome_source": {"type": "minecraft:multi_noise", "preset": "minecraft:nether"},
                "settings": "minecraft:nether",
            },
        },
        "minecraft:the_end": {
            "type": "minecraft:the_end",
            "generator": {"type": "minecraft:noise", "biome_source": {"type": "minecraft:the_end"}, "settings": "minecraft:end"},
        },
    }
})
write(os.path.join(DATA, "minecraft", "tags", "worldgen", "world_preset", "normal.json"),
      {"replace": False, "values": ["militarymod:military_world"]})

# ------------------------------------------------------------------ city biome: no monsters, no plants, only ores

ORES = ["minecraft:" + name for name in (
    "ore_dirt", "ore_gravel", "ore_granite_upper", "ore_granite_lower", "ore_diorite_upper", "ore_diorite_lower",
    "ore_andesite_upper", "ore_andesite_lower", "ore_tuff", "ore_coal_upper", "ore_coal_lower", "ore_iron_upper",
    "ore_iron_middle", "ore_iron_small", "ore_gold", "ore_gold_lower", "ore_redstone", "ore_redstone_lower",
    "ore_diamond", "ore_diamond_medium", "ore_diamond_large", "ore_diamond_buried", "ore_lapis", "ore_lapis_buried",
    "ore_copper")]
write(os.path.join(DATA, "militarymod", "worldgen", "biome", "city.json"), {
    "attributes": {
        "minecraft:gameplay/natural_mob_spawns": {
            "argument": {"spawn_costs": {}, "spawns_by_category": {
                "ambient": [], "axolotls": [], "creature": [], "misc": [], "monster": [],
                "underground_water_creature": [], "water_ambient": [], "water_creature": []}},
            "modifier": "overlay",
        },
        "minecraft:visual/sky_color": "#78a7ff",
    },
    "carvers": [],
    "downfall": 0.4,
    "effects": {"water_color": "#3f76e4"},
    "features": [[], [], [], [], [], [], ORES],
    "has_precipitation": True,
    "temperature": 0.8,
})
write(os.path.join(DATA, "minecraft", "tags", "worldgen", "biome", "is_overworld.json"),
      {"replace": False, "values": ["militarymod:city"]})


# ------------------------------------------------------------------ loot

def item(name, weight, low=1, high=1):
    entry = {"type": "minecraft:item", "name": name if ":" in name else "militarymod:" + name, "weight": weight}
    if high > 1:
        entry["functions"] = [{"function": "minecraft:set_count",
                               "count": {"type": "minecraft:uniform", "min": low, "max": high}}]
    return entry


def table(name, low, high, entries):
    write(os.path.join(DATA, "militarymod", "loot_table", "chests", "city_" + name + ".json"), {
        "type": "minecraft:chest",
        "random_sequence": "militarymod:chests/city_" + name,
        "pools": [{"rolls": {"type": "minecraft:uniform", "min": low, "max": high}, "bonus_rolls": 0, "entries": entries}],
    })


table("home", 3, 7, [
    item("minecraft:bread", 12, 1, 4), item("minecraft:apple", 8, 1, 3), item("minecraft:cooked_chicken", 5, 1, 3),
    item("minecraft:book", 5, 1, 3), item("minecraft:paper", 4, 1, 6), item("minecraft:iron_ingot", 4, 1, 3),
    item("minecraft:emerald", 3, 1, 3), item("minecraft:torch", 6, 2, 8), item("minecraft:string", 3, 1, 4),
    item("minecraft:clock", 1), item("bullet_9mm", 3, 4, 12), item("pistol", 1),
])
table("shop", 5, 9, [
    item("minecraft:bread", 10, 2, 8), item("minecraft:apple", 8, 2, 6), item("minecraft:cooked_beef", 6, 2, 5),
    item("minecraft:carrot", 6, 2, 8), item("minecraft:baked_potato", 6, 2, 8), item("minecraft:sweet_berries", 4, 2, 8),
    item("minecraft:sugar", 3, 1, 4), item("minecraft:glass_bottle", 3, 1, 4), item("minecraft:coal", 4, 2, 8),
    item("minecraft:iron_ingot", 3, 1, 4), item("minecraft:golden_carrot", 2, 1, 3), item("parachute_pack", 1),
])
table("office", 3, 6, [
    item("minecraft:paper", 10, 2, 12), item("minecraft:book", 7, 1, 4), item("minecraft:map", 3), item("minecraft:compass", 2),
    item("minecraft:gold_ingot", 3, 1, 3), item("minecraft:emerald", 4, 1, 4), item("minecraft:redstone", 5, 2, 8),
    item("electronics", 5, 1, 3), item("target_memory", 1),
])
table("police", 6, 10, [
    item("bullet_9mm", 14, 16, 40), item("shotgun_shell", 8, 6, 18), item("pistol_magazine", 8, 1, 3),
    item("smg_magazine", 6, 1, 3), item("pistol", 6), item("smg", 3), item("shotgun", 3), item("smoke_grenade", 5, 1, 3),
    item("grenade", 3, 1, 2), item("minecraft:iron_chestplate", 2), item("minecraft:iron_helmet", 2), item("minecraft:shield", 2),
    item("team_badge", 1),
])
table("hospital", 4, 8, [
    item("minecraft:golden_apple", 5, 1, 2), item("minecraft:glistering_melon_slice", 4, 1, 4), item("minecraft:sugar", 4, 2, 6),
    item("minecraft:glass_bottle", 6, 1, 4), item("minecraft:paper", 5, 2, 8), item("minecraft:white_wool", 5, 1, 4),
    item("minecraft:bread", 6, 2, 6), item("soldier_medic", 2),
])
table("warehouse", 5, 9, [
    item("steel_ingot", 10, 2, 8), item("minecraft:iron_ingot", 8, 2, 8), item("gun_barrel", 4, 1, 2),
    item("gun_mechanism", 4, 1, 2), item("electronics", 5, 1, 4), item("minecraft:coal", 6, 4, 12),
    item("minecraft:copper_ingot", 6, 2, 8), item("minecraft:gunpowder", 7, 2, 8), item("minecraft:redstone", 5, 2, 10),
    item("minecraft:diamond", 1, 1, 2),
])
table("command", 10, 14, [
    item("bullet_556", 10, 32, 64), item("bullet_50bmg", 7, 12, 32), item("rifle_magazine", 6, 2, 4),
    item("assault_rifle", 4), item("sniper_rifle", 2), item("rocket_launcher", 2), item("rocket", 6, 2, 6),
    item("grenade", 5, 2, 5), item("artillery_radio", 1), item("target_designator", 1), item("minecraft:diamond", 4, 1, 4),
    item("minecraft:golden_apple", 3, 1, 3), item("recon_drone", 1), item("soldier_rifleman", 3),
])

# ------------------------------------------------------------------ texts

TEXTS = {
    "de_de": {
        "generator.militarymod.military_world": "Militärwelt",
        "biome.militarymod.city": "Stadt",
        "city.militarymod.kind.metropolis": "Großstadt",
        "city.militarymod.kind.city": "Stadt",
        "city.militarymod.kind.town": "Kleinstadt",
        "message.militarymod.city_occupied": "%s - vom Feind besetzt! Halte die Kommandozentrale",
        "message.militarymod.city_freed": "%s - befreit",
        "message.militarymod.siege_defenders": "%1$s: noch %2$s Feinde an der Kommandozentrale",
        "message.militarymod.siege_hold": "%s wird befreit - halte die Stellung!",
        "message.militarymod.siege_won": "Die Stadt ist befreit!",
        "message.militarymod.city_liberated": "%2$s hat %1$s befreit!",
        "message.militarymod.city_list": "Städte in deiner Nähe:",
        "message.militarymod.places_list": "Besondere Orte in deiner Nähe:",
        "message.militarymod.places_none": "Nichts in der Nähe gefunden.",
        "site.militarymod.airport": "Flughafen",
        "site.militarymod.airbase": "Luftwaffenstützpunkt",
        "site.militarymod.harbor": "Hafen",
        "site.militarymod.navy": "Marinebasis",
        "site.militarymod.island_tropical": "Tropeninsel",
        "site.militarymod.island_lighthouse": "Leuchtturminsel",
        "site.militarymod.island_military": "Festungsinsel",
        "site.militarymod.island_airstrip": "Flugfeldinsel",
        "message.militarymod.city_line": "%1$s (%2$s): %3$s m nach %4$s, bei x=%5$s z=%6$s",
        "message.militarymod.city_tag_occupied": "[besetzt]",
        "message.militarymod.city_wrong_world": "Städte gibt es nur in der Oberwelt einer Militärwelt (Welttyp beim Erstellen wählen).",
    },
    "en_us": {
        "generator.militarymod.military_world": "Military World",
        "biome.militarymod.city": "City",
        "city.militarymod.kind.metropolis": "Metropolis",
        "city.militarymod.kind.city": "City",
        "city.militarymod.kind.town": "Town",
        "message.militarymod.city_occupied": "%s - held by the enemy! Take the command post",
        "message.militarymod.city_freed": "%s - liberated",
        "message.militarymod.siege_defenders": "%1$s: %2$s enemies left at the command post",
        "message.militarymod.siege_hold": "Liberating %s - hold your ground!",
        "message.militarymod.siege_won": "The city is free!",
        "message.militarymod.city_liberated": "%2$s has liberated %1$s!",
        "message.militarymod.city_list": "Cities near you:",
        "message.militarymod.places_list": "Special places near you:",
        "message.militarymod.places_none": "Nothing found nearby.",
        "site.militarymod.airport": "Airport",
        "site.militarymod.airbase": "Air Force Base",
        "site.militarymod.harbor": "Harbour",
        "site.militarymod.navy": "Naval Base",
        "site.militarymod.island_tropical": "Tropical Island",
        "site.militarymod.island_lighthouse": "Lighthouse Island",
        "site.militarymod.island_military": "Fortress Island",
        "site.militarymod.island_airstrip": "Airstrip Island",
        "message.militarymod.city_line": "%1$s (%2$s): %3$s m %4$s, at x=%5$s z=%6$s",
        "message.militarymod.city_tag_occupied": "[occupied]",
        "message.militarymod.city_wrong_world": "There are only cities in the overworld of a Military World (pick the world type when creating).",
    },
}
for language, texts in TEXTS.items():
    path = os.path.join(ROOT, "assets", "militarymod", "lang", language + ".json")
    with open(path, encoding="utf-8") as f:
        current = json.load(f)
    current.update(texts)
    write(path, current)
