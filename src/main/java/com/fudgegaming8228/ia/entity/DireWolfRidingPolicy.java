package com.fudgegaming8228.ia.entity;

public final class DireWolfRidingPolicy {
	public static final double STRAFE_MULTIPLIER = 0.5;
	public static final double BACKWARD_MULTIPLIER = 0.35;
	public static final double WATER_SPEED_MULTIPLIER = 0.5;

	public record RiddenInput(double sideways, double forward) {
		public boolean isMoving() {
			return this.sideways * this.sideways + this.forward * this.forward > 1.0E-6;
		}
	}

	private DireWolfRidingPolicy() {
	}

	public static boolean canMount(
		boolean tame,
		boolean adult,
		boolean owner,
		boolean hasSaddle,
		boolean wolfAlive,
		boolean playerAlive,
		boolean occupied,
		boolean shaking
	) {
		return tame
			&& adult
			&& owner
			&& hasSaddle
			&& wolfAlive
			&& playerAlive
			&& !occupied
			&& !shaking;
	}

	public static RiddenInput riddenInput(double sideways, double forward) {
		double adjustedSideways = sideways * STRAFE_MULTIPLIER;
		double adjustedForward = forward < 0.0 ? forward * BACKWARD_MULTIPLIER : forward;
		double lengthSqr = adjustedSideways * adjustedSideways + adjustedForward * adjustedForward;
		if (lengthSqr > 1.0) {
			double scale = 1.0 / Math.sqrt(lengthSqr);
			adjustedSideways *= scale;
			adjustedForward *= scale;
		}
		return new RiddenInput(adjustedSideways, adjustedForward);
	}

	public static double riddenSpeed(double walkSpeed, double finalRunSpeed, boolean sprinting, boolean inWater) {
		if (inWater) {
			return walkSpeed * WATER_SPEED_MULTIPLIER;
		}
		return sprinting ? finalRunSpeed : walkSpeed;
	}
}
