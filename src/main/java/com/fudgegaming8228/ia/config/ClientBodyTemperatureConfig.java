package com.fudgegaming8228.ia.config;

import net.minecraftforge.common.ForgeConfigSpec;

public final class ClientBodyTemperatureConfig {
	public static final ForgeConfigSpec SPEC;
	public static final ForgeConfigSpec.BooleanValue SHOW_BODY_TEMPERATURE_HUD;
	public static final ForgeConfigSpec.IntValue HUD_OFFSET_X;
	public static final ForgeConfigSpec.IntValue HUD_OFFSET_Y;
	public static final ForgeConfigSpec.BooleanValue SHOW_DECIMAL_TEMPERATURE;
	public static final ForgeConfigSpec.BooleanValue SHOW_TEMPERATURE_STATUS;

	static {
		ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
		builder.push("bodyTemperatureHud");
		SHOW_BODY_TEMPERATURE_HUD = builder.define("showBodyTemperatureHud", true);
		HUD_OFFSET_X = builder.defineInRange("hudOffsetX", 8, -10000, 10000);
		HUD_OFFSET_Y = builder.defineInRange("hudOffsetY", 8, -10000, 10000);
		SHOW_DECIMAL_TEMPERATURE = builder.define("showDecimalTemperature", true);
		SHOW_TEMPERATURE_STATUS = builder.define("showTemperatureStatus", true);
		builder.pop();
		SPEC = builder.build();
	}

	private ClientBodyTemperatureConfig() {
	}

	public static boolean showBodyTemperatureHud() {
		return getOrDefault(SHOW_BODY_TEMPERATURE_HUD, true);
	}

	public static int hudOffsetX() {
		return getOrDefault(HUD_OFFSET_X, 8);
	}

	public static int hudOffsetY() {
		return getOrDefault(HUD_OFFSET_Y, 8);
	}

	public static boolean showDecimalTemperature() {
		return getOrDefault(SHOW_DECIMAL_TEMPERATURE, true);
	}

	public static boolean showTemperatureStatus() {
		return getOrDefault(SHOW_TEMPERATURE_STATUS, true);
	}

	private static <T> T getOrDefault(ForgeConfigSpec.ConfigValue<T> value, T fallback) {
		try {
			T configured = value.get();
			return configured == null ? fallback : configured;
		} catch (RuntimeException exception) {
			return fallback;
		}
	}
}
