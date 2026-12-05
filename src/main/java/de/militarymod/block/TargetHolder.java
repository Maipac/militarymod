package de.militarymod.block;

/** Block entities that remember a target for the missile console. */
public interface TargetHolder {
	boolean hasTarget();

	int targetX();

	int targetZ();

	void setTarget(int x, int z);
}
