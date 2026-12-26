package de.militarymod.item;

import de.militarymod.army.Army;
import de.militarymod.entity.ModEntities;
import de.militarymod.entity.ParachuteEntity;
import de.militarymod.entity.SoldierEntity;
import de.militarymod.entity.SpecialOps;
import de.militarymod.team.Team;
import de.militarymod.team.Teams;
import de.militarymod.world.MilitaryWorld;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jspecify.annotations.Nullable;

/**
 * Radio call for a strike team: six special forces soldiers parachute onto the place under the crosshair (or the target on a
 * target memory), storm it and then hold it.
 */
public class StrikeTeamItem extends Item {
	private static final double PICK_RANGE = 192.0;
	/** The team starts this high above the landing spot. */
	private static final int DROP_HEIGHT = 30;
	private static final List<SoldierEntity.Role> TEAM = List.of(SoldierEntity.Role.COMMANDO, SoldierEntity.Role.BREACHER,
		SoldierEntity.Role.HEAVY, SoldierEntity.Role.COMMANDO, SoldierEntity.Role.BREACHER, SoldierEntity.Role.RAILGUNNER);

	public StrikeTeamItem(Properties properties) {
		super(properties.stacksTo(8));
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer sp)) {
			return InteractionResult.SUCCESS;
		}
		ItemStack stack = player.getItemInHand(hand);
		BlockPos target = target(player);
		if (target == null) {
			sp.sendOverlayMessage(Component.translatable("message.militarymod.team_drop_no_target").withStyle(ChatFormatting.RED));
			return InteractionResult.FAIL;
		}
		if (!server.isPositionEntityTicking(target)) {
			sp.sendOverlayMessage(Component.translatable("message.militarymod.team_drop_too_far").withStyle(ChatFormatting.RED));
			return InteractionResult.FAIL;
		}
		if (!Army.makeRoom(sp, TEAM.size())) {
			return InteractionResult.FAIL;
		}
		Team team = Teams.of(sp);
		if (team == null) {
			team = MilitaryWorld.defaultTeam(server.getServer());
			Teams.set(sp, team);
			TeamBadgeItem.announce(sp, team);
		}
		int dropped = 0;
		for (int i = 0; i < TEAM.size(); i++) {
			BlockPos ground = landingSpot(server, target, i);
			SoldierEntity soldier = ModEntities.SOLDIER.create(server, EntitySpawnReason.SPAWN_ITEM_USE);
			if (soldier == null) {
				continue;
			}
			int height = DROP_HEIGHT + i * 2;
			while (height > 0 && !server.getBlockState(ground.above(height)).isAir()) {
				height--;
			}
			soldier.snapTo(ground.getX() + 0.5, ground.getY() + height, ground.getZ() + 0.5, player.getYRot(), 0.0F);
			soldier.setup(team, TEAM.get(i));
			soldier.setOwner(sp.getUUID());
			soldier.orderAssault(target, null);
			server.addFreshEntity(soldier);
			ParachuteEntity.open(server, soldier);
			dropped++;
		}
		if (dropped == 0) {
			return InteractionResult.FAIL;
		}
		server.sendParticles(ParticleTypes.END_ROD, target.getX() + 0.5, target.getY() + 1.0, target.getZ() + 0.5, 40, 0.3, 2.0, 0.3, 0.05);
		server.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 1.0F, 1.8F);
		server.playSound(null, target, SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 3.0F, 0.6F);
		sp.sendOverlayMessage(Component.translatable("message.militarymod.team_drop_inbound", dropped, target.getX(), target.getY(), target.getZ())
			.withStyle(ChatFormatting.GREEN));
		player.getCooldowns().addCooldown(stack, 200);
		stack.consume(1, player);
		return InteractionResult.SUCCESS;
	}

	/** The block under the crosshair; looking at the sky, the target stored on a target memory. */
	private static @Nullable BlockPos target(Player player) {
		HitResult hit = player.pick(PICK_RANGE, 1.0F, false);
		if (hit.getType() == HitResult.Type.BLOCK) {
			return ((BlockHitResult) hit).getBlockPos().above();
		}
		return TargetMemoryItem.target(player);
	}

	/**
	 * Where the {@code i}-th jumper comes down: around the target, and preferably on its level (so that nobody is left
	 * standing on the roof of a tower).
	 */
	private static BlockPos landingSpot(ServerLevel level, BlockPos target, int i) {
		double angle = Math.PI * 2.0 * i / TEAM.size();
		BlockPos fallback = null;
		for (int radius = 4; radius <= 16; radius += 4) {
			for (int turn = 0; turn < 4; turn++) {
				double a = angle + turn * 0.4;
				int x = target.getX() + (int) Math.round(Math.cos(a) * radius);
				int z = target.getZ() + (int) Math.round(Math.sin(a) * radius);
				BlockPos p = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, target.getY(), z));
				if (Math.abs(p.getY() - target.getY()) <= 3 && SpecialOps.standable(level, p)) {
					return p;
				}
				if (fallback == null && SpecialOps.standable(level, p)) {
					fallback = p;
				}
			}
		}
		return fallback != null ? fallback : target;
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		ModTooltips.add(builder, ModTooltips.brief("strike_team_call"), out -> ModTooltips.numbered(out, "strike_team_call", 3));
	}
}
