package com.fudgegaming8228.ia.config;

import java.util.List;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.ForgeConfigSpec;

public final class WinterConfig {
	public static final ForgeConfigSpec SPEC;

	public static final ForgeConfigSpec.IntValue DURATION_MINUTES;
	public static final ForgeConfigSpec.BooleanValue PAUSE_WITHOUT_PLAYERS;
	public static final ForgeConfigSpec.ConfigValue<List<? extends String>> AFFECTED_DIMENSIONS;
	public static final ForgeConfigSpec.BooleanValue FORCE_ALL_PRECIPITATION_TO_SNOW;
	public static final ForgeConfigSpec.DoubleValue FINAL_FOG_END_DISTANCE;
	public static final ForgeConfigSpec.BooleanValue PERMANENT_SNOW_AT_MAXIMUM;
	public static final ForgeConfigSpec.IntValue CONSTANT_SNOW_FROM_STAGE;

	public static final ForgeConfigSpec.DoubleValue[] STAGE_SNOW_DENSITY_MULTIPLIERS;
	public static final ForgeConfigSpec.DoubleValue BLIZZARD_PEAK_SNOW_DENSITY_MULTIPLIER;

	public static final ForgeConfigSpec.BooleanValue ENABLE_SNOW_ACCUMULATION;
	public static final ForgeConfigSpec.IntValue ACCUMULATION_RADIUS_CHUNKS;
	public static final ForgeConfigSpec.DoubleValue STAGE4_BASE_ATTEMPTS_PER_SECOND_PER_PLAYER;
	public static final ForgeConfigSpec.DoubleValue[] STAGE_ACCUMULATION_MULTIPLIERS;
	public static final ForgeConfigSpec.DoubleValue BLIZZARD_ACCUMULATION_MULTIPLIER;
	public static final ForgeConfigSpec.IntValue MAXIMUM_ORDINARY_ACCUMULATION_ATTEMPTS_PER_TICK;
	public static final ForgeConfigSpec.IntValue MAXIMUM_BLIZZARD_ACCUMULATION_ATTEMPTS_PER_TICK;
	public static final ForgeConfigSpec.IntValue[] STAGE_MAXIMUM_SNOW_LAYER_UNITS;
	public static final ForgeConfigSpec.IntValue BLIZZARD_ADDITIONAL_SNOW_LAYER_UNITS;
	public static final ForgeConfigSpec.IntValue ABSOLUTE_MAXIMUM_SNOW_LAYER_UNITS;

	public static final ForgeConfigSpec.BooleanValue ENABLE_NATURAL_BLIZZARDS;
	public static final ForgeConfigSpec.IntValue MINIMUM_NATURAL_BLIZZARD_STAGE;
	public static final ForgeConfigSpec.IntValue BLIZZARD_RAMP_IN_TICKS;
	public static final ForgeConfigSpec.IntValue BLIZZARD_RAMP_OUT_TICKS;
	public static final ForgeConfigSpec.IntValue FIRST_STAGE4_BLIZZARD_DELAY_MIN_TICKS;
	public static final ForgeConfigSpec.IntValue FIRST_STAGE4_BLIZZARD_DELAY_MAX_TICKS;
	public static final ForgeConfigSpec.IntValue[] BLIZZARD_PEAK_MIN_TICKS;
	public static final ForgeConfigSpec.IntValue[] BLIZZARD_PEAK_MAX_TICKS;
	public static final ForgeConfigSpec.IntValue[] BLIZZARD_GAP_MIN_TICKS;
	public static final ForgeConfigSpec.IntValue[] BLIZZARD_GAP_MAX_TICKS;
	public static final ForgeConfigSpec.DoubleValue BLIZZARD_OUTDOOR_TARGET_F;
	public static final ForgeConfigSpec.DoubleValue BLIZZARD_PEAK_WEATHER_COOLING_MULTIPLIER;
	public static final ForgeConfigSpec.DoubleValue BLIZZARD_FOG_START_BLOCKS;
	public static final ForgeConfigSpec.DoubleValue BLIZZARD_FOG_END_BLOCKS;
	public static final ForgeConfigSpec.DoubleValue BLIZZARD_MAXIMUM_VISUAL_WIND_STRENGTH;

