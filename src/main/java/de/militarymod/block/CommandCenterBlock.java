package de.militarymod.block;

import de.militarymod.ModComponents;
import de.militarymod.item.ModItems;
import de.militarymod.missile.MissileType;
import de.militarymod.network.ModNetworking;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Missile command console: controls every launch pad within {@link #RADIUS} blocks. */
public class CommandCenterBlock extends HorizontalDirectionalBlock implements EntityBlock {
	public static final int RADIUS = 16;
	public static final int VERTICAL = 8;
	public static final int ACTION_SAVE = 0;
	public static final int ACTION_FIRE_ONE = 1;
	public static final int ACTION_SALVO = 2;

	public CommandCenterBlock(Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(FACING, net.minecraft.core.Direction.NORTH));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new CommandCenterBlockEntity(pos, state);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (stack.is(ModItems.TARGET_DESIGNATOR) && stack.has(ModComponents.TARGET)) {
			if (!level.isClientSide() && level.getBlockEntity(pos) instanceof CommandCenterBlockEntity be) {
				BlockPos t = stack.get(ModComponents.TARGET);
				be.setTarget(t.getX(), t.getZ());
				player.sendOverlayMessage(Component.translatable("message.militarymod.target_transferred", t.getX(), t.getZ()).withStyle(ChatFormatting.GREEN));
				level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 1.0F, 1.6F);
				openConsole((ServerPlayer) player, (ServerLevel) level, pos);
			}
			return InteractionResult.SUCCESS;
		}
		return InteractionResult.TRY_WITH_EMPTY_HAND;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide()) {
			openConsole((ServerPlayer) player, (ServerLevel) level, pos);
		}
		return InteractionResult.SUCCESS;
	}

	/** All launch pads in range of the console. */
	public static List<BlockPos> findPads(Level level, BlockPos center) {
		List<BlockPos> pads = new ArrayList<>();
		for (BlockPos p : BlockPos.betweenClosed(center.offset(-RADIUS, -VERTICAL, -RADIUS), center.offset(RADIUS, VERTICAL, RADIUS))) {
			if (level.getBlockState(p).getBlock() instanceof LaunchPadBlock) {
				pads.add(p.immutable());
			}
		}
		return pads;
	}

	public static void openConsole(ServerPlayer player, ServerLevel level, BlockPos pos) {
		if (!(level.getBlockEntity(pos) instanceof CommandCenterBlockEntity be)) {
			return;
		}
		int cruise = 0;
		int ballistic = 0;
		List<BlockPos> pads = findPads(level, pos);
		for (BlockPos p : pads) {
			MissileType t = level.getBlockState(p).getValue(LaunchPadBlock.MISSILE);
			if (t == MissileType.CRUISE) cruise++;
			if (t == MissileType.BALLISTIC) ballistic++;
		}
		int tx = be.hasTarget() ? be.targetX() : pos.getX();
		int tz = be.hasTarget() ? be.targetZ() : pos.getZ();
		// a target marked with a designator in the player's inventory pre-fills the console
		if (!be.hasTarget()) {
			for (ItemStack s : player.getInventory().getNonEquipmentItems()) {
				if (s.is(ModItems.TARGET_DESIGNATOR) && s.has(ModComponents.TARGET)) {
					tx = s.get(ModComponents.TARGET).getX();
					tz = s.get(ModComponents.TARGET).getZ();
					break;
				}
			}
		}
		ServerPlayNetworking.send(player, new ModNetworking.OpenConsolePayload(pos, tx, tz, pads.size(), cruise, ballistic));
	}

	/** Handles a console action sent by a player. */
	public static void handleAction(ServerPlayer player, BlockPos pos, int x, int z, int action) {
		ServerLevel level = player.level();
		if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof CommandCenterBlockEntity be)
			|| player.distanceToSqr(Vec3.atCenterOf(pos)) > 64.0) {
			return;
		}
		x = Math.clamp(x, -30_000_000, 30_000_000);
		z = Math.clamp(z, -30_000_000, 30_000_000);
		be.setTarget(x, z);
		if (action == ACTION_SAVE) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.target_saved", x, z).withStyle(ChatFormatting.GREEN));
			return;
		}

		Vec3 target = new Vec3(x + 0.5, level.getMinY(), z + 0.5);
		double dist = Math.sqrt(pos.distToCenterSqr(target.x, pos.getY(), target.z));
		int launched = 0;
		int outOfRange = 0;
		int maxFlight = 0;
		int delay = 1;
		for (BlockPos pad : findPads(level, pos)) {
			MissileType type = level.getBlockState(pad).getValue(LaunchPadBlock.MISSILE);
			if (type == MissileType.NONE) {
				continue;
			}
			if (dist < type.minRange || dist > type.maxRange) {
				outOfRange++;
				continue;
			}
			Vec3 aim = target;
			if (launched > 0) {
				// spread a salvo a little around the aim point
				aim = target.add((level.getRandom().nextDouble() * 2 - 1) * 6, 0, (level.getRandom().nextDouble() * 2 - 1) * 6);
			}
			de.militarymod.missile.MissileStrikes.queueLaunch(level, pad, aim, delay);
			delay += 12;
			launched++;
			maxFlight = Math.max(maxFlight, type.flightSeconds(dist) + delay / 20);
			if (action == ACTION_FIRE_ONE) {
				break;
			}
		}

		if (launched > 0) {
			player.sendSystemMessage(Component.translatable("message.militarymod.missiles_launched", launched, x, z, maxFlight).withStyle(ChatFormatting.GOLD));
			level.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.0F, 1.4F);
		} else if (outOfRange > 0) {
			player.sendSystemMessage(Component.translatable("message.militarymod.out_of_range", (int) dist).withStyle(ChatFormatting.RED));
		} else {
			player.sendSystemMessage(Component.translatable("message.militarymod.no_missiles").withStyle(ChatFormatting.RED));
		}
	}
}
