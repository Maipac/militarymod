#!/usr/bin/env python3
"""Generates one recipe-unlock advancement for every recipe of Military Arsenal.

Like in vanilla, a recipe shows up in the recipe book as soon as the player holds a signature
ingredient of it (criterion has_<item>), or when it is granted otherwise (criterion has_the_recipe).

The recipe files in data/militarymod/recipe are the source of truth, so run this script again
after adding or changing a recipe. The signature ingredient is picked automatically:
  * recipes with an end-game ingredient (GATES: Nether star, netherite, ender eye, phantom membrane)
    unlock only when the player holds that item, so they do not spoil the late game early on.
  * other recipes with mod ingredients unlock on the mod ingredient(s) of the highest tier
    (tier 1 = made from vanilla items only, tier 2 = needs a tier-1 item, ...), so the tech tree
    opens up step by step: steel -> barrel/mechanism -> pistol, ballistic missile -> ICBM, ...
  * recipes with vanilla ingredients only unlock on their rarest ingredient (see RARITY).
"""
import glob
import json
import os

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'data')
NS = 'militarymod'
RECIPES = os.path.join(ROOT, NS, 'recipe')
ADVANCEMENTS = os.path.join(ROOT, NS, 'advancement', 'recipes')

# End-game ingredients, rarest first: a recipe that contains one of them unlocks on that item alone.
GATES = ['minecraft:nether_star', 'minecraft:netherite_ingot', 'minecraft:netherite_scrap', 'minecraft:ender_eye',
         'minecraft:phantom_membrane']

# Rarest first. Only used for recipes that have no mod ingredient at all.
RARITY = ['minecraft:nether_star', 'minecraft:netherite_ingot', 'minecraft:netherite_scrap', 'minecraft:ender_eye',
          'minecraft:diamond', 'minecraft:phantom_membrane', 'minecraft:golden_apple', 'minecraft:quartz',
          'minecraft:tnt', 'minecraft:blaze_powder', 'minecraft:fire_charge', 'minecraft:gunpowder',
          'minecraft:lightning_rod', 'minecraft:copper_ingot', 'minecraft:redstone', 'minecraft:iron_ingot']


def ingredient_ids(recipe):
    """All distinct ingredient ids of a recipe, in the order they appear."""
    kind = recipe['type'].replace('minecraft:', '')
    if kind == 'crafting_shaped':
        values = [recipe['key'][c] for row in recipe['pattern'] for c in row if c != ' ']
    elif kind == 'crafting_transmute':
        values = [recipe['input'], recipe['material']]
    elif kind == 'crafting_shapeless':
        values = recipe['ingredients']
    else:  # smelting, blasting, ...
        values = [recipe['ingredient']]
    out = []
    for v in values:
        if not isinstance(v, str):
            raise ValueError(f'unsupported ingredient {v!r}')
        if v not in out:
            out.append(v)
    return out


def main():
    recipes = {}
    for path in sorted(glob.glob(os.path.join(RECIPES, '*.json'))):
        name = os.path.basename(path)[:-5]
        with open(path, encoding='utf-8') as f:
            recipes[f'{NS}:{name}'] = json.load(f)

    ingredients = {rid: ingredient_ids(r) for rid, r in recipes.items()}
    tiers = {}

    def tier(rid):
        if rid not in tiers:
            tiers[rid] = 1 + max([tier(i) for i in ingredients[rid] if i in recipes] or [0])
        return tiers[rid]

    count = 0
    for rid, recipe in sorted(recipes.items()):
        mod = [i for i in ingredients[rid] if i in recipes]
        gates = [i for i in GATES if i in ingredients[rid]]
        if gates:
            triggers = gates[:1]
        elif mod:
            top = max(tier(i) for i in mod)
            triggers = [i for i in mod if tier(i) == top]
        else:
            ranked = [i for i in RARITY if i in ingredients[rid]]
            triggers = ranked[:1] or ingredients[rid][:1]

        name = rid.split(':')[1]
        criteria = {}
        for item in triggers:
            key = 'has_' + item.split(':')[1]
            criteria[key] = {
                'trigger': 'minecraft:inventory_changed',
                'conditions': {'items': [{'items': item}]},
            }
        criteria['has_the_recipe'] = {
            'trigger': 'minecraft:recipe_unlocked',
            'conditions': {'recipes': rid},
        }
        advancement = {
            'parent': 'minecraft:recipes/root',
            'criteria': criteria,
            'requirements': [['has_the_recipe'] + [k for k in criteria if k != 'has_the_recipe']],
            'rewards': {'recipes': [rid]},
        }

        category = recipe.get('category', 'misc')
        out = os.path.join(ADVANCEMENTS, category, name + '.json')
        os.makedirs(os.path.dirname(out), exist_ok=True)
        with open(out, 'w', encoding='utf-8') as f:
            json.dump(advancement, f, indent=2, ensure_ascii=False)
            f.write('\n')
        count += 1
        print(f'{name:24} <- {", ".join(t.split(":")[1] for t in triggers)}')
    print(f'{count} advancements written to {os.path.normpath(ADVANCEMENTS)}')


if __name__ == '__main__':
    main()
