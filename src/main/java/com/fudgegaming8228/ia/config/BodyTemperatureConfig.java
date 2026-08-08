package com.fudgegaming8228.ia.config;

import net.minecraftforge.common.ForgeConfigSpec;

public final class BodyTemperatureConfig {
	public static final ForgeConfigSpec SPEC;

	public static final ForgeConfigSpec.DoubleValue NORMAL_TEMPERATURE_F;
	public static final ForgeConfigSpec.DoubleValue MINIMUM_TEMPERATURE_F;
	public static final ForgeConfigSpec.DoubleValue MAXIMUM_STORED_TEMPERATURE_F;
	public static final ForgeConfigSpec.BooleanValue RESET_TEMPERATURE_ON_DEATH;
	public static final ForgeConfigSpec.BooleanValue AFFECT_CREATIVE_PLAYERS;
	public static final ForgeConfigSpec.DoubleValue FROZEN_HEART_THRESHOLD_F;
	public static final ForgeConfigSpec.DoubleValue FROZEN_HEART_EXIT_THRESHOLD_F;
	public static final ForgeConfigSpec.DoubleValue HYPOTHERMIA_DAMAGE_THRESHOLD_F;
	public static final ForgeConfigSpec.DoubleValue FINAL_OUTDOOR_TARGET_F;
	public static final ForgeConfigSpec.DoubleValue OUTDOOR_TARGET_EXPONENT;
	public static final ForgeConfigSpec.DoubleValue MAXIMUM_OUTDOOR_COOLING_PER_SECOND;
	public static final ForgeConfigSpec.DoubleValue OUTDOOR_COOLING_EXPONENT;
	public static final ForgeConfigSpec.DoubleValue SNOWFALL_COOLING_MULTIPLIER;
	public static final ForgeConfigSpec.DoubleValue FULL_SHELTER_TARGET_BONUS_F;
	public static final ForgeConfigSpec.DoubleValue FULL_SHELTER_COOLING_MULTIPLIER;
	public static final ForgeConfigSpec.DoubleValue PASSIVE_OUTDOOR_WARMING_PER_SECOND;
	public static final ForgeConfigSpec.DoubleValue PASSIVE_INDOOR_WARMING_PER_SECOND;
	public static final ForgeConfigSpec.DoubleValue POWDER_SNOW_TARGET_F;
	public static final ForgeConfigSpec.DoubleValue POWDER_SNOW_COOLING_PER_SECOND;
	public static final ForgeConfigSpec.DoubleValue HYPOTHERMIA_DAMAGE_AMOUNT;
	public static final ForgeConfigSpec.IntValue BASE_DAMAGE_INTERVAL_TICKS_AT_10F;
	public static final ForgeConfigSpec.DoubleValue ZERO_DEGREE_RATE_MULTIPLIER;
	public static final ForgeConfigSpec.DoubleValue NEGATIVE_TEN_DEGREE_STEP_MULTIPLIER;
	public static final ForgeConfigSpec.DoubleValue NETHERITE_WARMTH_DIVISOR;
	public static final ForgeConfigSpec.DoubleValue LEATHER_WARMTH_DIVISOR;
	public static final ForgeConfigSpec.DoubleValue GOLD_WARMTH_DIVISOR;
	public static final ForgeConfigSpec.DoubleValue DIAMOND_WARMTH_DIVISOR;
	public static final ForgeConfigSpec.DoubleValue IRON_WARMTH_DIVISOR;
	public static final ForgeConfigSpec.DoubleValue CHAINMAIL_WARMTH_DIVISOR;
	public static final ForgeConfigSpec.DoubleValue HELMET_WARMTH_WEIGHT;
	public static final ForgeConfigSpec.DoubleValue CHESTPLATE_WARMTH_WEIGHT;
	public static final ForgeConfigSpec.DoubleValue LEGGINGS_WARMTH_WEIGHT;
	public static final ForgeConfigSpec.DoubleValue BOOTS_WARMTH_WEIGHT;
	public static final ForgeConfigSpec.DoubleValue TORCH_RADIUS;
	public static final ForgeConfigSpec.DoubleValue TORCH_TARGET_BONUS_F;
	public static final ForgeConfigSpec.DoubleValue TORCH_WARMING_PER_SECOND;
	public static final ForgeConfigSpec.DoubleValue FURNACE_RADIUS;
	public static final ForgeConfigSpec.DoubleValue FURNACE_TARGET_BONUS_F;
	public static final ForgeConfigSpec.DoubleValue FURNACE_WARMING_PER_SECOND;
	public static final ForgeConfigSpec.DoubleValue FIRE_RADIUS;
	public static final ForgeConfigSpec.DoubleValue FIRE_TARGET_BONUS_F;
	public static final ForgeConfigSpec.DoubleValue FIRE_WARMING_PER_SECOND;
	public static final ForgeConfigSpec.DoubleValue CAMPFIRE_RADIUS;
	public static final ForgeConfigSpec.DoubleValue CAMPFIRE_TARGET_BONUS_F;
	public static final ForgeConfigSpec.DoubleValue CAMPFIRE_WARMING_PER_SECOND;
	public static final ForgeConfigSpec.DoubleValue SECONDARY_HEAT_CONTRIBUTION_FACTOR;
	public static final ForgeConfigSpec.DoubleValue MAXIMUM_COMBINED_HEAT_TARGET_BONUS_F;
	public static final ForgeConfigSpec.DoubleValue MAXIMUM_COMBINED_HEAT_WARMING_PER_SECOND;
	public static final ForgeConfigSpec.IntValue TEMPERATURE_UPDATE_INTERVAL_TICKS;
	public static final ForgeConfigSpec.IntValue HEAT_SCAN_INTERVAL_TICKS;
	public static final ForgeConfigSpec.IntValue ORDINARY_SYNC_INTERVAL_TICKS;
	public static final ForgeConfigSpec.DoubleValue SYNC_TEMPERATURE_DIFFERENCE_F;

