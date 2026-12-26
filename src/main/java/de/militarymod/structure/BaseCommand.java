package de.militarymod.structure;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import de.militarymod.entity.FighterJetEntity;
import de.militarymod.repair.Repairs;
import de.militarymod.team.Team;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jspecify.annotations.Nullable;

/**
 * {@code /arsenal base [red|blue|green|yellow]}: builds a military base right now, in front of you (you stand outside the gate and
 * look in), for playing in it and for trying it out, because the bases of the world generation are rare. Its garrison fights for
 * the given team (random without one): players in that team are friends there. {@code /arsenal alarm} sounds the alarm for the
 * pilots of the bases around you, so they roll out and take off. Both need operator rights.
 */
public final class BaseCommand {
	private BaseCommand() {}

	public static void init() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> register(dispatcher));
	}

	private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		LiteralArgumentBuilder<CommandSourceStack> base = Commands.literal("base")
			.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
			.executes(ctx -> build(ctx.getSource(), null));
		for (Team team : Team.values()) {
			base.then(Commands.literal(team.getSerializedName()).executes(ctx -> build(ctx.getSource(), team)));
		}
		LiteralArgumentBuilder<CommandSourceStack> alarm = Commands.literal("alarm")
			.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
			.executes(ctx -> alarm(ctx.getSource()));
		dispatcher.register(Commands.literal("arsenal").then(base).then(alarm));
	}

	private static int build(CommandSourceStack source, @Nullable Team wanted) throws CommandSyntaxException {
		ServerPlayer player = source.getPlayerOrException();
		ServerLevel level = player.level();
		Team team = wanted != null ? wanted : Team.values()[level.getRandom().nextInt(Team.values().length)];
		// the gate is on the right-hand side of the base (+r): the player stands outside it and looks in (along -r)
		Direction look = player.getDirection();
		Direction facing = look.getClockWise();
		BlockPos feet = player.blockPosition();
		BlockPos origin = feet.relative(look, BaseLayout.WALL_R + 8);
		BoundingBox box = BaseBuilder.bounds(origin, facing);
		source.sendSuccess(() -> Component.translatable("message.militarymod.base_building", team.displayName()), false);
		// load (and generate) everything under the base first, so that its blocks have a place to go
		for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
			for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
				level.getChunk(cx, cz);
			}
		}
		BaseBuilder.build(level, box, origin, facing, team);
		Repairs.protect(level, box);
		for (BaseBuilder.ChestSpot spot : BaseBuilder.chests(origin, facing)) {
			level.setBlock(spot.pos(), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, spot.facing()), 2);
			if (level.getBlockEntity(spot.pos()) instanceof ChestBlockEntity chest) {
				chest.setLootTable(BasePiece.LOOT, level.getRandom().nextLong());
			}
		}
		source.sendSuccess(() -> Component.translatable("message.militarymod.base_built", team.displayName()), true);
		return 1;
	}

	private static int alarm(CommandSourceStack source) throws CommandSyntaxException {
		ServerPlayer player = source.getPlayerOrException();
		ServerLevel level = player.level();
		int raised = 0;
		for (FighterJetEntity jet : level.getEntitiesOfClass(FighterJetEntity.class, player.getBoundingBox().inflate(250.0, 120.0, 250.0))) {
			if (jet.raiseAlarm(1200)) {
				raised++;
			}
		}
		int count = raised;
		if (raised == 0) {
			source.sendFailure(Component.translatable("message.militarymod.base_alarm_none"));
			return 0;
		}
		source.sendSuccess(() -> Component.translatable("message.militarymod.base_alarm", count), true);
		return count;
	}
}
