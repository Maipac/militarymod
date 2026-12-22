package de.militarymod.item;

import de.militarymod.ModComponents;
import de.militarymod.entity.Crewed;
import de.militarymod.entity.SoldierEntity;
import de.militarymod.team.Teams;
import de.militarymod.world.MilitaryWorld;
import de.militarymod.world.WorldLayout;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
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
import net.minecraft.world.level.levelgen.Heightmap;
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
		FOLLOW("follow"), PATROL("patrol"), GUARD("guard"), ASSAULT("assault"), HOLD("hold"), DEFEND("defend"), MOUNT("mount"), DISBAND("disband");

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
	/** Vehicles in one unit, and soldiers that stay members while on foot. */
	public static final int MAX_UNIT = 8;
	public static final int MAX_SQUAD = 64;
	/** The area defended outside a city, around the spot pointed at. */
	private static final int DEFEND_RADIUS = 48;
	/** Room between vehicles sent to the same place. */
	private static final double LAND_SPACING = 8.0;
	private static final double SEA_SPACING = 30.0;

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

	// ------------------------------------------------------------------ the unit

	public static List<UUID> unit(ItemStack stack) {
		return stack.getOrDefault(ModComponents.TABLET_UNIT, List.of());
	}

	/** Adds a vehicle to the end of the unit; false when the unit is full. */
	public static boolean addToUnit(ServerLevel level, ItemStack stack, UUID vehicle) {
		List<UUID> ids = new ArrayList<>(unit(stack));
		if (ids.size() >= MAX_UNIT) {
			ids.removeIf(id -> level.getEntity(id) == null); // wrecks and the long lost make room
		}
		if (ids.size() >= MAX_UNIT) {
			return false;
		}
		ids.add(vehicle);
		stack.set(ModComponents.TABLET_UNIT, ids);
		return true;
	}

	public static List<UUID> squadIds(ItemStack stack) {
		return stack.getOrDefault(ModComponents.TABLET_SQUAD, List.of());
	}

	/** Makes soldiers members of the unit, as far as there is room. */
	static void addToSquad(ItemStack stack, List<SoldierEntity> soldiers) {
		List<UUID> ids = new ArrayList<>(squadIds(stack));
		if (ids.size() + soldiers.size() > MAX_SQUAD && !soldiers.isEmpty() && soldiers.getFirst().level() instanceof ServerLevel level) {
			ids.removeIf(id -> level.getEntity(id) == null); // the fallen make room
		}
		for (SoldierEntity s : soldiers) {
			if (ids.size() < MAX_SQUAD && !ids.contains(s.getUUID())) {
				ids.add(s.getUUID());
			}
		}
		if (!ids.isEmpty()) {
			stack.set(ModComponents.TABLET_SQUAD, ids);
		}
	}

	/** Whether the tablet holds a unit: vehicles, soldiers or both. */
	public static boolean hasUnit(ItemStack stack) {
		return !unit(stack).isEmpty() || !squadIds(stack).isEmpty();
	}

	public static void removeFromUnit(ItemStack stack, UUID vehicle) {
		List<UUID> ids = new ArrayList<>(unit(stack));
		ids.remove(vehicle);
		if (ids.isEmpty()) {
			stack.remove(ModComponents.TABLET_UNIT);
			if (mode(stack) == Mode.DISBAND && !hasUnit(stack)) {
				stack.set(ModComponents.TABLET_MODE, Mode.FOLLOW.ordinal());
			}
		} else {
			stack.set(ModComponents.TABLET_UNIT, ids);
		}
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!(level instanceof ServerLevel server)) {
			return InteractionResult.SUCCESS;
		}
		if (player.isSecondaryUseActive()) {
			Mode next = Mode.values()[(mode(stack).ordinal() + 1) % Mode.values().length];
			if (next == Mode.DISBAND && !hasUnit(stack)) {
				next = Mode.FOLLOW; // nothing to break up
			}
			stack.set(ModComponents.TABLET_MODE, next.ordinal());
			stack.remove(ModComponents.TABLET_ROUTE);
			player.sendOverlayMessage(Component.translatable("message.militarymod.tablet_mode", next.displayName()).withStyle(ChatFormatting.AQUA));
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.8F, 1.4F);
			return InteractionResult.SUCCESS;
		}
		Mode mode = mode(stack);
		List<UUID> ids = unit(stack);
		if (mode == Mode.DISBAND) {
			stack.remove(ModComponents.TABLET_UNIT);
			stack.remove(ModComponents.TABLET_SQUAD);
			stack.set(ModComponents.TABLET_MODE, Mode.FOLLOW.ordinal());
			player.sendOverlayMessage(Component.translatable("message.militarymod.unit_disbanded").withStyle(ChatFormatting.YELLOW));
			return InteractionResult.SUCCESS;
		}
		if (mode == Mode.MOUNT) {
			Mounting.toggle(server, player, stack);
			return InteractionResult.SUCCESS;
		}
		boolean unit = hasUnit(stack);
		List<Crewed> vehicles = new ArrayList<>();
		List<SoldierEntity> soldiers = new ArrayList<>();
		if (!unit) {
			// no unit: the soldiers around the commander, those at a wheel included
			soldiers = squad(server, player);
			for (SoldierEntity s : soldiers) {
				if (s.getVehicle() instanceof Crewed c && c.npcDriver() == s) {
					vehicles.add(c);
				}
			}
			vehicles.sort(Comparator.comparingDouble(c -> c.vehicle().distanceToSqr(player)));
			if (soldiers.isEmpty()) {
				player.sendOverlayMessage(Component.translatable("message.militarymod.tablet_nobody").withStyle(ChatFormatting.RED));
				return InteractionResult.SUCCESS;
			}
		} else {
			// the unit, wherever it is (as far as the world around it is loaded)
			for (UUID id : ids) {
				if (server.getEntity(id) instanceof Crewed c && c.vehicle().isAlive() && c.npcDriver() != null && c.mayCommand(player) && c.crewObeys(player)) {
					vehicles.add(c);
					for (Entity rider : c.vehicle().getPassengers()) {
						if (rider instanceof SoldierEntity s && s.isAlive()) {
							soldiers.add(s);
						}
					}
				}
			}
			// members on foot
			for (UUID id : squadIds(stack)) {
				if (server.getEntity(id) instanceof SoldierEntity s && s.isAlive() && s.canCommand(player) && !soldiers.contains(s)) {
					soldiers.add(s);
				}
			}
			if (soldiers.isEmpty()) {
				player.sendOverlayMessage(Component.translatable("message.militarymod.unit_unreachable").withStyle(ChatFormatting.RED));
				return InteractionResult.SUCCESS;
			}
		}
		order(server, player, stack, mode, new Order(soldiers, vehicles, unit));
		return InteractionResult.SUCCESS;
	}

	/** Who an order goes to: all the soldiers, the vehicles some of them drive, and whether this is the tablet's unit. */
	private record Order(List<SoldierEntity> soldiers, List<Crewed> vehicles, boolean unit) {
		/** The vehicle a soldier rides in that takes part, or null for a soldier on foot (or in anything else). */
		@Nullable Crewed vehicleOf(SoldierEntity s) {
			return s.getVehicle() instanceof Crewed c && vehicles.contains(c) ? c : null;
		}

		/** The vehicle ahead in the column: the one before it of the same kind (ships do not follow jeeps). */
		@Nullable UUID ahead(Crewed vehicle) {
			for (int i = vehicles.indexOf(vehicle) - 1; i >= 0; i--) {
				if (vehicles.get(i).afloat() == vehicle.afloat()) {
					return vehicles.get(i).vehicle().getUUID();
				}
			}
			return null;
		}

		boolean leads(Crewed vehicle) {
			return ahead(vehicle) == null;
		}

		/** Where this vehicle stands when all of them are sent to {@code target}: side by side, across the way there. */
		BlockPos spread(Crewed vehicle, BlockPos target) {
			List<Crewed> same = vehicles.stream().filter(c -> c.afloat() == vehicle.afloat()).toList();
			int index = same.indexOf(vehicle);
			if (same.size() < 2 || index < 0) {
				return target;
			}
			Vec3 way = Vec3.atCenterOf(target).subtract(same.get(0).vehicle().position()).multiply(1.0, 0.0, 1.0);
			Vec3 across = way.lengthSqr() < 1.0 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(-way.z, 0.0, way.x).normalize();
			// 0, 1, -1, 2, -2, ...
			int place = index % 2 == 1 ? (index + 1) / 2 : -index / 2;
			Vec3 offset = across.scale(place * (vehicle.afloat() ? SEA_SPACING : LAND_SPACING));
			return target.offset((int) Math.round(offset.x), 0, (int) Math.round(offset.z));
		}
	}

	private static void order(ServerLevel level, Player player, ItemStack stack, Mode mode, Order order) {
		switch (mode) {
			case FOLLOW -> {
				for (SoldierEntity s : order.soldiers()) {
					s.setOwner(player.getUUID());
					Crewed c = order.vehicleOf(s);
					s.orderFollow(c == null ? null : order.ahead(c));
				}
				confirm(level, player, order, mode, null);
			}
			case HOLD -> {
				order.soldiers().forEach(SoldierEntity::orderIdle);
				confirm(level, player, order, mode, null);
			}
			default -> targetedOrder(level, player, stack, mode, order);
		}
	}

	private static void targetedOrder(ServerLevel level, Player player, ItemStack stack, Mode mode, Order order) {
		// ships are sent to a spot on the water, not to the sea floor below it
		boolean fleet = order.vehicles().stream().anyMatch(Crewed::afloat);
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
		switch (mode) {
			case DEFEND -> {
				defend(level, player, stack, order, pos);
				return;
			}
			case PATROL -> {
				List<BlockPos> route = new ArrayList<>(route(stack));
				if (route.size() >= SoldierEntity.MAX_ROUTE) {
					player.sendOverlayMessage(Component.translatable("message.militarymod.tablet_route_full", SoldierEntity.MAX_ROUTE).withStyle(ChatFormatting.RED));
					return;
				}
				route.add(pos);
				stack.set(ModComponents.TABLET_ROUTE, route);
				for (SoldierEntity s : order.soldiers()) {
					Crewed c = order.vehicleOf(s);
					if (c == null || order.leads(c)) {
						s.orderPatrol(route);
					} else {
						// the first vehicle drives the route, the others stay behind it
						s.orderFollow(order.ahead(c));
					}
				}
				marker(level, route);
				player.sendOverlayMessage(Component.translatable("message.militarymod.tablet_waypoint", route.size(), SoldierEntity.MAX_ROUTE, order.soldiers().size())
					.withStyle(ChatFormatting.GREEN));
				level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.8F, 1.6F);
				return;
			}
			case GUARD -> {
				for (SoldierEntity s : order.soldiers()) {
					Crewed c = order.vehicleOf(s);
					s.orderGuard(c == null ? pos : order.spread(c, pos), SoldierEntity.DEFAULT_GUARD_RADIUS);
				}
			}
			case ASSAULT -> {
				for (SoldierEntity s : order.soldiers()) {
					Crewed c = order.vehicleOf(s);
					s.orderAssault(c == null ? pos : order.spread(c, pos), creature);
				}
			}
			default -> {
			}
		}
		marker(level, List.of(pos));
		confirm(level, player, order, mode, pos);
	}

	/**
	 * Defend a city of the Militärwelt, or else the area around {@code at}: vehicles take posts on a ring and look
	 * outwards, soldiers spread over the area, ships hold the water at the spot.
	 */
	private static void defend(ServerLevel level, Player player, ItemStack stack, Order order, BlockPos at) {
		WorldLayout.City city = MilitaryWorld.cityAt(level, at.getX(), at.getZ());
		BlockPos around = city == null ? at : new BlockPos(city.x, at.getY(), city.z);
		int area = city == null ? DEFEND_RADIUS : city.half + 16;
		BlockPos center = around.atY(groundLevel(level, around));
		List<BlockPos> posts = new ArrayList<>();
		List<Crewed> land = order.vehicles().stream().filter(c -> !c.afloat()).toList();
		double ring = Math.min(area * 0.6, 14.0 + 4.0 * land.size());
		List<SoldierEntity> walking = new ArrayList<>();
		for (SoldierEntity s : order.soldiers()) {
			Crewed c = order.vehicleOf(s);
			if (c == null) {
				walking.add(s);
			} else if (c.afloat()) {
				s.orderDefend(order.spread(c, at), at, 96);
			} else {
				double angle = Math.PI * 2.0 * land.indexOf(c) / land.size();
				BlockPos post = post(level, center, center.getX() + 0.5 + Math.cos(angle) * ring, center.getZ() + 0.5 + Math.sin(angle) * ring);
				posts.add(post);
				s.orderDefend(post, center, area);
			}
		}
		double reach = Math.min(area * 0.75, 8.0 + 8.0 * Math.sqrt(walking.size()));
		for (int i = 0; i < walking.size(); i++) {
			double angle = i * 2.39996;
			double r = reach * Math.sqrt((i + 0.5) / walking.size());
			BlockPos post = post(level, center, center.getX() + 0.5 + Math.cos(angle) * r, center.getZ() + 0.5 + Math.sin(angle) * r);
			posts.add(post);
			walking.get(i).orderDefend(post, center, area);
		}
		if (order.unit()) {
			addToSquad(stack, order.soldiers()); // whoever gets out of a vehicle on the way stays a member
		}
		marker(level, posts);
		int vehicles = order.vehicles().size();
		Component text = city == null
			? Component.translatable("message.militarymod.defend_area", vehicles, order.soldiers().size(), center.getX(), center.getY(), center.getZ())
			: Component.translatable("message.militarymod.defend_city", city.name, vehicles, order.soldiers().size());
		announce(level, player, order, text);
	}

	/** The height of the streets or fields around {@code at}, not that of the roofs. */
	private static int groundLevel(ServerLevel level, BlockPos at) {
		List<Integer> heights = new ArrayList<>();
		for (int dx = -16; dx <= 16; dx += 4) {
			for (int dz = -16; dz <= 16; dz += 4) {
				BlockPos column = at.offset(dx, 0, dz);
				if (level.isLoaded(column)) {
					heights.add(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ()));
				}
			}
		}
		if (heights.isEmpty()) {
			return at.getY();
		}
		heights.sort(Comparator.naturalOrder());
		return heights.get(heights.size() / 4);
	}

	/** A spot on the ground near x, z: about as high as the middle of the area, not on a roof or in the water. */
	private static BlockPos post(ServerLevel level, BlockPos center, double x, double z) {
		for (int r = 0; r <= 8; r++) {
			for (int k = 0; k < (r == 0 ? 1 : 8); k++) {
				double angle = k * Math.PI / 4.0;
				BlockPos column = BlockPos.containing(x + Math.cos(angle) * r * 1.5, center.getY(), z + Math.sin(angle) * r * 1.5);
				if (!level.isLoaded(column)) {
					continue;
				}
				BlockPos spot = column.atY(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ()));
				if (Math.abs(spot.getY() - center.getY()) <= 4 && level.getFluidState(spot.below()).isEmpty()) {
					return spot;
				}
			}
		}
		return BlockPos.containing(x, center.getY(), z);
	}

	private static void confirm(ServerLevel level, Player player, Order order, Mode mode, @Nullable BlockPos pos) {
		String key = order.unit() ? "message.militarymod.unit_ordered" : "message.militarymod.tablet_ordered";
		List<Object> args = new ArrayList<>();
		if (order.unit()) {
			args.add(order.vehicles().size());
		}
		args.add(order.soldiers().size());
		args.add(mode.displayName());
		if (pos != null) {
			key += "_at";
			args.add(pos.getX());
			args.add(pos.getY());
			args.add(pos.getZ());
		}
		announce(level, player, order, Component.translatable(key, args.toArray()));
	}

	private static void announce(ServerLevel level, Player player, Order order, Component text) {
		for (Crewed vehicle : order.vehicles()) {
			Entity e = vehicle.vehicle();
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, e.getX(), e.getY() + e.getBbHeight() + 0.8, e.getZ(), 8, 0.8, 0.3, 0.8, 0.0);
		}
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
				if (soldier.canCommand(player) && !soldier.isPatrol()) {
					toggleMember(player, player.getItemInHand(hand), soldier);
				} else {
					soldier.sendStatus(player);
				}
			}
			return InteractionResult.SUCCESS;
		}
		return InteractionResult.PASS;
	}

	/** Right click on a soldier of one's own: into the unit or out of it again. */
	private static void toggleMember(Player player, ItemStack stack, SoldierEntity soldier) {
		List<UUID> ids = new ArrayList<>(squadIds(stack));
		boolean in = ids.remove(soldier.getUUID());
		if (in) {
			if (ids.isEmpty()) {
				stack.remove(ModComponents.TABLET_SQUAD);
			} else {
				stack.set(ModComponents.TABLET_SQUAD, ids);
			}
		} else if (ids.size() < MAX_SQUAD) {
			addToSquad(stack, List.of(soldier));
		} else {
			player.sendOverlayMessage(Component.translatable("message.militarymod.squad_full", MAX_SQUAD).withStyle(ChatFormatting.RED));
			return;
		}
		player.sendOverlayMessage(Component.translatable(in ? "message.militarymod.squad_removed" : "message.militarymod.squad_added",
			soldier.getName(), squadIds(stack).size()).withStyle(in ? ChatFormatting.YELLOW : ChatFormatting.GREEN));
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.8F, in ? 0.9F : 1.8F);
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		builder.accept(Component.translatable("tooltip.militarymod.tablet.mode", mode(stack).displayName()).withStyle(ChatFormatting.AQUA));
		if (hasUnit(stack)) {
			builder.accept(Component.translatable("tooltip.militarymod.tablet.unit", unit(stack).size(), squadIds(stack).size()).withStyle(ChatFormatting.GREEN));
		}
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
