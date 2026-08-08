package com.fudgegaming8228.ia.entity;

public final class DireWolfBehaviorPolicy {
	public static final double MAX_SAFE_HORIZONTAL_SPEED_SQR = 0.0004;
	public static final double MAX_SAFE_VERTICAL_SPEED = 0.03;
	public static final float LAYING_CHANCE = 0.2F;
	public static final float BARK_PITCH_MIN = 0.68F;
	public static final float BARK_PITCH_VARIATION = 0.08F;

	public enum BaseAnimationChoice {
		RUNNING,
		WALKING,
		SITTING,
		LAYING,
		STANDING
	}

	private DireWolfBehaviorPolicy() {
	}

	public static BaseAnimationChoice selectBaseAnimation(
		boolean moving,
		boolean running,
		boolean sitting,
		boolean laying
	) {
		return selectBaseAnimation(false, moving, running, sitting, laying);
	}

	public static BaseAnimationChoice selectBaseAnimation(
		boolean mounted,
		boolean moving,
		boolean running,
		boolean sitting,
		boolean laying
	) {
		if (mounted) {
			if (moving && running) {
				return BaseAnimationChoice.RUNNING;
			}
			if (moving) {
				return BaseAnimationChoice.WALKING;
			}
			return BaseAnimationChoice.STANDING;
		}
		if (moving && running) {
			return BaseAnimationChoice.RUNNING;
		}
		if (moving) {
			return BaseAnimationChoice.WALKING;
		}
		if (sitting) {
			return BaseAnimationChoice.SITTING;
		}
		if (laying) {
			return BaseAnimationChoice.LAYING;
		}
		return BaseAnimationChoice.STANDING;
	}

	public static float barkPitch(float randomRoll) {
		return BARK_PITCH_MIN + randomRoll * BARK_PITCH_VARIATION;
	}

	public static boolean canStartBark(
		boolean serverSide,
		boolean alive,
		boolean removed,
		byte currentAction,
		boolean barkTimerActive
	) {
		return serverSide
			&& alive
			&& !removed
			&& currentAction == DireWolf.ACTION_NONE
			&& !barkTimerActive;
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
