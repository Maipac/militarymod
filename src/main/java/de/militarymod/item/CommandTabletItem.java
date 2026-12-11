package de.militarymod.item;

import de.militarymod.ModComponents;
import de.militarymod.entity.SoldierEntity;
import de.militarymod.team.Teams;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Command tablet: orders the soldiers around you. Sneak + right-click switches the order, right-click gives it:
 * a block (or, for an assault, a creature) under the crosshair is the objective. Pointing at the sky in patrol mode
 * clears the route; in assault mode it uses the target of a target designator in the inventory.
 */
public class CommandTabletItem extends Item {
	public enum Mode {
		FOLLOW("follow"), PATROL("patrol"), GUARD("guard"), ASSAULT("assault"), HOLD("hold");

		private final String name;

		Mode(String name) {
			this.name = name;
		}

		public Component displayName() {
			return Component.translatable("order.militarymod.tablet." + name);
		}
	}

	/** Soldiers within this many blocks of the commander hear the order. */
	public static final double SQUAD_RANGE = 48.0;
	public static final double PICK_RANGE = 128.0;
	/** Pilots that are flying hear the order from this far. */
	public static final double PILOT_RANGE = 320.0;

	public CommandTabletItem(Properties properties) {
		super(properties.stacksTo(1));
	}

	public static Mode mode(ItemStack stack) {
		Mode[] modes = Mode.values();
		return modes[Math.min(stack.getOrDefault(ModComponents.TABLET_MODE, 0), modes.length - 1)];
	}

