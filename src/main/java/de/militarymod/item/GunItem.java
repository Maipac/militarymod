package de.militarymod.item;

import de.militarymod.ModComponents;
import de.militarymod.ModDamageTypes;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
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
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Hitscan firearm. Magazine-fed guns need a filled magazine (reload with R),
 * tube-fed guns (shotgun) load loose rounds directly.
 */
public class GunItem extends Item implements Reloadable {
	public enum Sound { PISTOL, RIFLE, SHOTGUN, SNIPER, SUPPRESSED, MINIGUN, RAILGUN, THUMP }

	public record Stats(
		float damage,
		int pellets,
		int fireInterval,
		boolean automatic,
		int capacity,
		float spreadDeg,
		double range,
		double effectiveRange,
		int reloadTicks,
		float recoil,
		Sound sound,
		Supplier<Item> magazine,
		Supplier<Item> ammo
	) {
		public boolean magazineFed() {
			return magazine != null;
		}
	}

	private final Stats stats;

	public GunItem(Stats stats, Item.Properties properties) {
		super(properties.stacksTo(1).component(ModComponents.AMMO, 0).component(ModComponents.MAG_INSERTED, false));
		this.stats = stats;
	}

	public Stats stats() {
		return stats;
	}

	public static int ammo(ItemStack stack) {
		return stack.getOrDefault(ModComponents.AMMO, 0);
	}

