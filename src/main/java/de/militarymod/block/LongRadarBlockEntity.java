package de.militarymod.block;

import de.militarymod.team.Team;
import de.militarymod.team.TeamTower;
import de.militarymod.team.Teams;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Block entity of the long-range radar (lower half of the tower). It sees aircraft and missiles out to {@link #LONG_RANGE}
 * blocks, everything else only as far as a radar station does. Once a second it looks for foreign aircraft and missiles:
 * the first sighting of each one is announced to the owner, the team and everyone near the tower (with a sound), redstone
 * gets 15 while there is one in range, and a comparator reads how close the nearest one is.
 * Whoever the tower belongs to (owner, or the fixed team of a team badge) and their aircraft never raise the alarm.
 */
public class LongRadarBlockEntity extends RadarStationBlockEntity implements TeamTower {
	public static final int LONG_RANGE = 768;
	/** Players this close to the tower (and its owner and team, wherever they are) get the early warning. */
	private static final double WARN_RADIUS = 64.0;

	/** Whoever placed the tower; null for towers of world generation. */
	private @Nullable UUID owner;
	/** Fixed side given with the team badge. Null follows the owner. */
	private @Nullable Team team;
	private int scanTimer = 20;
	/** Foreign contacts already announced (entity ids). */
	private Set<Integer> announced = new HashSet<>();
	private int signal;

	public LongRadarBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlocks.LONG_RADAR_ENTITY, pos, state);
	}

	@Override
	public int range() {
		return LONG_RANGE;
	}

	@Override
	protected int groundRange() {
		return RANGE;
	}

	@Override
	public @Nullable UUID owner() {
		return owner;
	}

	@Override
	public @Nullable Team team() {
		return team;
	}

	@Override
	public void setTeam(@Nullable Team team) {
		this.team = team;
		setChanged();
	}

	@Override
	public void setOwner(UUID owner) {
		this.owner = owner;
		setChanged();
	}

	/** Comparator output: 0 while the sky is clear, otherwise 1 (edge of the range) to 15 (right overhead). */
	public int comparatorSignal() {
		return signal;
	}

	/** Position the radar looks from: the top of the tower. */
	private Vec3 eye() {
		return Vec3.atBottomCenterOf(this.worldPosition.above(2));
	}

	public static void tick(Level level, BlockPos pos, BlockState state, LongRadarBlockEntity be) {
		if (!(level instanceof ServerLevel server) || --be.scanTimer > 0) {
			return;
		}
		be.scanTimer = 20;
		be.watch(server, pos, state);
	}

	/** Is {@code e} on the side of this tower (its owner, the owner's team or the fixed team)? */
	private boolean friendly(ServerLevel level, Entity e) {
		UUID spared = sparedOwner();
		if (spared != null) {
			for (Entity rider : e.getIndirectPassengers()) {
				if (rider.getUUID().equals(spared)) {
					return true;
				}
			}
		}
		return Teams.isFriend(side(level), e);
	}

	private @Nullable Team side(ServerLevel level) {
		return team != null ? team : Teams.ofPlayer(level.getServer(), owner);
	}

	private void watch(ServerLevel level, BlockPos pos, BlockState state) {
		Vec3 eye = eye();
		List<Entity> foes = new ArrayList<>();
		for (Entity e : airTracks(level, eye, LONG_RANGE)) {
			if (!friendly(level, e)) {
				foes.add(e);
			}
		}
		boolean threat = !foes.isEmpty();
		if (threat != state.getValue(LongRadarBlock.ALERT)) {
			setAlert(level, pos, state, threat);
		}
		int newSignal = 0;
		Entity nearest = null;
		double nearestDist = Double.MAX_VALUE;
		for (Entity e : foes) {
			double d = Math.sqrt((e.getX() - eye.x) * (e.getX() - eye.x) + (e.getZ() - eye.z) * (e.getZ() - eye.z));
			if (d < nearestDist) {
				nearestDist = d;
				nearest = e;
			}
		}
		if (nearest != null) {
			newSignal = Math.max(1, 15 - (int) (14.0 * nearestDist / LONG_RANGE));
		}
		if (newSignal != signal) {
			signal = newSignal;
			level.updateNeighbourForOutputSignal(pos, state.getBlock());
			level.updateNeighbourForOutputSignal(pos.above(), state.getBlock());
		}
		// the first sighting of a contact is announced; the nearest new one gets named
		Set<Integer> now = new HashSet<>();
		Entity firstSighting = null;
		double firstDist = Double.MAX_VALUE;
		for (Entity e : foes) {
			now.add(e.getId());
			if (!announced.contains(e.getId())) {
				double d = Math.sqrt((e.getX() - eye.x) * (e.getX() - eye.x) + (e.getZ() - eye.z) * (e.getZ() - eye.z));
				if (d < firstDist) {
					firstDist = d;
					firstSighting = e;
				}
			}
		}
		announced = now;
		if (firstSighting != null) {
			announce(level, pos, eye, firstSighting, firstDist);
		}
	}

	private void setAlert(ServerLevel level, BlockPos pos, BlockState state, boolean alert) {
		level.setBlock(pos, state.setValue(LongRadarBlock.ALERT, alert), Block.UPDATE_ALL);
		BlockState upper = level.getBlockState(pos.above());
		if (upper.is(state.getBlock()) && upper.getValue(LongRadarBlock.HALF) == DoubleBlockHalf.UPPER) {
			level.setBlock(pos.above(), upper.setValue(LongRadarBlock.ALERT, alert), Block.UPDATE_ALL);
		}
	}

	private void announce(ServerLevel level, BlockPos pos, Vec3 eye, Entity e, double dist) {
		boolean missile = radarType(e) == TYPE_MISSILE;
		String compass = compass(e.getX() - eye.x, e.getZ() - eye.z);
		Component name = e.getType().getDescription();
		Component text = missile
			? Component.translatable("message.militarymod.long_radar_missile", (int) dist, compass).withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
			: Component.translatable("message.militarymod.long_radar_air", name, (int) dist, compass, (int) e.getY()).withStyle(ChatFormatting.YELLOW);
		Team side = side(level);
		for (ServerPlayer p : level.players()) {
			boolean near = p.distanceToSqr(eye) < WARN_RADIUS * WARN_RADIUS;
			boolean mine = owner != null && owner.equals(p.getUUID()) || side != null && Teams.of(p) == side;
			if (!near && !mine) {
				continue;
			}
			p.sendOverlayMessage(text);
			if (missile) {
				level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 2.0F, 0.5F);
			} else {
				level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.BLOCKS, 1.4F, 1.5F);
			}
		}
	}

	/** Eight-point compass like the radar screen's (north is -Z). */
	static String compass(double dx, double dz) {
		String[] dirs = {"N", "NO", "O", "SO", "S", "SW", "W", "NW"};
		double angle = Math.toDegrees(Math.atan2(dx, -dz));
		int i = (int) Math.round(((angle % 360) + 360) % 360 / 45.0) % 8;
		return dirs[i];
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		if (owner != null) {
			output.store("Owner", UUIDUtil.CODEC, owner);
		}
		if (team != null) {
			output.putString("Team", team.getSerializedName());
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		owner = input.read("Owner", UUIDUtil.CODEC).orElse(null);
		team = Team.byName(input.getStringOr("Team", ""));
	}
}
