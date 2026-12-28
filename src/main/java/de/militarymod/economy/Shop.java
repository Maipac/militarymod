package de.militarymod.economy;

import static de.militarymod.item.ModItems.*;

import de.militarymod.block.ModBlocks;
import de.militarymod.block.SupplyTerminalBlock;
import de.militarymod.network.ShopPayloads;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

/**
 * What the supply terminal sells. The list is the same on client and server, so only the number of an offer travels between
 * them. Everything is for sale everywhere; only the price holds you back.
 */
public final class Shop {
	public enum Category {
		AMMO, BOMBS, MATERIAL, WEAPONS, SOLDIERS, LAND, AIR, SEA, DEFENCE, STRATEGIC;

		public String key() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	/** One line of the list: {@code count} pieces for {@code price} credits. */
	public record Offer(Category category, ItemLike item, int count, int price) {
		public ItemStack icon() {
			return new ItemStack(item);
		}
	}

	private static List<Offer> offers;
	private static List<Offer> building;
	private static Category section;

	private Shop() {}

	public static synchronized List<Offer> offers() {
		if (offers == null) {
			building = new ArrayList<>();
			fill();
			offers = List.copyOf(building);
			building = null;
		}
		return offers;
	}

	private static void section(Category category) {
		section = category;
	}

	private static void sell(ItemLike item, int count, int price) {
		building.add(new Offer(section, item, count, price));
	}

