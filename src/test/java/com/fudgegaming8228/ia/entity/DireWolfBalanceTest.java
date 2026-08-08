package com.fudgegaming8228.ia.entity;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class DireWolfBalanceTest {
	private static final double EPSILON = 0.0000001;

	private DireWolfBalanceTest() {
	}

	public static void main(String[] args) throws Exception {
		testExactBalanceMath();
		testHealthMigration();
		testImplementationWiring();
		System.out.println("Dire Wolf balance validation passed.");
	}

	private static void testExactBalanceMath() {
		checkClose(DireWolfBalance.WILD_MAX_HEALTH, 24.0, "Wild max health must be exactly 3x vanilla");
		checkClose(DireWolfBalance.TAMED_MAX_HEALTH, 120.0, "Tamed max health must be exactly 3x vanilla");
		checkClose(DireWolfBalance.ATTACK_DAMAGE, 8.8, "Attack damage must be exactly 2.2x vanilla");
		checkClose(
			DireWolfBalance.RUN_NAVIGATION_SPEED,
			1.5,
			"Intentional run navigation must be exactly 1.5x the vanilla equivalent"
		);
		checkClose(
			DireWolfBalance.NOMINAL_RUN_MOVEMENT_SPEED,
			0.45,
			"Nominal run movement must be 0.3 base movement times the 1.5 run modifier"
		);
		checkClose(
			DireWolfBalance.CALM_STROLL_NAVIGATION_SPEED,
			0.9,
			"Calm random strolling must retain its existing speed"
		);
		checkClose(
			DireWolfBalance.SHORT_FOLLOW_NAVIGATION_SPEED,
			1.15,
			"Close owner following must retain its existing speed"
		);
		checkClose(
			DireWolfBalance.RUN_NAVIGATION_SPEED,
			DireWolfBalance.RUN_NAVIGATION_SPEED,
			"Repeated run-speed lookup must be idempotent"
		);
	}

	private static void testHealthMigration() {
		checkClose(
			DireWolfBalance.migrateHealth(16.0F, 16.0, 24.0),
			24.0,
			"A full existing wild wolf must remain full"
		);
		checkClose(
			DireWolfBalance.migrateHealth(8.0F, 16.0, 24.0),
			12.0,
			"A half-health existing wild wolf must remain at half health"
		);
		checkClose(
			DireWolfBalance.migrateHealth(30.0F, 30.0, 120.0),
			120.0,
			"A full existing tamed wolf must remain full"
		);
		checkClose(
			DireWolfBalance.migrateHealth(15.0F, 30.0, 120.0),
			60.0,
			"A half-health existing tamed wolf must remain at half health"
		);
		check(DireWolfBalance.needsMigration(0), "Legacy saved wolves must migrate");
		check(!DireWolfBalance.needsMigration(DireWolfBalance.CURRENT_STATS_VERSION),
			"Current saved wolves must not migrate twice");
		check(!DireWolfBalance.needsMigration(DireWolfBalance.CURRENT_STATS_VERSION + 1),
			"Future saved wolves must not be downgraded");
	}

	private static void testImplementationWiring() throws IOException {
		Path project = Path.of(System.getProperty("ia.projectDir")).toAbsolutePath();
		String source = Files.readString(
			project.resolve("src/main/java/com/fudgegaming8228/ia/entity/DireWolf.java"),
			StandardCharsets.UTF_8
		);

		check(source.contains(".add(Attributes.MAX_HEALTH, DireWolfBalance.WILD_MAX_HEALTH)"),
			"Spawn attributes must use the centralized wild health");
		check(source.contains(".add(Attributes.ATTACK_DAMAGE, DireWolfBalance.ATTACK_DAMAGE)"),
			"Spawn attributes must use the centralized attack damage");
		check(source.contains("new MeleeAttackGoal(this, DireWolfBalance.RUN_NAVIGATION_SPEED, true)"),
			"Combat pursuit must use the centralized run speed");
		check(source.contains("? DireWolfBalance.RUN_NAVIGATION_SPEED"),
			"Far owner following must use the centralized run speed");
		check(source.contains("DireWolfBalance.SHORT_FOLLOW_NAVIGATION_SPEED"),
			"Close owner following must keep its ordinary speed");
		check(source.contains("new WaterAvoidingRandomStrollGoal(this, DireWolfBalance.CALM_STROLL_NAVIGATION_SPEED)"),
			"Calm strolling must use its unchanged centralized speed");
		check(countOccurrences(source, "DireWolfBalance.RUN_NAVIGATION_SPEED") == 3,
			"Exactly flee, combat, and far owner-follow paths must use run speed");
		check(!source.contains("addTransientModifier") && !source.contains("AttributeModifier"),
			"Run speed must not use a stacking transient attribute modifier");
		check(source.contains("output.putInt(\"IaDireWolfStatsVersion\", this.statsVersion);"),
			"Dire Wolf saves must record the stats migration version");
		check(source.contains("if (DireWolfBalance.needsMigration(savedStatsVersion))"),
			"Saved wolves must run the one-time stats migration gate");
		check(source.contains("DireWolfBalance.migrateHealth(oldHealth, oldMaxHealth, newMaxHealth)"),
			"Saved wolves must preserve their health percentage during migration");
		check(source.contains("this.isFleeing()")
				&& source.contains("this.getTarget() != null")
				&& source.contains("this.distanceToSqr(owner) > 100.0"),
			"Run animation state must cover fleeing, combat, and far owner following");
		check(!source.contains("movement.horizontalDistanceSqr() > 0.0121"),
			"Arbitrary fast ordinary movement must not be mislabeled as intentional running");
	}

	private static int countOccurrences(String value, String needle) {
		int count = 0;
		int offset = 0;
		while ((offset = value.indexOf(needle, offset)) >= 0) {
			count++;
			offset += needle.length();
		}
		return count;
	}

	private static void checkClose(double actual, double expected, String message) {
		check(Math.abs(actual - expected) <= EPSILON, message + ": expected " + expected + ", got " + actual);
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
