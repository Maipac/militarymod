package de.militarymod.entity;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Small vector helpers shared by the guided missiles. */
public final class Guidance {
	private Guidance() {}

	/** Turns the unit vector {@code from} towards the unit vector {@code to} by at most {@code maxAngle} radians. */
	public static Vec3 turn(Vec3 from, Vec3 to, double maxAngle) {
		double cos = Mth.clamp(from.dot(to), -1.0, 1.0);
		double angle = Math.acos(cos);
		if (angle <= maxAngle) {
			return to;
		}
		Vec3 axis = from.cross(to);
		if (axis.lengthSqr() < 1.0E-8) {
			// exactly opposite: turn about any axis perpendicular to the flight path
			axis = from.cross(Math.abs(from.y) < 0.9 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0));
		}
		axis = axis.normalize();
		// Rodrigues' rotation; the axis is perpendicular to from, so the last term vanishes
		return from.scale(Math.cos(maxAngle)).add(axis.cross(from).scale(Math.sin(maxAngle))).normalize();
	}

	/**
	 * Closest distance between a target at {@code target} moving by {@code targetStep} per tick and a missile at
	 * {@code pos} moving by {@code step}, within this tick. Returns {distance, fraction of the tick}.
	 */
	public static double[] closestApproach(Vec3 pos, Vec3 step, Vec3 target, Vec3 targetStep) {
		Vec3 rel = target.subtract(pos);
		Vec3 relStep = step.subtract(targetStep);
		double len2 = relStep.lengthSqr();
		double t = len2 < 1.0E-9 ? 0.0 : Mth.clamp(rel.dot(relStep) / len2, 0.0, 1.0);
		return new double[] {rel.subtract(relStep.scale(t)).length(), t};
	}

	/** Middle of an entity's hitbox. */
	public static Vec3 center(Entity e) {
		return e.position().add(0, e.getBbHeight() * 0.5, 0);
	}
}
