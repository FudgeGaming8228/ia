package com.fudgegaming8228.ia.entity;

/**
 * Single source of truth for Dire Wolf attributes and intentional running speeds.
 *
 * <p>The vanilla values below come from Minecraft 26.2's {@code Wolf#createAttributes}
 * and {@code Wolf#applyTamingSideEffects}. Keeping the multipliers and their
 * baselines together makes future balance changes auditable.</p>
 */
public final class DireWolfBalance {
	public static final double VANILLA_WILD_MAX_HEALTH = 8.0;
	public static final double VANILLA_TAMED_MAX_HEALTH = 40.0;
	public static final double VANILLA_ATTACK_DAMAGE = 4.0;
	public static final double VANILLA_MOVEMENT_SPEED = 0.3;
	public static final double VANILLA_RUN_NAVIGATION_SPEED = 1.0;

	public static final double HEALTH_MULTIPLIER = 3.0;
	public static final double ATTACK_DAMAGE_MULTIPLIER = 2.2;
	public static final double RUN_SPEED_MULTIPLIER = 1.5;

	public static final double WILD_MAX_HEALTH = VANILLA_WILD_MAX_HEALTH * HEALTH_MULTIPLIER;
	public static final double TAMED_MAX_HEALTH = VANILLA_TAMED_MAX_HEALTH * HEALTH_MULTIPLIER;
	public static final double ATTACK_DAMAGE = VANILLA_ATTACK_DAMAGE * ATTACK_DAMAGE_MULTIPLIER;
	public static final double BASE_MOVEMENT_SPEED = VANILLA_MOVEMENT_SPEED;
	public static final double RUN_NAVIGATION_SPEED =
		VANILLA_RUN_NAVIGATION_SPEED * RUN_SPEED_MULTIPLIER;
	public static final double NOMINAL_RUN_MOVEMENT_SPEED =
		BASE_MOVEMENT_SPEED * RUN_NAVIGATION_SPEED;

	// Existing ordinary locomotion is intentionally unchanged.
	public static final double SHORT_FOLLOW_NAVIGATION_SPEED = 1.15;
	public static final double CALM_STROLL_NAVIGATION_SPEED = 0.9;

	public static final int CURRENT_STATS_VERSION = 1;

	private DireWolfBalance() {
	}

	public static double maxHealth(boolean tamed) {
		return tamed ? TAMED_MAX_HEALTH : WILD_MAX_HEALTH;
	}

	public static boolean needsMigration(int savedVersion) {
		return savedVersion < CURRENT_STATS_VERSION;
	}

	/**
	 * Preserves the fraction of health an existing wolf had before its maximum changed.
	 */
	public static float migrateHealth(float oldHealth, double oldMaxHealth, double newMaxHealth) {
		if (oldMaxHealth <= 0.0) {
			return (float)newMaxHealth;
		}
		double ratio = Math.max(0.0, Math.min(1.0, oldHealth / oldMaxHealth));
		return (float)(newMaxHealth * ratio);
	}
}
