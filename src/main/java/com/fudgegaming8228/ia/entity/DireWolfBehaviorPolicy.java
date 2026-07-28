package com.fudgegaming8228.ia.entity;

public final class DireWolfBehaviorPolicy {
	public static final double MAX_SAFE_HORIZONTAL_SPEED_SQR = 0.0004;
	public static final double MAX_SAFE_VERTICAL_SPEED = 0.03;
	public static final float LAYING_CHANCE = 0.2F;

	private DireWolfBehaviorPolicy() {
	}

	public static boolean isSafePlayerMotion(
		boolean crouching,
		boolean sprinting,
		boolean swimming,
		boolean passenger,
		boolean swinging,
		boolean onGround,
		double fallDistance,
		double horizontalSpeedSqr,
		double verticalSpeed
	) {
		boolean stationary = horizontalSpeedSqr <= MAX_SAFE_HORIZONTAL_SPEED_SQR
			&& Math.abs(verticalSpeed) <= MAX_SAFE_VERTICAL_SPEED
			&& onGround;
		boolean carefulCrouch = crouching
			&& Math.abs(verticalSpeed) <= MAX_SAFE_VERTICAL_SPEED
			&& onGround;
		boolean dangerousAction = sprinting
			|| swimming
			|| passenger
			|| swinging
			|| !onGround
			|| fallDistance > 0.25F;
		return !dangerousAction && (carefulCrouch || stationary);
	}

	public static boolean shouldLay(float randomRoll) {
		return randomRoll < LAYING_CHANCE;
	}

	public static boolean canStartShake(
		boolean pending,
		boolean onGround,
		boolean sitting,
		boolean fleeing,
		byte currentAction,
		int cooldownTicks
	) {
		return pending
			&& onGround
			&& !sitting
			&& !fleeing
			&& currentAction == DireWolf.ACTION_NONE
			&& cooldownTicks == 0;
	}
}
