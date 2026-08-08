package com.fudgegaming8228.ia.winter;

import com.fudgegaming8228.ia.config.WinterConfig;
import net.minecraft.util.Mth;

public final class WinterAtmosphere {
	private WinterAtmosphere() {
	}

	public static double baseSnowDensity(double progress) {
		return interpolate(progress, WinterConfig.snowDensityAnchors());
	}

	public static double snowDensity(double progress, double blizzardIntensity) {
		return Mth.lerp(
			smoothstep(blizzardIntensity),
			baseSnowDensity(progress),
			Math.max(0.0, WinterConfig.value(WinterConfig.BLIZZARD_PEAK_SNOW_DENSITY_MULTIPLIER))
		);
	}

	public static double baseAccumulationMultiplier(double progress) {
		return interpolate(progress, WinterConfig.accumulationAnchors());
	}

	public static double accumulationMultiplier(double progress, double blizzardIntensity) {
		return baseAccumulationMultiplier(progress) * Mth.lerp(
			smoothstep(blizzardIntensity),
			1.0,
			Math.max(1.0, WinterConfig.value(WinterConfig.BLIZZARD_ACCUMULATION_MULTIPLIER))
		);
	}

	public static double attemptsPerSecondPerPlayer(double progress, double blizzardIntensity) {
		return Math.max(0.0, WinterConfig.value(WinterConfig.STAGE4_BASE_ATTEMPTS_PER_SECOND_PER_PLAYER))
			* accumulationMultiplier(progress, blizzardIntensity);
	}

	public static int baseDepthCap(double progress) {
		int stage = WinterStage.fromProgress(progress).index();
		return WinterConfig.maximumSnowLayerUnits(stage);
	}

	public static int depthCap(double progress, double blizzardIntensity) {
		int base = baseDepthCap(progress);
		int additional = (int)Math.round(
			Math.max(0, WinterConfig.value(WinterConfig.BLIZZARD_ADDITIONAL_SNOW_LAYER_UNITS))
				* smoothstep(blizzardIntensity)
		);
		return Math.clamp(
			base + additional,
			1,
			Math.max(1, WinterConfig.value(WinterConfig.ABSOLUTE_MAXIMUM_SNOW_LAYER_UNITS))
		);
	}

	public static double blizzardIntensity(BlizzardPhase phase, int remainingTicks, int totalTicks) {
		if (phase == null || phase == BlizzardPhase.INACTIVE) {
			return 0.0;
		}
		if (phase == BlizzardPhase.PEAK) {
			return 1.0;
		}
		double total = Math.max(1, totalTicks);
		double remaining = Math.clamp(remainingTicks, 0, Math.max(1, totalTicks));
		double linear = phase == BlizzardPhase.RAMP_IN
			? 1.0 - remaining / total
			: remaining / total;
		return smoothstep(linear);
	}

	public static double blizzardAdjustedOutdoorTarget(double normalOutdoorTarget, double intensity) {
		return Mth.lerp(
			smoothstep(intensity),
			normalOutdoorTarget,
			WinterConfig.blizzardOutdoorTargetF()
		);
	}

	public static double weatherCoolingMultiplier(
		boolean snowing,
		double exposure,
		double normalSnowMultiplier,
		double blizzardIntensity
	) {
		if (!snowing) {
			return 1.0;
		}
		double normalBonus = Math.max(0.0, normalSnowMultiplier - 1.0);
		double peakBonus = Math.max(
			normalBonus,
			WinterConfig.value(WinterConfig.BLIZZARD_PEAK_WEATHER_COOLING_MULTIPLIER) - 1.0
		);
		double bonus = Mth.lerp(smoothstep(blizzardIntensity), normalBonus, peakBonus);
		return 1.0 + bonus * Math.clamp(exposure, 0.0, 1.0);
	}

	public static boolean constantSnow(double progress, boolean blizzardActive) {
		return blizzardActive
			|| WinterStage.fromProgress(progress).index() >= WinterConfig.value(WinterConfig.CONSTANT_SNOW_FROM_STAGE);
	}

	public static double smoothstep(double value) {
		double clamped = Math.clamp(value, 0.0, 1.0);
		return clamped * clamped * (3.0 - 2.0 * clamped);
	}

	private static double interpolate(double progress, double[] anchors) {
		double scaled = Math.clamp(progress, 0.0, 1.0) * WinterStage.COUNT;
		int lower = Math.min(WinterStage.COUNT - 1, (int)Math.floor(scaled));
		int upper = Math.min(WinterStage.COUNT - 1, lower + 1);
		double local = lower == upper ? 0.0 : scaled - lower;
		return Mth.lerp(smoothstep(local), Math.max(0.0, anchors[lower]), Math.max(0.0, anchors[upper]));
	}
}
