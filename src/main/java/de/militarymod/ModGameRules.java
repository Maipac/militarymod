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

	private ModGameRules() {}

	public static void init() {}
}
