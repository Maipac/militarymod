package de.militarymod.client;

import com.mojang.blaze3d.platform.InputConstants;
import de.militarymod.MilitaryMod;
import de.militarymod.entity.ModEntities;
import de.militarymod.entity.MissileTruckEntity;
import de.militarymod.entity.TankEntity;
import de.militarymod.missile.MissileType;
import de.militarymod.item.GunItem;
import de.militarymod.item.LauncherItem;
import de.militarymod.item.MagazineItem;
import de.militarymod.item.AmmoHelper;
import de.militarymod.ModComponents;
import de.militarymod.network.ModNetworking;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.world.item.ItemStack;

public class MilitaryModClient implements ClientModInitializer {
	public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(MilitaryMod.id("keys"));
	public static KeyMapping reloadKey;

	@Override
	public void onInitializeClient() {
		reloadKey = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.militarymod.reload", InputConstants.Type.KEYBOARD, InputConstants.KEY_R, CATEGORY));

		EntityRendererRegistry.register(ModEntities.ROCKET, ctx -> new ThrownItemRenderer<>(ctx, 1.25F, true));
		EntityRendererRegistry.register(ModEntities.GUIDED_MISSILE, ctx -> new ThrownItemRenderer<>(ctx, 1.25F, true));
		EntityRendererRegistry.register(ModEntities.ARTILLERY_ROCKET, ctx -> new ThrownItemRenderer<>(ctx, 1.5F, true));
		EntityRendererRegistry.register(ModEntities.TANK_SHELL, ctx -> new ThrownItemRenderer<>(ctx, 1.0F, true));
		EntityRendererRegistry.register(ModEntities.GRENADE, ctx -> new ThrownItemRenderer<>(ctx, 0.75F, false));
		ModelLayerRegistry.registerModelLayer(TankModel.LAYER, TankModel::createLayer);
		EntityRendererRegistry.register(ModEntities.TANK, TankRenderer::new);
		ModelLayerRegistry.registerModelLayer(MissileModel.LAYER, MissileModel::createLayer);
		EntityRendererRegistry.register(ModEntities.LONG_RANGE_MISSILE, MissileRenderer::new);
		EntityRendererRegistry.register(ModEntities.INTERCEPTOR, InterceptorRenderer::new);
		ModelLayerRegistry.registerModelLayer(TruckModel.LAYER, TruckModel::createLayer);
		EntityRendererRegistry.register(ModEntities.MISSILE_TRUCK, TruckRenderer::new);
		net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(de.militarymod.block.ModBlocks.ICBM_COMPLEX_ENTITY, IcbmComplexRenderer::new);

		ClientPlayNetworking.registerGlobalReceiver(ModNetworking.OpenConsolePayload.TYPE, (payload, context) ->
			context.client().gui.setScreen(new CommandCenterScreen(payload)));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (reloadKey.consumeClick()) {
				if (client.player != null) {
					ClientPlayNetworking.send(ModNetworking.ReloadPayload.INSTANCE);
				}
			}
		});

		// Missile truck: left-click opens the fire control.
		ClientTickEvents.START_CLIENT_TICK.register(client -> {
			if (client.player == null || client.gui.screen() != null || !(client.player.getVehicle() instanceof MissileTruckEntity)) {
				return;
			}
			boolean open = false;
			while (client.options.keyAttack.consumeClick()) {
				open = true;
			}
			if (open) {
				ClientPlayNetworking.send(ModNetworking.TruckConsolePayload.INSTANCE);
			}
		});

		// Tank cannon: read the attack key at the START of the tick, before vanilla consumes the click.
		ClientTickEvents.START_CLIENT_TICK.register(client -> {
			if (client.player == null || client.gui.screen() != null || !(client.player.getVehicle() instanceof TankEntity)) {
				return;
			}
			boolean fire = false;
			while (client.options.keyAttack.consumeClick()) {
				fire = true;
			}
			if (fire || client.options.keyAttack.isDown()) {
				ClientPlayNetworking.send(ModNetworking.TankFirePayload.INSTANCE);
			}
		});

		HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, MilitaryMod.id("ammo_hud"), (graphics, delta) -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player == null) {
				return;
			}
			net.minecraft.network.chat.Component text = null;
			int color = 0xFFFFFFFF;
			ItemStack held = mc.player.getMainHandItem();
			boolean vehicle = mc.player.getVehicle() instanceof TankEntity || mc.player.getVehicle() instanceof MissileTruckEntity;
			if (mc.player.getVehicle() instanceof MissileTruckEntity truck) {
				text = net.minecraft.network.chat.Component.translatable("hud.militarymod.truck",
					slotName(truck.slot(0)), slotName(truck.slot(1)), (int) truck.getHealth(), (int) truck.getMaxHealth());
				color = 0xFFE0C040;
			} else if (mc.player.getVehicle() instanceof TankEntity tank) {
				int shells = mc.player.getAbilities().instabuild ? -1 : AmmoHelper.count(mc.player, de.militarymod.item.ModItems.TANK_SHELL);
				text = net.minecraft.network.chat.Component.translatable("hud.militarymod.tank", shells < 0 ? "∞" : String.valueOf(shells), (int) tank.getHealth(), (int) tank.getMaxHealth(), Math.max(0, tank.getFireCooldown() / 20 + (tank.getFireCooldown() > 0 ? 1 : 0)));
				color = 0xFFE0C040;
			} else if (held.getItem() instanceof GunItem gun) {
				int ammo = GunItem.ammo(held);
				net.minecraft.network.chat.Component reserve;
				if (gun.stats().magazineFed()) {
					int mags = 0;
					for (ItemStack s : mc.player.getInventory().getNonEquipmentItems()) {
						if (s.is(gun.stats().magazine().get()) && GunItem.ammo(s) > 0) {
							mags += s.getCount();
						}
					}
					reserve = net.minecraft.network.chat.Component.translatable("hud.militarymod.magazines", mags);
				} else {
					reserve = net.minecraft.network.chat.Component.translatable("hud.militarymod.reserve", AmmoHelper.count(mc.player, gun.stats().ammo().get()));
				}
				text = net.minecraft.network.chat.Component.literal(ammo + " / " + gun.stats().capacity() + "   ").append(reserve);
				color = ammo == 0 ? 0xFFFF5050 : 0xFFFFFFFF;
			} else if (held.getItem() instanceof LauncherItem) {
				text = net.minecraft.network.chat.Component.translatable(GunItem.ammo(held) > 0 ? "hud.militarymod.loaded" : "hud.militarymod.unloaded");
				color = GunItem.ammo(held) > 0 ? 0xFF60FF60 : 0xFFFF5050;
			} else if (held.getItem() instanceof MagazineItem mag) {
				text = net.minecraft.network.chat.Component.translatable("hud.militarymod.magazine", held.getOrDefault(ModComponents.AMMO, 0), mag.capacity());
			}
			if (text != null) {
				int w = mc.font.width(text);
				int x = vehicle ? (graphics.guiWidth() - w) / 2 : graphics.guiWidth() - w - 8;
				int y = graphics.guiHeight() - (vehicle ? 72 : 20);
				graphics.fill(x - 4, y - 4, x + w + 4, y + 12, 0x90000000);
				graphics.text(mc.font, text, x, y, color, true);
			}
		});
	}

	private static net.minecraft.network.chat.Component slotName(MissileType type) {
		return net.minecraft.network.chat.Component.translatable("hud.militarymod.slot." + type.getSerializedName());
	}
}