	private static void fill() {
		section(Category.AMMO);
		sell(BULLET_9MM, 32, 15);
		sell(BULLET_556, 32, 20);
		sell(BULLET_50BMG, 16, 30);
		sell(SHOTGUN_SHELL, 16, 20);
		sell(RAILGUN_SLUG, 8, 60);
		sell(PISTOL_MAGAZINE, 1, 5);
		sell(SMG_MAGAZINE, 1, 8);
		sell(RIFLE_MAGAZINE, 1, 8);
		sell(SNIPER_MAGAZINE, 1, 8);
		sell(MINIGUN_BELT, 1, 20);
		sell(GRENADE, 4, 30);
		sell(FLASHBANG, 4, 30);
		sell(SMOKE_GRENADE, 4, 20);
		sell(ROCKET, 4, 60);
		sell(GUIDED_MISSILE, 2, 80);
		sell(TANK_SHELL, 8, 80);
		sell(AP_SHELL, 8, 120);
		sell(MORTAR_SHELL, 8, 60);
		sell(SMOKE_MORTAR_SHELL, 8, 40);
		sell(HOWITZER_SHELL, 8, 120);
		sell(ARTILLERY_ROCKET, 8, 120);
		sell(BOFORS_SHELL, 16, 80);

		section(Category.BOMBS);
		sell(AIRCRAFT_BOMB, 4, 100);
		sell(INCENDIARY_BOMB, 2, 100);
		sell(BUNKER_BUSTER, 1, 120);
		sell(GIANT_BOMB, 1, 150);
		sell(AIM_9, 2, 100);
		sell(AIM_120, 2, 160);
		sell(SAM_MISSILE, 4, 160);
		sell(INTERCEPTOR, 4, 120);
		sell(TORPEDO, 2, 100);
		sell(SEA_MINE, 2, 80);

		section(Category.MATERIAL);
		sell(STEEL_INGOT, 8, 40);
		sell(ELECTRONICS, 4, 60);
		sell(GUN_BARREL, 2, 25);
		sell(GUN_MECHANISM, 1, 20);
		sell(Items.GUNPOWDER, 16, 40);
		sell(Items.TNT, 4, 40);
		sell(Items.IRON_INGOT, 16, 40);
		sell(Items.IRON_BLOCK, 4, 90);
		sell(Items.COPPER_INGOT, 16, 20);
		sell(Items.REDSTONE, 16, 20);
		sell(Items.QUARTZ, 16, 50);
		sell(Items.COAL, 16, 20);
		sell(Items.BREAD, 16, 20);
		sell(Items.COOKED_BEEF, 8, 20);
		sell(Items.GOLDEN_APPLE, 1, 40);

		section(Category.WEAPONS);
		sell(PISTOL, 1, 60);
		sell(SMG, 1, 120);
		sell(SHOTGUN, 1, 150);
		sell(ASSAULT_RIFLE, 1, 200);
		sell(SPECIAL_CARBINE, 1, 350);
		sell(SNIPER_RIFLE, 1, 350);
		sell(ROCKET_LAUNCHER, 1, 400);
		sell(GRENADE_LAUNCHER, 1, 400);
		sell(GUIDED_MISSILE_LAUNCHER, 1, 700);
		sell(MINIGUN, 1, 800);
		sell(RAILGUN, 1, 1200);
		sell(RIOT_SHIELD, 1, 80);
		sell(COMBAT_HELMET, 1, 150);
		sell(KEVLAR_VEST, 1, 250);
		sell(NIGHT_VISION_GOGGLES, 1, 200);
		sell(ModBlocks.LANDMINE, 4, 60);
		sell(ModBlocks.CLAYMORE, 4, 80);
		sell(ModBlocks.C4, 4, 100);
		sell(DETONATOR, 1, 40);
		sell(PARACHUTE_PACK, 1, 40);
		sell(TEAM_BADGE, 1, 20);
		sell(TARGET_DESIGNATOR, 1, 60);
		sell(TARGET_MEMORY, 1, 60);
		sell(COMMAND_TABLET, 1, 150);
		sell(ARTILLERY_RADIO, 1, 500);

		section(Category.SOLDIERS);
		sell(SOLDIER_RIFLEMAN, 1, 100);
		sell(SOLDIER_MEDIC, 1, 120);
		sell(SOLDIER_GUNNER, 1, 130);
		sell(SOLDIER_SNIPER, 1, 180);
		sell(SOLDIER_BREACHER, 1, 250);
		sell(SOLDIER_COMMANDO, 1, 300);
		sell(SOLDIER_HEAVY, 1, 350);
		sell(SOLDIER_RAILGUNNER, 1, 450);
		sell(STRIKE_TEAM_CALL, 1, 1500);

		section(Category.LAND);
		sell(RECON_JEEP, 1, 300);
		sell(TROOP_CARRIER, 1, 500);
		sell(COMMAND_VEHICLE, 1, 600);
		sell(TANK, 1, 1200);
		sell(TANK_DESTROYER, 1, 1200);
		sell(ANTI_AIR_VEHICLE, 1, 1000);
		sell(MISSILE_DEFENSE_VEHICLE, 1, 1000);
		sell(SELF_PROPELLED_HOWITZER, 1, 1200);
		sell(MISSILE_TRUCK, 1, 1800);
		sell(MORTAR, 1, 300);
		sell(HOWITZER, 1, 700);

		section(Category.AIR);
		sell(RECON_DRONE, 1, 150);
		sell(KAMIKAZE_DRONE, 1, 200);
		sell(FALCON_DRONE, 1, 300);
		sell(SPY_PLANE, 1, 1200);
		sell(TRANSPORT_PLANE, 1, 1500);
		sell(FIGHTER_JET, 1, 1800);
		sell(ATTACK_HELICOPTER, 1, 2000);
		sell(STRIKE_JET, 1, 2500);
		sell(WARTHOG, 1, 2500);
		sell(GUNSHIP, 1, 3500);
		sell(RAPTOR, 1, 3500);
		sell(HEAVY_BOMBER, 1, 3500);
		sell(STEALTH_BOMBER, 1, 8000);

		section(Category.SEA);
		sell(SPEEDBOAT, 1, 300);
		sell(ASW_BOAT, 1, 1200);
		sell(DESTROYER, 1, 2500);
		sell(MISSILE_CRUISER, 1, 3500);
		sell(SUBMARINE, 1, 5000);
		sell(AIRCRAFT_CARRIER, 1, 5000);
		sell(CARRIER_SHIP, 1, 6000);

		section(Category.DEFENCE);
		sell(ModBlocks.SENTRY_TURRET, 1, 400);
		sell(ModBlocks.SAM_SITE, 1, 900);
		sell(ModBlocks.AIR_DEFENSE, 1, 900);
		sell(ModBlocks.CRAM, 1, 1000);
		sell(ModBlocks.RADAR_STATION, 1, 500);
		sell(ModBlocks.LONG_RADAR, 1, 1200);
		sell(ModBlocks.CATAPULT, 1, 100);
		sell(ModBlocks.SUPPLY_TERMINAL, 1, 50);

		section(Category.STRATEGIC);
		sell(ModBlocks.SATELLITE_TERMINAL, 1, 600);
		sell(ModBlocks.LAUNCH_PAD, 1, 800);
		sell(ModBlocks.COMMAND_CENTER, 1, 2000);
		sell(ModBlocks.MISSILE_SILO, 1, 3000);
		sell(ModBlocks.ICBM_COMPLEX, 1, 5000);
		sell(CRUISE_MISSILE, 1, 400);
		sell(BALLISTIC_MISSILE, 1, 900);
		sell(ICBM, 1, 4000);
		sell(NUCLEAR_WARHEAD, 1, 5000);
		sell(GUIDED_NUKE, 1, 6000);
		sell(SPY_SATELLITE, 1, 2000);
		sell(ASAT_MISSILE, 1, 2000);
		sell(WEAPON_SATELLITE, 1, 5000);
		sell(SPACE_STATION, 1, 8000);
	}

