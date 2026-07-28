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

	static {
		ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();

		builder.push("winter");

		DURATION_MINUTES = builder
			.comment("Active-playtime minutes required for winter to reach maximum severity.")
			.defineInRange("durationMinutes", 120, 1, 1_000_000);

		PAUSE_WITHOUT_PLAYERS = builder
			.comment("Pause progression and the custom weather schedule when no real non-spectator player is online.")
			.define("pauseWithoutPlayers", true);

		AFFECTED_DIMENSIONS = builder
			.comment("Dimension identifiers whose client atmosphere is affected. The weather scheduler itself controls the Overworld.")
			.defineListAllowEmpty(
				"affectedDimensions",
				List.of("minecraft:overworld"),
				value -> value instanceof String id && Identifier.tryParse(id) != null
			);

		FORCE_ALL_PRECIPITATION_TO_SNOW = builder
			.comment("Render active precipitation as snow in every affected biome, including normally dry or warm biomes.")
			.define("forceAllPrecipitationToSnow", true);

		FINAL_FOG_END_DISTANCE = builder
			.comment("Outdoor fog end distance in blocks at maximum winter. Kept within a usable range.")
			.defineInRange("finalFogEndDistance", 7.0, 4.0, 64.0);

		PERMANENT_SNOW_AT_MAXIMUM = builder
			.comment("Force continuous snowfall once winter reaches maximum severity.")
			.define("permanentSnowAtMaximum", true);

		builder.pop();
		SPEC = builder.build();
	}

	private WinterConfig() {
	}

	public static long totalDurationTicks() {
		return Math.max(1L, DURATION_MINUTES.get()) * 60L * 20L;
	}

	public static boolean affects(ResourceKey<Level> dimension) {
		Identifier dimensionId = dimension.identifier();
		for (String configuredId : AFFECTED_DIMENSIONS.get()) {
			Identifier parsed = Identifier.tryParse(configuredId);
			if (dimensionId.equals(parsed)) {
				return true;
			}
		}
		return false;
	}
}