	private static final double[] DEFAULT_DENSITIES = {0.70, 0.90, 1.20, 1.60, 2.20, 3.00, 4.00, 5.25};
	private static final double[] DEFAULT_ACCUMULATION = {0.15, 0.25, 0.45, 0.70, 1.00, 1.25, 1.55, 1.90};
	private static final int[] DEFAULT_DEPTHS = {1, 1, 2, 3, 4, 6, 8, 12};
	private static final int[] DEFAULT_PEAK_MIN = {1800, 1800, 1800, 1800, 1800, 2400, 3600, 4800};
	private static final int[] DEFAULT_PEAK_MAX = {3000, 3000, 3000, 3000, 3000, 4200, 6000, 7200};
	private static final int[] DEFAULT_GAP_MIN = {9600, 9600, 9600, 9600, 9600, 8400, 6000, 4800};
	private static final int[] DEFAULT_GAP_MAX = {14400, 14400, 14400, 14400, 14400, 12000, 9600, 7200};

	static {
		ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
		builder.push("winter");
		DURATION_MINUTES = builder.comment("Active-playtime minutes required for maximum winter.")
			.defineInRange("durationMinutes", 120, 1, 1_000_000);
		PAUSE_WITHOUT_PLAYERS = builder.comment("Pause active-time systems without a real non-spectator player.")
			.define("pauseWithoutPlayers", true);
		AFFECTED_DIMENSIONS = builder.defineListAllowEmpty(
			"affectedDimensions",
			List.of("minecraft:overworld"),
			value -> value instanceof String id && Identifier.tryParse(id) != null
		);
		FORCE_ALL_PRECIPITATION_TO_SNOW = builder.define("forceAllPrecipitationToSnow", true);
		FINAL_FOG_END_DISTANCE = builder.defineInRange("finalFogEndDistance", 7.0, 4.0, 64.0);
		PERMANENT_SNOW_AT_MAXIMUM = builder.comment("Legacy compatibility; Stage 4 constant snow supersedes this.")
			.define("permanentSnowAtMaximum", true);
		CONSTANT_SNOW_FROM_STAGE = builder.defineInRange("constantSnowFromStage", 4, 0, 7);

		builder.push("snowVisualDensity");
		STAGE_SNOW_DENSITY_MULTIPLIERS = doubles(
			builder,
			"stage%dSnowDensityMultiplier",
			DEFAULT_DENSITIES,
			0.0,
			32.0
		);
		BLIZZARD_PEAK_SNOW_DENSITY_MULTIPLIER =
			builder.defineInRange("blizzardPeakSnowDensityMultiplier", 8.0, 0.0, 32.0);
		builder.pop();

		builder.push("accumulation");
		ENABLE_SNOW_ACCUMULATION = builder.define("enableSnowAccumulation", true);
		ACCUMULATION_RADIUS_CHUNKS = builder.defineInRange("accumulationRadiusChunks", 4, 0, 16);
		STAGE4_BASE_ATTEMPTS_PER_SECOND_PER_PLAYER =
			builder.defineInRange("stage4BaseAttemptsPerSecondPerPlayer", 24.0, 0.0, 1000.0);
		STAGE_ACCUMULATION_MULTIPLIERS = doubles(
			builder,
			"stage%dAccumulationMultiplier",
			DEFAULT_ACCUMULATION,
			0.0,
			20.0
		);
		BLIZZARD_ACCUMULATION_MULTIPLIER =
			builder.defineInRange("blizzardAccumulationMultiplier", 3.75, 1.0, 20.0);
		MAXIMUM_ORDINARY_ACCUMULATION_ATTEMPTS_PER_TICK =
			builder.defineInRange("maximumOrdinaryAccumulationAttemptsPerTick", 12, 0, 1000);
		MAXIMUM_BLIZZARD_ACCUMULATION_ATTEMPTS_PER_TICK =
			builder.defineInRange("maximumBlizzardAccumulationAttemptsPerTick", 24, 0, 1000);
		STAGE_MAXIMUM_SNOW_LAYER_UNITS = ints(
			builder,
			"stage%dMaximumSnowLayerUnits",
			DEFAULT_DEPTHS,
			1,
			64
		);
		BLIZZARD_ADDITIONAL_SNOW_LAYER_UNITS =
			builder.defineInRange("blizzardAdditionalSnowLayerUnits", 4, 0, 32);
		ABSOLUTE_MAXIMUM_SNOW_LAYER_UNITS =
			builder.defineInRange("absoluteMaximumSnowLayerUnits", 16, 1, 64);
		builder.pop();

		builder.push("blizzard");
		ENABLE_NATURAL_BLIZZARDS = builder.define("enableNaturalBlizzards", true);
		MINIMUM_NATURAL_BLIZZARD_STAGE = builder.defineInRange("minimumNaturalBlizzardStage", 4, 0, 7);
		BLIZZARD_RAMP_IN_TICKS = builder.defineInRange("blizzardRampInTicks", 400, 1, 72000);
		BLIZZARD_RAMP_OUT_TICKS = builder.defineInRange("blizzardRampOutTicks", 600, 1, 72000);
		FIRST_STAGE4_BLIZZARD_DELAY_MIN_TICKS =
			builder.defineInRange("firstStage4BlizzardDelayMinTicks", 3600, 0, 1_000_000);
		FIRST_STAGE4_BLIZZARD_DELAY_MAX_TICKS =
			builder.defineInRange("firstStage4BlizzardDelayMaxTicks", 7200, 0, 1_000_000);
		BLIZZARD_PEAK_MIN_TICKS = ints(builder, "stage%dBlizzardPeakMinTicks", DEFAULT_PEAK_MIN, 1, 1_000_000);
		BLIZZARD_PEAK_MAX_TICKS = ints(builder, "stage%dBlizzardPeakMaxTicks", DEFAULT_PEAK_MAX, 1, 1_000_000);
		BLIZZARD_GAP_MIN_TICKS = ints(builder, "stage%dBlizzardGapMinTicks", DEFAULT_GAP_MIN, 0, 2_000_000);
		BLIZZARD_GAP_MAX_TICKS = ints(builder, "stage%dBlizzardGapMaxTicks", DEFAULT_GAP_MAX, 0, 2_000_000);
		BLIZZARD_OUTDOOR_TARGET_F = builder.defineInRange("blizzardOutdoorTargetF", -50.0, -10000.0, 10000.0);
		BLIZZARD_PEAK_WEATHER_COOLING_MULTIPLIER =
			builder.defineInRange("blizzardPeakWeatherCoolingMultiplier", 1.75, 1.0, 20.0);
		BLIZZARD_FOG_START_BLOCKS = builder.defineInRange("blizzardFogStartBlocks", 1.5, 0.0, 64.0);
		BLIZZARD_FOG_END_BLOCKS = builder.defineInRange("blizzardFogEndBlocks", 5.5, 0.25, 128.0);
		BLIZZARD_MAXIMUM_VISUAL_WIND_STRENGTH =
			builder.defineInRange("blizzardMaximumVisualWindStrength", 1.0, 0.0, 4.0);
		builder.pop();

		builder.pop();
		SPEC = builder.build();
	}

