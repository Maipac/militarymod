package de.militarymod.economy;

import de.militarymod.entity.ConvoyVehicleEntity;
import de.militarymod.entity.GeneralEntity;
import de.militarymod.entity.SoldierEntity;
import de.militarymod.entity.TankEntity;
import de.militarymod.item.ModItems;
import de.militarymod.team.Team;
import de.militarymod.team.Teams;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** What a defeated foe leaves behind: some ammunition on the ground and a few credits for the winner's war chest. */
final class Spoils {
	private Spoils() {}

	static void init() {
		ServerLivingEntityEvents.AFTER_DEATH.register(Spoils::fallen);
	}

	private static void fallen(LivingEntity victim, DamageSource source) {
		if (!(victim.level() instanceof ServerLevel level)
			|| !(victim instanceof SoldierEntity || victim instanceof TankEntity || victim instanceof ConvoyVehicleEntity)) {
			return;
		}
		Team loser = Teams.of(victim);
		Entity killer = source.getEntity();
		Team winner = killer instanceof ServerPlayer player ? Economy.account(player) : Teams.of(killer);
		if (loser == null || winner == null || winner == loser) {
			return;
		}
		int credits;
		if (victim instanceof GeneralEntity) {
			credits = 3000;
		} else if (victim instanceof SoldierEntity soldier) {
			credits = switch (soldier.role()) {
				case RIFLEMAN, GUNNER, MEDIC -> 10;
				case SNIPER -> 15;
				case COMMANDO, BREACHER, HEAVY, RAILGUNNER -> 30;
			};
			switch (soldier.role()) {
				case RIFLEMAN -> drop(level, victim, ModItems.BULLET_556, 6, 12);
				case GUNNER -> drop(level, victim, ModItems.BULLET_9MM, 8, 16);
				case SNIPER -> drop(level, victim, ModItems.BULLET_50BMG, 2, 4);
				case MEDIC -> drop(level, victim, ModItems.BULLET_9MM, 6, 10);
				case COMMANDO -> drop(level, victim, ModItems.BULLET_556, 8, 14);
				case BREACHER -> drop(level, victim, ModItems.SHOTGUN_SHELL, 3, 6);
				case HEAVY -> drop(level, victim, ModItems.BULLET_556, 12, 24);
				case RAILGUNNER -> drop(level, victim, ModItems.RAILGUN_SLUG, 1, 2);
			}
		} else if (victim instanceof TankEntity) {
			credits = 150;
			salvage(drop(level, victim, ModItems.TANK_SHELL, 2, 4));
		} else {
			credits = 75;
			salvage(drop(level, victim, ModItems.BULLET_556, 16, 32));
		}
		Treasury treasury = Treasury.get(level.getServer());
		treasury.add(winner, credits);
		if (killer instanceof ServerPlayer player) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.spoils", credits, treasury.balance(winner))
				.withStyle(ChatFormatting.GOLD));
		}
	}

	private static @Nullable ItemEntity drop(ServerLevel level, LivingEntity victim, Item item, int least, int most) {
		return victim.spawnAtLocation(level, new ItemStack(item, least + victim.getRandom().nextInt(most - least + 1)));
	}

	/** A wrecked vehicle blows up right after this: its ammunition has to come through that. */
	private static void salvage(@Nullable ItemEntity item) {
		if (item != null) {
			item.setPermanentlyInvulnerable(true);
		}
	}
}
