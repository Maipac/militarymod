package de.militarymod.item;

import de.militarymod.ModComponents;
import de.militarymod.entity.ExplosiveProjectile;
import de.militarymod.entity.ModEntities;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Shoulder-fired launcher. Unguided: right-click fires. Guided: hold right-click on a target
 * until it is locked, release to fire a homing missile.
 */
public class LauncherItem extends Item implements Reloadable {
	private static final int LOCK_TICKS = 30;
	private static final double LOCK_RANGE = 160.0;

	private final boolean guided;
	private final Map<UUID, int[]> locks = new HashMap<>(); // player -> {targetId, ticks}

	public LauncherItem(boolean guided, Item.Properties properties) {
		super(properties.stacksTo(1).component(ModComponents.AMMO, 0));
		this.guided = guided;
	}

	private Item ammoItem() {
		return guided ? ModItems.GUIDED_MISSILE : ModItems.ROCKET;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.getCooldowns().isOnCooldown(stack)) {
			return InteractionResult.FAIL;
		}
		if (GunItem.ammo(stack) <= 0) {
			if (level instanceof ServerLevel server) {
				reload(server, player, stack);
			}
			return InteractionResult.CONSUME;
		}
		if (guided) {
			locks.remove(player.getUUID());
			player.startUsingItem(hand);
			return InteractionResult.CONSUME;
		}
		if (level instanceof ServerLevel server) {
			launch(server, player, stack, null);
		}
		return InteractionResult.CONSUME;
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity entity) {
		return guided ? 72000 : 0;
	}

	@Override
	public ItemUseAnimation getUseAnimation(ItemStack stack) {
		return guided ? ItemUseAnimation.SPYGLASS : ItemUseAnimation.NONE;
	}

	@Override
	public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remainingTicks) {
		if (!guided || !(level instanceof ServerLevel server) || !(entity instanceof Player player)) {
			return;
		}
		Entity target = findTarget(server, player);
		int[] lock = locks.computeIfAbsent(player.getUUID(), u -> new int[] {-1, 0});
		if (target == null) {
			lock[0] = -1;
			lock[1] = 0;
			if (server.getGameTime() % 10 == 0) {
				player.sendOverlayMessage(Component.translatable("message.militarymod.searching").withStyle(ChatFormatting.GRAY));
			}
			return;
		}
		if (lock[0] != target.getId()) {
			lock[0] = target.getId();
			lock[1] = 0;
		}
		lock[1]++;
		if (lock[1] < LOCK_TICKS) {
			if (lock[1] % 5 == 0) {
				level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NOTE_BLOCK_HAT, SoundSource.PLAYERS, 0.6F, 1.0F + lock[1] / 30.0F);
			}
			int pct = lock[1] * 100 / LOCK_TICKS;
			player.sendOverlayMessage(Component.translatable("message.militarymod.locking", target.getDisplayName(), pct).withStyle(ChatFormatting.YELLOW));
		} else {
			if (lock[1] == LOCK_TICKS) {
				level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NOTE_BLOCK_PLING, SoundSource.PLAYERS, 1.0F, 2.0F);
			}
			player.sendOverlayMessage(Component.translatable("message.militarymod.locked", target.getDisplayName()).withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
		}
	}

	@Override
	public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remainingTicks) {
		if (!guided || !(level instanceof ServerLevel server) || !(entity instanceof Player player)) {
			return false;
		}
		int[] lock = locks.remove(player.getUUID());
		Entity target = null;
		if (lock != null && lock[1] >= LOCK_TICKS) {
			target = server.getEntity(lock[0]);
		}
		if (GunItem.ammo(stack) > 0) {
			launch(server, player, stack, target);
		}
		return true;
	}

	private static Entity findTarget(ServerLevel level, Player player) {
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getLookAngle();
		AABB box = player.getBoundingBox().expandTowards(look.scale(LOCK_RANGE)).inflate(8.0);
		Entity best = null;
		double bestAngle = Math.cos(Math.toRadians(5.0));
		for (Entity e : level.getEntities(player, box, e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator()
			&& e.getRootVehicle() != player.getRootVehicle())) {
			Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
			double dist = to.length();
			if (dist > LOCK_RANGE || dist < 4.0) {
				continue;
			}
			double cos = to.normalize().dot(look);
			if (cos > bestAngle && player.hasLineOfSight(e)) {
				bestAngle = cos;
				best = e;
			}
		}
		return best;
	}

	private void launch(ServerLevel level, Player player, ItemStack stack, Entity target) {
		if (!player.getAbilities().instabuild) {
			stack.set(ModComponents.AMMO, GunItem.ammo(stack) - 1);
		}
		Vec3 look = player.getLookAngle();
		Vec3 start = player.getEyePosition().add(look.scale(1.2)).add(0, -0.1, 0);
		ExplosiveProjectile p = ExplosiveProjectile.create(
			guided ? ModEntities.GUIDED_MISSILE : ModEntities.ROCKET, level,
			guided ? ExplosiveProjectile.Kind.GUIDED_MISSILE : ExplosiveProjectile.Kind.ROCKET, player, start);
		if (guided) {
			// launch upwards a bit first (top attack), then home in
			p.setDeltaMovement(look.add(0, target != null ? 0.35 : 0, 0).normalize().scale(1.6));
			p.setTarget(target, 1.9);
		} else {
			float inaccuracy = player.isShiftKeyDown() ? 0.5F : 2.0F;
			Vec3 jitter = new Vec3(level.getRandom().nextGaussian(), level.getRandom().nextGaussian(), level.getRandom().nextGaussian())
				.scale(Math.toRadians(inaccuracy) * 0.5);
			p.setDeltaMovement(look.add(jitter).normalize().scale(2.2));
		}
		level.addFreshEntity(p);

		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 2.0F, 0.5F);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.5F, 1.6F);
		// back-blast
		Vec3 back = player.getEyePosition().subtract(look.scale(1.5));
		level.sendParticles(ParticleTypes.LARGE_SMOKE, back.x, back.y, back.z, 10, 0.3, 0.3, 0.3, 0.05);
		player.getCooldowns().addCooldown(stack, 20);
		player.push(look.scale(-0.2));
	}

	@Override
	public void reload(ServerLevel level, Player player, ItemStack stack) {
		if (GunItem.ammo(stack) > 0 || player.getCooldowns().isOnCooldown(stack)) {
			return;
		}
		int taken = player.getAbilities().instabuild ? 1 : AmmoHelper.take(player, ammoItem(), 1);
		if (taken <= 0) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.no_ammo", ammoItem().getDefaultInstance().getHoverName()).withStyle(ChatFormatting.RED));
			return;
		}
		stack.set(ModComponents.AMMO, 1);
		player.getCooldowns().addCooldown(stack, guided ? 50 : 40);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.CROSSBOW_LOADING_END, SoundSource.PLAYERS, 1.0F, 0.6F);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PISTON_CONTRACT, SoundSource.PLAYERS, 0.5F, 1.4F);
	}

	@Override
	public boolean isBarVisible(ItemStack stack) {
		return GunItem.ammo(stack) > 0;
	}

	@Override
	public int getBarWidth(ItemStack stack) {
		return 13;
	}

	@Override
	public int getBarColor(ItemStack stack) {
		return 0xE04030;
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		builder.accept(Component.translatable(GunItem.ammo(stack) > 0 ? "tooltip.militarymod.loaded" : "tooltip.militarymod.unloaded")
			.withStyle(GunItem.ammo(stack) > 0 ? ChatFormatting.GREEN : ChatFormatting.RED));
		ModTooltips.add(builder, null, out -> {
			out.accept(Component.translatable("tooltip.militarymod.uses", ammoItem().getDefaultInstance().getHoverName()).withStyle(ChatFormatting.DARK_GRAY));
			out.accept(Component.translatable(guided ? "tooltip.militarymod.guided_hint" : "tooltip.militarymod.launcher_hint").withStyle(ChatFormatting.DARK_GRAY));
		});
	}

	static float clampPitch(float p) {
		return Mth.clamp(p, -90, 90);
	}
}