	// ---------------------------------------------------------------- use / fire

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.getCooldowns().isOnCooldown(stack)) {
			return InteractionResult.FAIL;
		}
		if (ammo(stack) <= 0) {
			if (!level.isClientSide()) {
				level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.6F, 1.8F);
				player.sendOverlayMessage(Component.translatable("message.militarymod.empty").withStyle(ChatFormatting.RED));
			}
			player.getCooldowns().addCooldown(stack, 8);
			return InteractionResult.FAIL;
		}
		if (stats.automatic()) {
			player.startUsingItem(hand);
			if (spinUpTicks() == 0) {
				fire(level, player, stack);
			}
			return InteractionResult.CONSUME;
		}
		fire(level, player, stack);
		player.getCooldowns().addCooldown(stack, stats.fireInterval());
		return InteractionResult.CONSUME;
	}

	@Override
	public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remainingTicks) {
		if (!stats.automatic() || !(entity instanceof Player player)) {
			return;
		}
		int used = this.getUseDuration(stack, entity) - remainingTicks - spinUpTicks();
		if (used == -spinUpTicks() + 1 && spinUpTicks() > 0 && !level.isClientSide()) {
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8F, 2.0F);
		}
		if (used > 0 && used % stats.fireInterval() == 0) {
			if (ammo(stack) <= 0) {
				player.stopUsingItem();
				if (!level.isClientSide()) {
					level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.6F, 1.8F);
				}
				return;
			}
			fire(level, player, stack);
		}
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity entity) {
		return stats.automatic() ? 72000 : 0;
	}

	@Override
	public ItemUseAnimation getUseAnimation(ItemStack stack) {
		return ItemUseAnimation.NONE;
	}

	private void fire(Level level, Player player, ItemStack stack) {
		if (level.isClientSide()) {
			// Client-side recoil: kick the view upwards with a little horizontal jitter.
			float kick = stats.recoil() * (player.isShiftKeyDown() ? 0.6F : 1.0F);
			player.setXRot(Mth.clamp(player.getXRot() - kick, -90.0F, 90.0F));
			player.setYRot(player.getYRot() + (level.getRandom().nextFloat() - 0.5F) * kick * 0.5F);
			return;
		}
		ServerLevel server = (ServerLevel) level;
		if (!player.getAbilities().instabuild) {
			stack.set(ModComponents.AMMO, ammo(stack) - 1);
		}
		playShotSound(server, player);
		de.militarymod.entity.Alarm.noise(server, player.position(), 32.0);

		shoot(server, player, stack);
	}

	/** Ticks the trigger has to be held before an automatic weapon starts to fire. */
	protected int spinUpTicks() {
		return 0;
	}

	/** Whether this bullet leaves a visible trace (very fast firing guns only trace some of them). */
	protected boolean tracer(ServerLevel level) {
		return true;
	}

	/** What leaves the barrel: by default {@code pellets} hit-scan bullets along the view. */
	protected void shoot(ServerLevel server, Player player, ItemStack stack) {
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getLookAngle();
		float spread = stats.spreadDeg();
		if (stack.is(ModItems.SNIPER_RIFLE)) {
			// through the scope it is dead accurate, from the hip it is not
			spread = player.isScoping() ? 0.0F : 3.0F;
		} else if (player.isShiftKeyDown()) {
			spread *= 0.4F; // aiming
		}
		if (!player.onGround()) {
			spread *= 2.0F;
		}

		Map<Entity, Float> damageByEntity = new HashMap<>();
		Map<Entity, Vec3> hitPos = new HashMap<>();
		for (int i = 0; i < stats.pellets(); i++) {
			Vec3 dir = applySpread(look, spread, server);
			traceBullet(server, player, eye, dir, damageByEntity, hitPos);
		}
		for (Map.Entry<Entity, Float> e : damageByEntity.entrySet()) {
			Entity target = e.getKey();
			target.setInvulnerableTime(0);
			// the game lets a living thing be hurt only every half second; the special forces guns are not held back by that
			if (target instanceof LivingEntity living && (stack.is(ModItems.SPECIAL_CARBINE) || stack.is(ModItems.MINIGUN))) {
				living.damageCooldownTime = 0;
			}
			target.hurtServer(server, ModDamageTypes.bullet(server, player), e.getValue());
			Vec3 p = hitPos.get(target);
			server.sendParticles(ParticleTypes.DAMAGE_INDICATOR, p.x, p.y, p.z, 2, 0.1, 0.1, 0.1, 0.1);
		}

		muzzleFlash(server, eye, look);
	}

	/** Flash and smoke in front of the shooter. */
	protected void muzzleFlash(ServerLevel server, Vec3 eye, Vec3 look) {
		Vec3 muzzle = eye.add(look.scale(1.0)).add(0, -0.15, 0);
		server.sendParticles(ParticleTypes.SMOKE, muzzle.x, muzzle.y, muzzle.z, 3, 0.03, 0.03, 0.03, 0.01);
		server.sendParticles(ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, 1, 0.0, 0.0, 0.0, 0.0);
	}

	private static Vec3 applySpread(Vec3 look, float spreadDeg, ServerLevel level) {
		if (spreadDeg <= 0) {
			return look;
		}
		double s = Math.toRadians(spreadDeg);
		Vec3 random = new Vec3(level.getRandom().nextGaussian(), level.getRandom().nextGaussian(), level.getRandom().nextGaussian()).scale(s * 0.5);
		return look.add(random).normalize();
	}

	private void traceBullet(ServerLevel level, Player shooter, Vec3 from, Vec3 dir, Map<Entity, Float> damageByEntity, Map<Entity, Vec3> hitPos) {
		Vec3 to = from.add(dir.scale(stats.range()));
		BlockHitResult blockHit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shooter));
		Vec3 end = blockHit.getType() == HitResult.Type.MISS ? to : blockHit.getLocation();

		AABB area = new AABB(from, end).inflate(1.0);
		EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
			shooter, from, end, area,
			e -> e.isAlive() && e.isPickable() && !e.isSpectator() && e != shooter && e.getRootVehicle() != shooter.getRootVehicle(),
			from.distanceToSqr(end)
		);

		Vec3 impact;
		if (entityHit != null) {
			impact = entityHit.getLocation();
			double dist = from.distanceTo(impact);
			float dmg = stats.damage();
			if (dist > stats.effectiveRange()) {
				double t = Mth.clamp((dist - stats.effectiveRange()) / (stats.range() - stats.effectiveRange()), 0.0, 1.0);
				dmg *= (float) (1.0 - 0.5 * t);
			}
			Entity target = entityHit.getEntity();
			// headshot bonus for living targets
			if (target instanceof LivingEntity living && impact.y > living.getEyeY() - 0.25) {
				dmg *= 1.5F;
			}
			damageByEntity.merge(target, dmg, Float::sum);
			hitPos.putIfAbsent(target, impact);
		} else {
			impact = end;
			if (blockHit.getType() == HitResult.Type.BLOCK) {
				BlockPos pos = blockHit.getBlockPos();
				BlockState state = level.getBlockState(pos);
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), impact.x, impact.y, impact.z, 4, 0.05, 0.05, 0.05, 0.1);
				level.sendParticles(ParticleTypes.SMOKE, impact.x, impact.y, impact.z, 1, 0.0, 0.0, 0.0, 0.01);
				if (state.getSoundType() == SoundType.GLASS && state.getDestroySpeed(level, pos) >= 0
					&& level.getGameRules().get(GameRules.MOB_GRIEFING)) {
					level.destroyBlock(pos, false, shooter);
				}
			}
		}

		// tracer
		double len = from.distanceTo(impact);
		int steps = tracer(level) ? (int) Math.min(len / 2.0, 24) : 0;
		for (int i = 1; i <= steps; i++) {
			Vec3 p = from.add(dir.scale(i * 2.0));
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 1, 0, 0, 0, 0);
		}
	}

	private void playShotSound(ServerLevel level, Player p) {
		double x = p.getX(), y = p.getY(), z = p.getZ();
		float rnd = level.getRandom().nextFloat() * 0.1F;
		switch (stats.sound()) {
			case PISTOL -> {
				level.playSound(null, x, y, z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 1.2F, 1.6F + rnd);
				level.playSound(null, x, y, z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.25F, 2.0F);
			}
			case RIFLE -> {
				level.playSound(null, x, y, z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 1.5F, 1.2F + rnd);
				level.playSound(null, x, y, z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.35F, 1.8F + rnd);
			}
			case SHOTGUN -> {
				level.playSound(null, x, y, z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.8F, 1.5F + rnd);
				level.playSound(null, x, y, z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 1.5F, 0.8F);
			}
			case SNIPER -> {
				level.playSound(null, x, y, z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.2F, 1.4F + rnd);
				level.playSound(null, x, y, z, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.PLAYERS, 2.0F, 0.7F);
			}
			case SUPPRESSED -> level.playSound(null, x, y, z, SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 0.7F, 1.8F + rnd);
			case MINIGUN -> {
				level.playSound(null, x, y, z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 1.2F, 1.9F + rnd);
				level.playSound(null, x, y, z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.15F, 2.0F);
			}
			case RAILGUN -> {
				// the shot itself makes the noise, see SpecialOps.railShot
			}
			case THUMP -> {
				level.playSound(null, x, y, z, SoundEvents.PISTON_EXTEND, SoundSource.PLAYERS, 1.4F, 0.7F);
				level.playSound(null, x, y, z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.4F, 0.6F);
			}
		}
	}

	// ---------------------------------------------------------------- reload

	@Override
	public void reload(ServerLevel level, Player player, ItemStack gun) {
		if (player.getCooldowns().isOnCooldown(gun)) {
			return;
		}
		if (stats.magazineFed()) {
			reloadMagazine(level, player, gun);
		} else {
			reloadLoose(level, player, gun);
		}
	}

	private void reloadMagazine(ServerLevel level, Player player, ItemStack gun) {
		Item magItem = stats.magazine().get();
		List<ItemStack> inv = player.getInventory().getNonEquipmentItems();
		ItemStack best = ItemStack.EMPTY;
		int bestAmmo = 0;
		for (ItemStack s : inv) {
			if (s.is(magItem) && ammo(s) > bestAmmo) {
				best = s;
				bestAmmo = ammo(s);
			}
		}
		if ((best.isEmpty() || ammo(best) <= 0) && !player.getAbilities().instabuild) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.no_magazine", magItem.getDefaultInstance().getHoverName()).withStyle(ChatFormatting.RED));
			return;
		}
		int newRounds;
		if (player.getAbilities().instabuild && (best.isEmpty() || ammo(best) <= 0)) {
			newRounds = stats.capacity();
		} else {
			newRounds = ammo(best);
			best.shrink(1);
		}
		// eject the old magazine (keeps its remaining rounds)
		if (gun.getOrDefault(ModComponents.MAG_INSERTED, false) && !player.getAbilities().instabuild) {
			ItemStack old = new ItemStack(magItem);
			old.set(ModComponents.AMMO, ammo(gun));
			if (!player.getInventory().add(old)) {
				player.spawnAtLocation(level, old);
			}
		}
		gun.set(ModComponents.AMMO, newRounds);
		gun.set(ModComponents.MAG_INSERTED, true);
		player.stopUsingItem();
		player.getCooldowns().addCooldown(gun, stats.reloadTicks());
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.CROSSBOW_LOADING_END, SoundSource.PLAYERS, 1.0F, 1.3F);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.IRON_DOOR_CLOSE, SoundSource.PLAYERS, 0.4F, 2.0F);
	}

	private void reloadLoose(ServerLevel level, Player player, ItemStack gun) {
		int missing = stats.capacity() - ammo(gun);
		if (missing <= 0) {
			return;
		}
		int taken = player.getAbilities().instabuild ? missing : AmmoHelper.take(player, stats.ammo().get(), missing);
		if (taken <= 0) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.no_ammo", stats.ammo().get().getDefaultInstance().getHoverName()).withStyle(ChatFormatting.RED));
			return;
		}
		gun.set(ModComponents.AMMO, ammo(gun) + taken);
		player.stopUsingItem();
		player.getCooldowns().addCooldown(gun, stats.reloadTicks() + taken * 6);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.CROSSBOW_LOADING_END, SoundSource.PLAYERS, 1.0F, 0.9F);
	}

	// ---------------------------------------------------------------- display

	@Override
	public boolean isBarVisible(ItemStack stack) {
		return true;
	}

	@Override
	public int getBarWidth(ItemStack stack) {
		return Math.round(13.0F * ammo(stack) / stats.capacity());
	}

	@Override
	public int getBarColor(ItemStack stack) {
		return 0xE0C040;
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		builder.accept(Component.translatable("tooltip.militarymod.ammo", ammo(stack), stats.capacity()).withStyle(ChatFormatting.GOLD));
		String dmg = stats.pellets() > 1 ? stats.pellets() + "×" + fmt(stats.damage()) : fmt(stats.damage());
		ModTooltips.add(builder, ModTooltips.gray("damage", dmg), out -> {
			out.accept(Component.translatable("tooltip.militarymod.rate", fmt(20.0F / stats.fireInterval()),
				Component.translatable(stats.automatic() ? "tooltip.militarymod.auto" : "tooltip.militarymod.semi")).withStyle(ChatFormatting.GRAY));
			out.accept(Component.translatable("tooltip.militarymod.range", (int) stats.effectiveRange()).withStyle(ChatFormatting.GRAY));
			if (stats.magazineFed()) {
				out.accept(Component.translatable("tooltip.militarymod.uses", stats.magazine().get().getDefaultInstance().getHoverName()).withStyle(ChatFormatting.DARK_GRAY));
			} else {
				out.accept(Component.translatable("tooltip.militarymod.uses", stats.ammo().get().getDefaultInstance().getHoverName()).withStyle(ChatFormatting.DARK_GRAY));
			}
			out.accept(Component.translatable("tooltip.militarymod.reload_hint").withStyle(ChatFormatting.DARK_GRAY));
		});
	}

	static String fmt(float f) {
		return f == (int) f ? Integer.toString((int) f) : String.format(java.util.Locale.ROOT, "%.1f", f);
	}
}
