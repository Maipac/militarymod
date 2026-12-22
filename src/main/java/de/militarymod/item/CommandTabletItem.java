package de.militarymod.item;

import de.militarymod.ModComponents;
import de.militarymod.entity.Crewed;
import de.militarymod.entity.SoldierEntity;
import de.militarymod.team.Teams;
import de.militarymod.unit.MilitaryUnit;
import de.militarymod.unit.Orders;
import de.militarymod.unit.Units;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
 * Command tablet: orders the soldiers. Sneak + right-click switches the order, right-click gives it: a block (or, for an
 * assault, a creature) under the crosshair is the objective. Pointing at the sky in patrol mode clears the route; in
 * assault mode it uses the target of a target designator in the inventory.
 *
 * <p>The order goes to the unit chosen (in the menu of the units, or with the "switch unit" mode), wherever it is;
 * without a unit, to the soldiers around the commander who belong to none.
 */
public class CommandTabletItem extends Item {
	public enum Mode {
		FOLLOW("follow"), PATROL("patrol"), GUARD("guard"), ASSAULT("assault"), HOLD("hold"), DEFEND("defend"), MOUNT("mount"), UNIT("unit");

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
		if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer commander)) {
			return InteractionResult.SUCCESS;
		}
		takeOver(commander, stack);
		if (player.isSecondaryUseActive()) {
			Mode next = Mode.values()[(mode(stack).ordinal() + 1) % Mode.values().length];
			if (next == Mode.UNIT && Units.of(commander).isEmpty()) {
				next = Mode.FOLLOW; // no unit to switch to
			}
			stack.set(ModComponents.TABLET_MODE, next.ordinal());
			stack.remove(ModComponents.TABLET_ROUTE);
			player.sendOverlayMessage(Component.translatable("message.militarymod.tablet_mode", next.displayName()).withStyle(ChatFormatting.AQUA));
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.8F, 1.4F);
			return InteractionResult.SUCCESS;
		}
		Mode mode = mode(stack);
		if (mode == Mode.UNIT) {
			Units.selectNext(commander);
			return InteractionResult.SUCCESS;
		}
		MilitaryUnit unit = Units.selected(commander);
		if (mode == Mode.MOUNT) {
			if (unit != null) {
				Units.toggleMount(commander, unit);
			} else {
				Mounting.toggle(server, commander);
			}
			return InteractionResult.SUCCESS;
		}
		List<SoldierEntity> soldiers = List.of();
		if (unit == null) {
			// no unit: the soldiers around the commander, those at a wheel included
			soldiers = squad(server, player);
			if (soldiers.isEmpty()) {
				player.sendOverlayMessage(Component.translatable("message.militarymod.tablet_nobody").withStyle(ChatFormatting.RED));
				return InteractionResult.SUCCESS;
			}
		}
		Orders.Group group = Orders.Group.of(soldiers, player.position());
		switch (mode) {
			case FOLLOW -> {
				if (unit != null) {
					Units.order(commander, unit, MilitaryUnit.Mission.FOLLOW, null, null, null);
				} else {
					Orders.follow(player, group);
					confirm(server, player, group, mode, null);
				}
			}
			case HOLD -> {
				if (unit != null) {
					Units.order(commander, unit, MilitaryUnit.Mission.HOLD, null, null, null);
				} else {
					Orders.hold(group);
					confirm(server, player, group, mode, null);
				}
			}
			default -> targetedOrder(server, commander, stack, mode, unit, group);
		}
		return InteractionResult.SUCCESS;
	}

	private static void targetedOrder(ServerLevel level, ServerPlayer player, ItemStack stack, Mode mode, @Nullable MilitaryUnit unit, Orders.Group group) {
		// ships are sent to a spot on the water, not to the sea floor below it
		boolean fleet = group.vehicles().stream().anyMatch(Crewed::afloat) || player.getRootVehicle() instanceof Crewed c && c.afloat();
		HitResult hit = player.pick(fleet ? PICK_RANGE * 2.0 : PICK_RANGE, 1.0F, fleet);
		LivingEntity creature = mode == Mode.ASSAULT ? pickCreature(player, hit) : null;
		BlockPos pos = null;
		if (creature != null) {
			pos = creature instanceof de.militarymod.entity.ShipEntity ship
				? BlockPos.containing(ship.position().add(0.0, de.militarymod.entity.ShipEntity.DRAFT, 0.0)) : creature.blockPosition();
		} else if (hit.getType() == HitResult.Type.BLOCK) {
			pos = ((BlockHitResult) hit).getBlockPos().above();
		} else if (mode == Mode.DEFEND) {
			pos = player.blockPosition(); // pointing at the sky: here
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
		if (mode == Mode.PATROL) {
			patrol(level, player, stack, unit, group, pos);
			return;
		}
		if (unit != null) {
			MilitaryUnit.Mission mission = switch (mode) {
				case DEFEND -> MilitaryUnit.Mission.DEFEND;
				case ASSAULT -> MilitaryUnit.Mission.ASSAULT;
				default -> MilitaryUnit.Mission.GUARD;
			};
			Units.order(player, unit, mission, GlobalPos.of(level.dimension(), pos), null, creature);
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.8F, 1.6F);
			return;
		}
		if (mode == Mode.DEFEND) {
			Orders.Defence defence = Orders.defend(level, group, pos);
			Orders.marker(level, defence.posts());
			Orders.acknowledge(level, group);
			int vehicles = group.vehicles().size();
			Component text = defence.city() == null
				? Component.translatable("message.militarymod.defend_area", vehicles, group.soldiers().size(),
					defence.center().getX(), defence.center().getY(), defence.center().getZ())
				: Component.translatable("message.militarymod.defend_city", defence.city().name, vehicles, group.soldiers().size());
			announce(level, player, text);
			return;
		}
		if (mode == Mode.ASSAULT) {
			Orders.assault(group, pos, creature);
		} else {
			Orders.guard(group, pos);
		}
		Orders.marker(level, List.of(pos));
		confirm(level, player, group, mode, pos);
	}

	private static void patrol(ServerLevel level, ServerPlayer player, ItemStack stack, @Nullable MilitaryUnit unit, Orders.Group group, BlockPos pos) {
		List<BlockPos> route = new ArrayList<>(route(stack));
		if (route.size() >= SoldierEntity.MAX_ROUTE) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.tablet_route_full", SoldierEntity.MAX_ROUTE).withStyle(ChatFormatting.RED));
			return;
		}
		route.add(pos);
		stack.set(ModComponents.TABLET_ROUTE, route);
		int soldiers;
		if (unit != null) {
			Units.patrol(player, unit, route);
			soldiers = unit.members().size();
		} else {
			Orders.patrol(group, route);
			soldiers = group.soldiers().size();
		}
		Orders.marker(level, route);
		announce(level, player, Component.translatable("message.militarymod.tablet_waypoint", route.size(), SoldierEntity.MAX_ROUTE, soldiers));
	}

	private static void confirm(ServerLevel level, Player player, Orders.Group group, Mode mode, @Nullable BlockPos pos) {
		Orders.acknowledge(level, group);
		announce(level, player, pos == null
			? Component.translatable("message.militarymod.tablet_ordered", group.soldiers().size(), mode.displayName())
			: Component.translatable("message.militarymod.tablet_ordered_at", group.soldiers().size(), mode.displayName(), pos.getX(), pos.getY(), pos.getZ()));
	}

	private static void announce(ServerLevel level, Player player, Component text) {
		player.sendOverlayMessage(text.copy().withStyle(ChatFormatting.GREEN));
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.8F, 1.6F);
	}

	/** A tablet that still carries a unit of its own (from before units had names): that becomes a named one. */
	private static void takeOver(ServerPlayer player, ItemStack stack) {
		List<UUID> vehicles = stack.getOrDefault(ModComponents.TABLET_UNIT, List.of());
		List<UUID> squad = stack.getOrDefault(ModComponents.TABLET_SQUAD, List.of());
		if (vehicles.isEmpty() && squad.isEmpty()) {
			return;
		}
		stack.remove(ModComponents.TABLET_UNIT);
		stack.remove(ModComponents.TABLET_SQUAD);
		List<SoldierEntity> members = new ArrayList<>();
		ServerLevel level = player.level();
		for (UUID id : vehicles) {
			if (level.getEntity(id) instanceof Crewed c) {
				for (Entity rider : c.vehicle().getPassengers()) {
					if (rider instanceof SoldierEntity s) {
						members.add(s);
					}
				}
			}
		}
		for (UUID id : squad) {
			if (level.getEntity(id) instanceof SoldierEntity s) {
				members.add(s);
			}
		}
		if (members.isEmpty()) {
			return;
		}
		MilitaryUnit unit = Units.create(player);
		if (unit != null) {
			members.forEach(s -> Units.add(player, unit, s));
		}
	}

	/** The commander's soldiers within {@link #SQUAD_RANGE} blocks who belong to no unit: units have orders of their own. */
	public static List<SoldierEntity> squad(ServerLevel level, Player player) {
		AABB box = player.getBoundingBox().inflate(SQUAD_RANGE, 24.0, SQUAD_RANGE);
		List<SoldierEntity> squad = new ArrayList<>(level.getEntitiesOfClass(SoldierEntity.class, box, s -> s.isAlive() && s.unit() == null
			&& s.canCommand(player) && (player.isCreative() || Teams.isFriend(s.team(), player))));
		// pilots in the air are called on the radio: they hear the order from far away and any height
		AABB sky = player.getBoundingBox().inflate(PILOT_RANGE, 400.0, PILOT_RANGE);
		for (SoldierEntity s : level.getEntitiesOfClass(SoldierEntity.class, sky, s -> s.isAlive() && s.unit() == null && s.isPilot() && !s.getVehicle().onGround()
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
			if (player instanceof ServerPlayer commander) {
				if (soldier.canCommand(player) && !soldier.isPatrol() && !soldier.isGarrison()) {
					MilitaryUnit unit = Units.selected(commander);
					boolean member = unit != null && Units.contains(unit, soldier.getUUID());
					boolean following = soldier.order() == SoldierEntity.Order.FOLLOW && player.getUUID().equals(soldier.owner());
					if (!player.isSecondaryUseActive() && (member || following)) {
						// one's own people crowd around: a click that meets one of them is still an order
						return use(player.level(), player, hand);
					}
					toggleMember(commander, soldier);
				} else {
					soldier.sendStatus(player);
				}
			}
			return InteractionResult.SUCCESS;
		}
		return InteractionResult.PASS;
	}

	/** Right click on a soldier of one's own: into the chosen unit or out of it again (a first unit is made if none is chosen). */
	private static void toggleMember(ServerPlayer player, SoldierEntity soldier) {
		MilitaryUnit unit = Units.selected(player);
		boolean in = unit != null && Units.contains(unit, soldier.getUUID());
		if (in) {
			Units.remove(player, unit, soldier.getUUID());
		} else {
			if (unit == null) {
				unit = Units.create(player);
			}
			if (unit == null || !Units.add(player, unit, soldier)) {
				return;
			}
		}
		player.sendOverlayMessage(Component.translatable(in ? "message.militarymod.squad_removed" : "message.militarymod.squad_added",
			soldier.getName(), unit.name(), unit.members().size()).withStyle(in ? ChatFormatting.YELLOW : ChatFormatting.GREEN));
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.8F, in ? 0.9F : 1.8F);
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
			out.accept(Component.translatable("tooltip.militarymod.tablet.hint4").withStyle(ChatFormatting.GRAY));
		});
	}
}