	public static List<BlockPos> route(ItemStack stack) {
		return stack.getOrDefault(ModComponents.TABLET_ROUTE, List.of());
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!(level instanceof ServerLevel server)) {
			return InteractionResult.SUCCESS;
		}
		if (player.isSecondaryUseActive()) {
			Mode next = Mode.values()[(mode(stack).ordinal() + 1) % Mode.values().length];
			stack.set(ModComponents.TABLET_MODE, next.ordinal());
			stack.remove(ModComponents.TABLET_ROUTE);
			player.sendOverlayMessage(Component.translatable("message.militarymod.tablet_mode", next.displayName()).withStyle(ChatFormatting.AQUA));
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.8F, 1.4F);
			return InteractionResult.SUCCESS;
		}
		List<SoldierEntity> squad = squad(server, player);
		if (squad.isEmpty()) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.tablet_nobody").withStyle(ChatFormatting.RED));
			return InteractionResult.SUCCESS;
		}
		Mode mode = mode(stack);
		switch (mode) {
			case FOLLOW -> {
				for (SoldierEntity s : squad) {
					s.setOwner(player.getUUID());
					s.orderFollow();
				}
				confirm(server, player, squad.size(), mode, null);
			}
			case HOLD -> {
				squad.forEach(SoldierEntity::orderIdle);
				confirm(server, player, squad.size(), mode, null);
			}
			default -> targetedOrder(server, player, stack, mode, squad);
		}
		return InteractionResult.SUCCESS;
	}

	private static void targetedOrder(ServerLevel level, Player player, ItemStack stack, Mode mode, List<SoldierEntity> squad) {
		HitResult hit = player.pick(PICK_RANGE, 1.0F, false);
		LivingEntity creature = mode == Mode.ASSAULT ? pickCreature(player, hit) : null;
		BlockPos pos = null;
		if (creature != null) {
			pos = creature instanceof de.militarymod.entity.ShipEntity ship
				? BlockPos.containing(ship.position().add(0.0, de.militarymod.entity.ShipEntity.DRAFT, 0.0)) : creature.blockPosition();
		} else if (hit.getType() == HitResult.Type.BLOCK) {
			pos = ((BlockHitResult) hit).getBlockPos().above();
		} else if (mode == Mode.ASSAULT) {
			pos = designatorTarget(player);
		} else if (mode == Mode.PATROL) {
			stack.remove(ModComponents.TABLET_ROUTE);
			player.sendOverlayMessage(Component.translatable("message.militarymod.tablet_route_cleared").withStyle(ChatFormatting.YELLOW));
			return;
		}
		if (pos == null) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.tablet_nothing").withStyle(ChatFormatting.RED));
			return;
		}
		switch (mode) {
			case PATROL -> {
				List<BlockPos> route = new ArrayList<>(route(stack));
				if (route.size() >= SoldierEntity.MAX_ROUTE) {
					player.sendOverlayMessage(Component.translatable("message.militarymod.tablet_route_full", SoldierEntity.MAX_ROUTE).withStyle(ChatFormatting.RED));
					return;
				}
				route.add(pos);
				stack.set(ModComponents.TABLET_ROUTE, route);
				for (SoldierEntity s : squad) {
					s.orderPatrol(route);
				}
				marker(level, route);
				player.sendOverlayMessage(Component.translatable("message.militarymod.tablet_waypoint", route.size(), SoldierEntity.MAX_ROUTE, squad.size())
					.withStyle(ChatFormatting.GREEN));
				level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.8F, 1.6F);
				return;
			}
			case GUARD -> {
				for (SoldierEntity s : squad) {
					s.orderGuard(pos, SoldierEntity.DEFAULT_GUARD_RADIUS);
				}
			}
			case ASSAULT -> {
				for (SoldierEntity s : squad) {
					s.orderAssault(pos, creature);
				}
			}
			default -> {
			}
		}
		marker(level, List.of(pos));
		confirm(level, player, squad.size(), mode, pos);
	}

	private static void confirm(ServerLevel level, Player player, int count, Mode mode, @Nullable BlockPos pos) {
		Component text = pos == null
			? Component.translatable("message.militarymod.tablet_ordered", count, mode.displayName())
			: Component.translatable("message.militarymod.tablet_ordered_at", count, mode.displayName(), pos.getX(), pos.getY(), pos.getZ());
		player.sendOverlayMessage(text.copy().withStyle(ChatFormatting.GREEN));
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.8F, 1.6F);
	}

	private static void marker(ServerLevel level, List<BlockPos> points) {
		for (BlockPos p : points) {
			level.sendParticles(ParticleTypes.END_ROD, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 12, 0.3, 0.8, 0.3, 0.02);
		}
	}

	/** The commander's soldiers within {@link #SQUAD_RANGE} blocks. */
	public static List<SoldierEntity> squad(ServerLevel level, Player player) {
		AABB box = player.getBoundingBox().inflate(SQUAD_RANGE, 24.0, SQUAD_RANGE);
		List<SoldierEntity> squad = new ArrayList<>(level.getEntitiesOfClass(SoldierEntity.class, box, s -> s.isAlive() && s.canCommand(player)
			&& (player.isCreative() || Teams.isFriend(s.team(), player))));
		// pilots in the air are called on the radio: they hear the order from far away and any height
		AABB sky = player.getBoundingBox().inflate(PILOT_RANGE, 400.0, PILOT_RANGE);
		for (SoldierEntity s : level.getEntitiesOfClass(SoldierEntity.class, sky, s -> s.isAlive() && s.isPilot() && !s.getVehicle().onGround()
			&& s.canCommand(player) && (player.isCreative() || Teams.isFriend(s.team(), player)))) {
			if (!squad.contains(s)) {
				squad.add(s);
			}
		}
		return squad;
	}

	/** The target on the target memory the player carries: soldiers in assault mode go there. */
	private static @Nullable BlockPos designatorTarget(Player player) {
		return TargetMemoryItem.target(player);
	}

	/** The creature under the crosshair, if it is nearer than the block the crosshair hits. */
	private static @Nullable LivingEntity pickCreature(Player player, HitResult blockHit) {
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getLookAngle();
		double max = PICK_RANGE;
		if (blockHit.getType() == HitResult.Type.BLOCK) {
			max = Math.min(max, blockHit.getLocation().distanceTo(eye));
		}
		Vec3 end = eye.add(look.scale(max));
		AABB box = player.getBoundingBox().expandTowards(look.scale(max)).inflate(1.0);
		EntityHitResult r = ProjectileUtil.getEntityHitResult(player, eye, end, box,
			e -> (e instanceof LivingEntity || e instanceof de.militarymod.entity.ShipPart) && e.isPickable() && !e.isSpectator() && e != player
				&& !(e instanceof SoldierEntity s && Teams.isFriend(s.team(), player)),
			max * max);
		Entity e = r == null ? null : de.militarymod.entity.ShipPart.resolve(r.getEntity());
		return e instanceof LivingEntity living ? living : null;
	}

	@Override
	public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
		if (target instanceof SoldierEntity soldier) {
			if (!player.level().isClientSide()) {
				soldier.sendStatus(player);
			}
			return InteractionResult.SUCCESS;
		}
		return InteractionResult.PASS;
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		builder.accept(Component.translatable("tooltip.militarymod.tablet.mode", mode(stack).displayName()).withStyle(ChatFormatting.AQUA));
		if (mode(stack) == Mode.PATROL) {
			builder.accept(Component.translatable("tooltip.militarymod.tablet.route", route(stack).size(), SoldierEntity.MAX_ROUTE).withStyle(ChatFormatting.GRAY));
		}
		ModTooltips.add(builder, ModTooltips.brief("tablet"), out -> {
			out.accept(Component.translatable("tooltip.militarymod.tablet.hint1").withStyle(ChatFormatting.GRAY));
			out.accept(Component.translatable("tooltip.militarymod.tablet.hint2").withStyle(ChatFormatting.DARK_GRAY));
			out.accept(Component.translatable("tooltip.militarymod.tablet.hint3").withStyle(ChatFormatting.DARK_GRAY));
		});
	}
}