	private WinterConfig() {
	}

	public static long totalDurationTicks() {
		return Math.max(1L, value(DURATION_MINUTES)) * 60L * 20L;
	}

	public static boolean affects(ResourceKey<Level> dimension) {
		Identifier dimensionId = dimension.identifier();
		for (String configuredId : value(AFFECTED_DIMENSIONS)) {
			if (dimensionId.equals(Identifier.tryParse(configuredId))) {
				return true;
			}
		}
		return false;
	}

	public static double[] snowDensityAnchors() {
		return orderedValues(STAGE_SNOW_DENSITY_MULTIPLIERS);
	}

	public static double[] accumulationAnchors() {
		return orderedValues(STAGE_ACCUMULATION_MULTIPLIERS);
	}

	public static int maximumSnowLayerUnits(int stage) {
		int selected = 1;
		for (int index = 0; index <= Math.clamp(stage, 0, 7); index++) {
			selected = Math.max(selected, value(STAGE_MAXIMUM_SNOW_LAYER_UNITS[index]));
		}
		return Math.min(Math.max(1, value(ABSOLUTE_MAXIMUM_SNOW_LAYER_UNITS)), selected);
	}

	public static int peakMinimumTicks(int stage) {
		return orderedMinimum(BLIZZARD_PEAK_MIN_TICKS, BLIZZARD_PEAK_MAX_TICKS, stage);
	}

