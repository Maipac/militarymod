package de.militarymod;

import net.fabricmc.fabric.api.gamerule.v1.GameRuleBuilder;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;

/** Game rules of the mod ({@code /gamerule militarymod:enemy_patrols false}). */
public final class ModGameRules {
	/** Whether armed enemy patrols roam the world from time to time. */
	public static final GameRule<Boolean> ENEMY_PATROLS = GameRuleBuilder.forBoolean(true)
		.category(GameRuleCategory.SPAWNING)
		.buildAndRegister(MilitaryMod.id("enemy_patrols"));

	/** Whether civilians walk the cities of the Militärwelt. */
	public static final GameRule<Boolean> CIVILIANS = GameRuleBuilder.forBoolean(true)
		.category(GameRuleCategory.SPAWNING)
		.buildAndRegister(MilitaryMod.id("civilians"));

	/**
	 * Whether a nuclear detonation (ICBM, guided nuclear bomb of the stealth bomber) tears a crater into the ground and
	 * scorches the land around it. When off, the blast still hurts everybody nearby but the world stays as it is.
	 */
	public static final GameRule<Boolean> NUKE_BLOCK_DAMAGE = GameRuleBuilder.forBoolean(true)
		.category(GameRuleCategory.MISC)
		.buildAndRegister(MilitaryMod.id("nuke_block_damage"));

	/**
	 * Whether the orbital laser and the kinetic rod of the combat satellites tear holes into the ground and start
	 * fires. When off, they still hurt everybody in their reach but the world stays as it is.
	 */
	public static final GameRule<Boolean> ORBITAL_BLOCK_DAMAGE = GameRuleBuilder.forBoolean(true)
		.category(GameRuleCategory.MISC)
		.buildAndRegister(MilitaryMod.id("orbital_block_damage"));

	/**
	 * Whether vehicles with a soldier at the wheel push over the trees in their way. Also needs {@code mob_griefing}.
	 */
	public static final GameRule<Boolean> UNITS_FELL_TREES = GameRuleBuilder.forBoolean(true)
		.category(GameRuleCategory.MOBS)
		.buildAndRegister(MilitaryMod.id("units_fell_trees"));

	/** Whether cities, bases and the other places rebuild what battle destroys there. */
	public static final GameRule<Boolean> REPAIR_PLACES = GameRuleBuilder.forBoolean(true)
		.category(GameRuleCategory.MISC)
		.buildAndRegister(MilitaryMod.id("repair_places"));

	/** How long it has to be quiet before the rebuilding starts, in seconds. */
	public static final GameRule<Integer> REPAIR_DELAY = GameRuleBuilder.forInteger(120)
		.range(0, 3600)
		.category(GameRuleCategory.MISC)
		.buildAndRegister(MilitaryMod.id("repair_delay_seconds"));

	/** Whether a player gets a team, some credits and basic equipment the first time they play in survival. */
	public static final GameRule<Boolean> STARTER_KIT = GameRuleBuilder.forBoolean(true)
		.category(GameRuleCategory.PLAYER)
		.buildAndRegister(MilitaryMod.id("starter_kit"));

	/** Whether the places taken limit how many soldiers a general may command in the Militärwelt. */
	public static final GameRule<Boolean> TROOP_LIMIT = GameRuleBuilder.forBoolean(true)
		.category(GameRuleCategory.PLAYER)
		.buildAndRegister(MilitaryMod.id("troop_limit"));

	private ModGameRules() {}

	public static void init() {}
}
