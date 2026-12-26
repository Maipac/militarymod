package de.militarymod.item;

import de.militarymod.army.Army;
import de.militarymod.entity.FighterJetEntity;
import de.militarymod.entity.ModEntities;
import de.militarymod.entity.SoldierEntity;
import de.militarymod.team.Team;
import de.militarymod.team.Teams;
import de.militarymod.world.MilitaryWorld;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;

/** Calls up one soldier of the user's team. Without a team the player joins the red team first. */
public class SoldierItem extends Item {
	private final SoldierEntity.Role role;

	public SoldierEntity.Role role() {
		return role;
	}

	public SoldierItem(SoldierEntity.Role role, Properties properties) {
		super(properties.stacksTo(16));
		this.role = role;
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		if (!(context.getLevel() instanceof ServerLevel level) || !(context.getPlayer() instanceof ServerPlayer player)) {
			return InteractionResult.SUCCESS;
		}
		Team team = Teams.of(player);
		if (team == null) {
			team = MilitaryWorld.defaultTeam(level.getServer());
			Teams.set(player, team);
			TeamBadgeItem.announce(player, team);
		}
		if (!Army.makeRoom(player, 1)) {
			return InteractionResult.FAIL;
		}
		BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
		SoldierEntity soldier = ModEntities.SOLDIER.create(level, EntitySpawnReason.SPAWN_ITEM_USE);
		if (soldier == null) {
			return InteractionResult.FAIL;
		}
		soldier.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, player.getYRot() + 180.0F, 0.0F);
		soldier.setYHeadRot(soldier.getYRot());
		soldier.setYBodyRot(soldier.getYRot());
		soldier.setup(team, role);
		soldier.setOwner(player.getUUID());
		soldier.orderFollow();
		if (!level.noCollision(soldier, soldier.getBoundingBox())) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.no_space").withStyle(ChatFormatting.RED));
			return InteractionResult.FAIL;
		}
		level.addFreshEntity(soldier);
		level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.NEUTRAL, 1.0F, 1.0F);
		context.getItemInHand().consume(1, player);
		return InteractionResult.SUCCESS;
	}

	/** Right click on an empty aircraft: the soldier takes the pilot's seat. The command tablet then sends the pilot on their way. */
	@Override
	public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
		if (!(target instanceof FighterJetEntity jet)) {
			return InteractionResult.PASS;
		}
		if (!(player.level() instanceof ServerLevel level) || !(player instanceof ServerPlayer sp)) {
			return InteractionResult.SUCCESS;
		}
		if (!jet.pilotSeatFree()) {
			sp.sendOverlayMessage(Component.translatable("message.militarymod.pilot_taken").withStyle(ChatFormatting.RED));
			return InteractionResult.SUCCESS;
		}
		if (!jet.onGround()) {
			sp.sendOverlayMessage(Component.translatable("message.militarymod.pilot_airborne").withStyle(ChatFormatting.RED));
			return InteractionResult.SUCCESS;
		}
		if (!Army.makeRoom(sp, 1)) {
			return InteractionResult.SUCCESS;
		}
		Team team = Teams.of(sp);
		if (team == null) {
			team = MilitaryWorld.defaultTeam(level.getServer());
			Teams.set(sp, team);
			TeamBadgeItem.announce(sp, team);
		}
		SoldierEntity soldier = ModEntities.SOLDIER.create(level, EntitySpawnReason.SPAWN_ITEM_USE);
		if (soldier == null) {
			return InteractionResult.FAIL;
		}
		soldier.snapTo(jet.getX(), jet.getY(), jet.getZ(), jet.getYRot(), 0.0F);
		soldier.setup(team, role);
		soldier.setOwner(sp.getUUID());
		level.addFreshEntity(soldier);
		if (!jet.seatPilot(soldier)) {
			soldier.discard();
			return InteractionResult.FAIL;
		}
		level.playSound(null, jet.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.NEUTRAL, 1.0F, 0.8F);
		stack.consume(1, sp);
		sp.sendOverlayMessage(Component.translatable("message.militarymod.pilot_seated").withStyle(ChatFormatting.GREEN));
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		ModTooltips.add(builder, ModTooltips.brief("soldier." + role.getSerializedName()), out -> {
			out.accept(Component.translatable("tooltip.militarymod.soldier." + role.getSerializedName()).withStyle(ChatFormatting.GRAY));
			out.accept(Component.translatable("tooltip.militarymod.soldier_hint1").withStyle(ChatFormatting.DARK_GRAY));
			out.accept(Component.translatable("tooltip.militarymod.soldier_hint2").withStyle(ChatFormatting.DARK_GRAY));
			out.accept(Component.translatable("tooltip.militarymod.soldier_hint3").withStyle(ChatFormatting.DARK_GRAY));
			out.accept(Component.translatable("tooltip.militarymod.soldier_hint4").withStyle(ChatFormatting.DARK_GRAY));
		});
	}
}