	static {
		ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
		builder.comment("Server-authoritative player body-temperature balance.").push("bodyTemperature");

		builder.push("core");
		NORMAL_TEMPERATURE_F = value(builder, "normalTemperatureF", 98.0, -100.0, 200.0);
		MINIMUM_TEMPERATURE_F = value(builder, "minimumTemperatureF", -50.0, -200.0, 97.9);
		MAXIMUM_STORED_TEMPERATURE_F = value(builder, "maximumStoredTemperatureF", 110.0, 98.0, 300.0);
		RESET_TEMPERATURE_ON_DEATH = builder.define("resetTemperatureOnDeath", true);
		AFFECT_CREATIVE_PLAYERS = builder.define("affectCreativePlayers", false);
		builder.pop();

		builder.push("thresholds");
		FROZEN_HEART_THRESHOLD_F = value(builder, "frozenHeartThresholdF", 30.0, -100.0, 100.0);
		FROZEN_HEART_EXIT_THRESHOLD_F = value(builder, "frozenHeartExitThresholdF", 32.0, -100.0, 100.0);
		HYPOTHERMIA_DAMAGE_THRESHOLD_F = value(builder, "hypothermiaDamageThresholdF", 10.0, -100.0, 100.0);
		builder.pop();

		builder.push("winter");
		FINAL_OUTDOOR_TARGET_F = value(builder, "finalOutdoorTargetF", -40.0, -150.0, 98.0);
		OUTDOOR_TARGET_EXPONENT = value(builder, "outdoorTargetExponent", 1.6, 0.01, 10.0);
		MAXIMUM_OUTDOOR_COOLING_PER_SECOND = value(builder, "maximumOutdoorCoolingPerSecond", 1.5, 0.0, 100.0);
		OUTDOOR_COOLING_EXPONENT = value(builder, "outdoorCoolingExponent", 1.5, 0.01, 10.0);
		SNOWFALL_COOLING_MULTIPLIER = value(builder, "snowfallCoolingMultiplier", 1.25, 1.0, 10.0);
		builder.pop();

		builder.push("shelter");
		FULL_SHELTER_TARGET_BONUS_F = value(builder, "fullShelterTargetBonusF", 30.0, 0.0, 200.0);
		FULL_SHELTER_COOLING_MULTIPLIER = value(builder, "fullShelterCoolingMultiplier", 0.4, 0.01, 1.0);
		PASSIVE_OUTDOOR_WARMING_PER_SECOND = value(builder, "passiveOutdoorWarmingPerSecond", 0.5, 0.0, 100.0);
		PASSIVE_INDOOR_WARMING_PER_SECOND = value(builder, "passiveIndoorWarmingPerSecond", 1.0, 0.0, 100.0);
		builder.pop();

		builder.push("powderSnow");
		POWDER_SNOW_TARGET_F = value(builder, "powderSnowTargetF", 10.0, -100.0, 100.0);
		POWDER_SNOW_COOLING_PER_SECOND = value(builder, "powderSnowCoolingPerSecond", 4.0, 0.0, 100.0);
		builder.pop();

		builder.push("damage");
		HYPOTHERMIA_DAMAGE_AMOUNT = value(builder, "hypothermiaDamageAmount", 1.0, 0.0, 100.0);
		BASE_DAMAGE_INTERVAL_TICKS_AT_10F = builder.defineInRange("baseDamageIntervalTicksAt10F", 100, 1, 72000);
		ZERO_DEGREE_RATE_MULTIPLIER = value(builder, "zeroDegreeRateMultiplier", 1.2, 0.01, 100.0);
		NEGATIVE_TEN_DEGREE_STEP_MULTIPLIER = value(builder, "negativeTenDegreeStepMultiplier", 1.35, 0.01, 100.0);
		builder.pop();

		builder.push("armor");
		NETHERITE_WARMTH_DIVISOR = value(builder, "netheriteWarmthDivisor", 2.0, 1.0, 20.0);
		LEATHER_WARMTH_DIVISOR = value(builder, "leatherWarmthDivisor", 1.8, 1.0, 20.0);
		GOLD_WARMTH_DIVISOR = value(builder, "goldWarmthDivisor", 1.5, 1.0, 20.0);
		DIAMOND_WARMTH_DIVISOR = value(builder, "diamondWarmthDivisor", 1.3, 1.0, 20.0);
		IRON_WARMTH_DIVISOR = value(builder, "ironWarmthDivisor", 1.2, 1.0, 20.0);
		CHAINMAIL_WARMTH_DIVISOR = value(builder, "chainmailWarmthDivisor", 1.0, 1.0, 20.0);
		HELMET_WARMTH_WEIGHT = value(builder, "helmetWarmthWeight", 0.15, 0.0, 1.0);
		CHESTPLATE_WARMTH_WEIGHT = value(builder, "chestplateWarmthWeight", 0.40, 0.0, 1.0);
		LEGGINGS_WARMTH_WEIGHT = value(builder, "leggingsWarmthWeight", 0.30, 0.0, 1.0);
		BOOTS_WARMTH_WEIGHT = value(builder, "bootsWarmthWeight", 0.15, 0.0, 1.0);
		builder.pop();

		builder.push("heatSources");
		TORCH_RADIUS = value(builder, "torchRadius", 3.5, 0.0, 6.0);
		TORCH_TARGET_BONUS_F = value(builder, "torchTargetBonusF", 35.0, 0.0, 500.0);
		TORCH_WARMING_PER_SECOND = value(builder, "torchWarmingPerSecond", 0.75, 0.0, 100.0);
		FURNACE_RADIUS = value(builder, "furnaceRadius", 4.5, 0.0, 6.0);
		FURNACE_TARGET_BONUS_F = value(builder, "furnaceTargetBonusF", 65.0, 0.0, 500.0);
		FURNACE_WARMING_PER_SECOND = value(builder, "furnaceWarmingPerSecond", 1.5, 0.0, 100.0);
		FIRE_RADIUS = value(builder, "fireRadius", 5.0, 0.0, 6.0);
		FIRE_TARGET_BONUS_F = value(builder, "fireTargetBonusF", 100.0, 0.0, 500.0);
		FIRE_WARMING_PER_SECOND = value(builder, "fireWarmingPerSecond", 2.5, 0.0, 100.0);
		CAMPFIRE_RADIUS = value(builder, "campfireRadius", 6.0, 0.0, 6.0);
		CAMPFIRE_TARGET_BONUS_F = value(builder, "campfireTargetBonusF", 120.0, 0.0, 500.0);
		CAMPFIRE_WARMING_PER_SECOND = value(builder, "campfireWarmingPerSecond", 3.0, 0.0, 100.0);
		SECONDARY_HEAT_CONTRIBUTION_FACTOR = value(builder, "secondaryHeatContributionFactor", 0.25, 0.0, 1.0);
		MAXIMUM_COMBINED_HEAT_TARGET_BONUS_F = value(builder, "maximumCombinedHeatTargetBonusF", 140.0, 0.0, 1000.0);
		MAXIMUM_COMBINED_HEAT_WARMING_PER_SECOND = value(builder, "maximumCombinedHeatWarmingPerSecond", 4.0, 0.0, 100.0);
		builder.pop();

		builder.push("performance");
		TEMPERATURE_UPDATE_INTERVAL_TICKS = builder.defineInRange("temperatureUpdateIntervalTicks", 10, 1, 1200);
		HEAT_SCAN_INTERVAL_TICKS = builder.defineInRange("heatScanIntervalTicks", 20, 1, 1200);
		ORDINARY_SYNC_INTERVAL_TICKS = builder.defineInRange("ordinarySyncIntervalTicks", 20, 1, 1200);
		SYNC_TEMPERATURE_DIFFERENCE_F = value(builder, "syncTemperatureDifferenceF", 0.1, 0.001, 100.0);
		builder.pop();
		builder.pop();
		SPEC = builder.build();
	}