	public static int peakMaximumTicks(int stage) {
		return orderedMaximum(BLIZZARD_PEAK_MIN_TICKS, BLIZZARD_PEAK_MAX_TICKS, stage);
	}

	public static int gapMinimumTicks(int stage) {
		return orderedMinimum(BLIZZARD_GAP_MIN_TICKS, BLIZZARD_GAP_MAX_TICKS, stage);
	}

	public static int gapMaximumTicks(int stage) {
		return orderedMaximum(BLIZZARD_GAP_MIN_TICKS, BLIZZARD_GAP_MAX_TICKS, stage);
	}

	public static int firstBlizzardDelayMinimumTicks() {
		return Math.min(value(FIRST_STAGE4_BLIZZARD_DELAY_MIN_TICKS), value(FIRST_STAGE4_BLIZZARD_DELAY_MAX_TICKS));
	}

	public static int firstBlizzardDelayMaximumTicks() {
		return Math.max(value(FIRST_STAGE4_BLIZZARD_DELAY_MIN_TICKS), value(FIRST_STAGE4_BLIZZARD_DELAY_MAX_TICKS));
	}

	public static double blizzardOutdoorTargetF() {
		return Math.clamp(
			value(BLIZZARD_OUTDOOR_TARGET_F),
			BodyTemperatureConfig.minimumTemperature(),
			BodyTemperatureConfig.maximumStoredTemperature()
		);
	}

	public static float blizzardFogStart() {
		return Math.max(0.0F, value(BLIZZARD_FOG_START_BLOCKS).floatValue());
	}

	public static float blizzardFogEnd() {
		return Math.max(blizzardFogStart() + 0.25F, value(BLIZZARD_FOG_END_BLOCKS).floatValue());
	}

	private static ForgeConfigSpec.DoubleValue[] doubles(
		ForgeConfigSpec.Builder builder,
		String key,
		double[] defaults,
		double minimum,
		double maximum
	) {
		ForgeConfigSpec.DoubleValue[] result = new ForgeConfigSpec.DoubleValue[defaults.length];
		for (int stage = 0; stage < defaults.length; stage++) {
			result[stage] = builder.defineInRange(key.formatted(stage), defaults[stage], minimum, maximum);
		}
		return result;
	}

	private static ForgeConfigSpec.IntValue[] ints(
		ForgeConfigSpec.Builder builder,
		String key,
		int[] defaults,
		int minimum,
		int maximum
	) {
		ForgeConfigSpec.IntValue[] result = new ForgeConfigSpec.IntValue[defaults.length];
		for (int stage = 0; stage < defaults.length; stage++) {
			result[stage] = builder.defineInRange(key.formatted(stage), defaults[stage], minimum, maximum);
		}
		return result;
	}

	private static double[] orderedValues(ForgeConfigSpec.DoubleValue[] configured) {
		double[] result = new double[configured.length];
		double previous = 0.0;
		for (int index = 0; index < configured.length; index++) {
			double configuredValue = value(configured[index]);
			result[index] = Double.isFinite(configuredValue)
				? Math.max(previous, Math.max(0.0, configuredValue))
				: previous;
			previous = result[index];
		}
		return result;
	}

	private static int orderedMinimum(
		ForgeConfigSpec.IntValue[] minimums,
		ForgeConfigSpec.IntValue[] maximums,
		int stage
	) {
		int index = Math.clamp(stage, 0, 7);
		return Math.min(value(minimums[index]), value(maximums[index]));
	}

	private static int orderedMaximum(
		ForgeConfigSpec.IntValue[] minimums,
		ForgeConfigSpec.IntValue[] maximums,
		int stage
	) {
		int index = Math.clamp(stage, 0, 7);
		return Math.max(value(minimums[index]), value(maximums[index]));
	}

	public static <T> T value(ForgeConfigSpec.ConfigValue<T> configured) {
		try {
			return configured.get();
		} catch (IllegalStateException exception) {
			return configured.getDefault();
		}
	}
}
