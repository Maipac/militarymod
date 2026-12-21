package de.militarymod.entity;

import net.minecraft.world.entity.Entity;

/**
 * A vehicle whose long hull is covered by a chain of {@link ShipPart} boxes: the warships and the submarine. The boxes are
 * taken from {@link #hullPieces()} (each one a rectangle of the vehicle's own frame, see {@link ShipEntity.Piece}).
 */
public interface HullOwner {
	/** The boxes of the hull, in the vehicle's own frame (x to port, z to the bow). */
	ShipEntity.Piece[] hullPieces();

	/**
	 * How far above the vehicle's origin the level lies that the {@code top} of a piece is measured from: the draft of a
	 * ship (its origin is below the waterline), 0 for a submarine (its origin is the keel). A box reaches from the origin
	 * up to this plus the piece's top.
	 */
	double hullDatum();

	/** A box of the hull found its owner on the client: remember it so the owner can move it. */
	void registerPart(int index, ShipPart part);

	/** The vehicle itself. */
	default Entity hullEntity() {
		return (Entity) this;
	}
}