	private BodyTemperatureConfig() {
	}

	private static ForgeConfigSpec.DoubleValue value(
		ForgeConfigSpec.Builder builder, String name, double defaultValue, double minimum, double maximum
	) {
		return builder.defineInRange(name, defaultValue, minimum, maximum);
	}

	public static double normalTemperature() {
		return finite(configured(NORMAL_TEMPERATURE_F), 98.0);
	}

	public static double minimumTemperature() {
		return Math.min(finite(configured(MINIMUM_TEMPERATURE_F), -50.0), normalTemperature() - 0.1);
	}

	public static double maximumStoredTemperature() {
		return Math.max(finite(configured(MAXIMUM_STORED_TEMPERATURE_F), 110.0), normalTemperature());
	}

	public static double frozenHeartThreshold() {
		return Math.max(damageThreshold(), Math.min(normalTemperature(), configured(FROZEN_HEART_THRESHOLD_F)));
	}

	public static double frozenHeartExitThreshold() {
		return Math.max(frozenHeartThreshold(), configured(FROZEN_HEART_EXIT_THRESHOLD_F));
	}

	public static double damageThreshold() {
		return Math.clamp(
			configured(HYPOTHERMIA_DAMAGE_THRESHOLD_F),
			minimumTemperature() + 0.1,
			normalTemperature()
		);
	}

	private static double finite(double value, double fallback) {
		return Double.isFinite(value) ? value : fallback;
	}

	private static <T> T configured(ForgeConfigSpec.ConfigValue<T> value) {
		try {
			return value.get();
		} catch (IllegalStateException exception) {
			return value.getDefault();
		}
	}
}