	// ------------------------------------------------------------------ the server side of the terminal

	static void init() {
		ShopPayloads.register();
		ServerPlayNetworking.registerGlobalReceiver(ShopPayloads.Act.TYPE, (payload, context) -> handle(context.player(), payload));
	}

	private static void handle(ServerPlayer player, ShopPayloads.Act act) {
		if (player.isSpectator() || !player.isAlive() || !SupplyTerminalBlock.usable(player, act.pos())) {
			return;
		}
		if (act.action() == ShopPayloads.BUY && act.offer() >= 0 && act.offer() < offers().size()) {
			buy(player, act.pos(), offers().get(act.offer()), act.times() == 5 ? 5 : 1);
		}
		send(player, act.pos(), false);
	}

	private static void buy(ServerPlayer player, BlockPos pos, Offer offer, int times) {
		long cost = (long) offer.price() * times;
		boolean free = player.isCreative();
		if (!free && !Treasury.get(player.level().getServer()).spend(Economy.account(player), cost)) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.too_poor", cost).withStyle(ChatFormatting.RED));
			player.level().playSound(null, pos, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.8F, 0.6F);
			return;
		}
		int left = offer.count() * times;
		Component name = offer.icon().getHoverName();
		player.sendOverlayMessage(Component.translatable("message.militarymod.bought", left, name, free ? 0 : cost)
			.withStyle(ChatFormatting.GREEN));
		while (left > 0) {
			ItemStack stack = offer.icon();
			stack.setCount(Math.min(left, stack.getMaxStackSize()));
			left -= stack.getCount();
			// what does not fit into the inventory lands at the buyer's feet
			if (!player.getInventory().add(stack) || !stack.isEmpty()) {
				player.spawnAtLocation(player.level(), stack);
			}
		}
		player.level().playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.6F, 1.4F);
	}

	/** Tells the client how the war chest stands; {@code open} also opens the terminal. */
	public static void send(ServerPlayer player, BlockPos pos, boolean open) {
		var server = player.level().getServer();
		var team = Economy.account(player);
		Economy.Income income = Economy.income(server, team);
		ServerPlayNetworking.send(player, new ShopPayloads.State(pos, open, Treasury.get(server).balance(team), income.perDay(),
			income.places(), Economy.secondsToPayday(server), player.isCreative()));
	}
}
