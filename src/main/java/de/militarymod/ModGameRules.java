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

	private ModGameRules() {}

	public static void init() {}
}
