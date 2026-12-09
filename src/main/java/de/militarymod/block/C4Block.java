package de.militarymod.block;

import de.militarymod.item.Detonators;
import de.militarymod.team.Team;
import de.militarymod.team.Teams;
import java.util.function.BiConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Demolition charge. It does nothing until it is set off with the detonator it was wired to when it was placed
 * (so you need a detonator in your inventory to place it). Explosions set it off, too. Sneak + empty hand removes it;
 * foes of the team that laid it may blow it up while trying.
 */
public class C4Block extends Block {
	private static final VoxelShape SHAPE = Block.box(3, 0, 4, 13, 4, 12);
	public static final float POWER = 5.0F;
	public static final float DEFUSE_FAIL_CHANCE = 0.3F;

	public C4Block(Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(LandmineBlock.TEAM, LandmineBlock.Marking.NONE));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(LandmineBlock.TEAM);
	}

	@Override
	public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
		Player player = context.getPlayer();
		if (player != null && Detonators.find(player) == null) {
			if (!context.getLevel().isClientSide()) {
				player.sendOverlayMessage(Component.translatable("message.militarymod.c4_needs_detonator").withStyle(ChatFormatting.RED));
			}
			return null;
		}
		BlockState state = this.defaultBlockState().setValue(LandmineBlock.TEAM, LandmineBlock.Marking.of(player == null ? null : Teams.of(player)));
		return state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
		if (!level.isClientSide() && placer instanceof Player player) {
			if (Detonators.link(player, GlobalPos.of(level.dimension(), pos))) {
				player.sendOverlayMessage(Component.translatable("message.militarymod.charge_linked").withStyle(ChatFormatting.GREEN));
			}
		}
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		BlockPos below = pos.below();
		return canSupportRigidBlock(level, below) || canSupportCenter(level, below, Direction.UP);
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
		BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
		return direction == Direction.DOWN && !state.canSurvive(level, pos)
			? Blocks.AIR.defaultBlockState()
			: super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbourState, random);
	}

	/** The charge blows up. */
	public static void detonate(ServerLevel level, BlockPos pos) {
		if (!level.getBlockState(pos).is(ModBlocks.C4)) {
			return;
		}
		level.removeBlock(pos, false);
		Vec3 c = Vec3.atCenterOf(pos);
		DamageSource source = level.damageSources().explosion(null, null);
		level.explode(null, source, null, c.x, c.y, c.z, POWER, false, Level.ExplosionInteraction.TNT);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y + 0.5, c.z, 20, 0.6, 0.6, 0.6, 0.04);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, 4.0F, 0.8F);
	}

	@Override
	protected void onExplosionHit(BlockState state, ServerLevel level, BlockPos pos, Explosion explosion, BiConsumer<ItemStack, BlockPos> onHit) {
		if (explosion.getBlockInteraction() != Explosion.BlockInteraction.TRIGGER_BLOCK) {
			detonate(level, pos);
		}
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!player.isSecondaryUseActive() || !player.getMainHandItem().isEmpty()) {
			return InteractionResult.PASS;
		}
		if (level instanceof ServerLevel server) {
			Team team = state.getValue(LandmineBlock.TEAM).team();
			boolean foe = team != null && !Teams.isFriend(team, player);
			if (foe && !player.isCreative() && server.getRandom().nextFloat() < DEFUSE_FAIL_CHANCE) {
				player.sendOverlayMessage(Component.translatable("message.militarymod.mine_boom").withStyle(ChatFormatting.RED));
				detonate(server, pos);
				return InteractionResult.SUCCESS;
			}
			server.removeBlock(pos, false);
			ItemStack charge = new ItemStack(ModBlocks.C4);
			if (!player.getInventory().add(charge)) {
				player.spawnAtLocation(server, charge);
			}
			server.playSound(null, pos, SoundEvents.TRIPWIRE_DETACH, SoundSource.BLOCKS, 1.0F, 1.2F);
			player.sendOverlayMessage(Component.translatable("message.militarymod.c4_removed").withStyle(ChatFormatting.GREEN));
		}
		return InteractionResult.SUCCESS;
	}
}
