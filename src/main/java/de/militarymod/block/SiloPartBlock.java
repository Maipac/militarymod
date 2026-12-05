package de.militarymod.block;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** Reinforced concrete and steel of the missile silo: shaft walls, lights, blast doors and floor. Built automatically. */
public class SiloPartBlock extends Block {
	public enum Part implements StringRepresentable {
		WALL("wall"), LAMP("lamp"), HATCH("hatch"), FLOOR("floor");

		private final String name;

		Part(String name) {
			this.name = name;
		}

		@Override
		public String getSerializedName() {
			return name;
		}
	}

	public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);

	public SiloPartBlock(Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(PART, Part.WALL));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(PART);
	}

	public static BlockState of(Part part) {
		return ModBlocks.SILO_PART.defaultBlockState().setValue(PART, part);
	}
}
