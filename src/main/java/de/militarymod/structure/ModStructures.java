package de.militarymod.structure;

import de.militarymod.MilitaryMod;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

public final class ModStructures {
	public static final StructureType<AircraftCarrierStructure> AIRCRAFT_CARRIER = Registry.register(
		BuiltInRegistries.STRUCTURE_TYPE, MilitaryMod.id("aircraft_carrier"), () -> AircraftCarrierStructure.CODEC);
	public static final StructurePieceType CARRIER_PIECE = Registry.register(
		BuiltInRegistries.STRUCTURE_PIECE, MilitaryMod.id("aircraft_carrier"), (StructurePieceType.ContextlessType) CarrierPiece::new);

	public static final StructureType<EnemyOutpostStructure> ENEMY_OUTPOST = Registry.register(
		BuiltInRegistries.STRUCTURE_TYPE, MilitaryMod.id("enemy_outpost"), () -> EnemyOutpostStructure.CODEC);
	public static final StructurePieceType OUTPOST_PIECE = Registry.register(
		BuiltInRegistries.STRUCTURE_PIECE, MilitaryMod.id("enemy_outpost"), (StructurePieceType.ContextlessType) OutpostPiece::new);

	public static final StructureType<MilitaryBaseStructure> MILITARY_BASE = Registry.register(
		BuiltInRegistries.STRUCTURE_TYPE, MilitaryMod.id("military_base"), () -> MilitaryBaseStructure.CODEC);
	public static final StructurePieceType BASE_PIECE = Registry.register(
		BuiltInRegistries.STRUCTURE_PIECE, MilitaryMod.id("military_base"), (StructurePieceType.ContextlessType) BasePiece::new);

	private ModStructures() {}

	public static void init() {}
}
