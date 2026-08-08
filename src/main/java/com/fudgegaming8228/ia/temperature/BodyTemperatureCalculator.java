package com.fudgegaming8228.ia.temperature;

public final class BodyTemperatureCalculator {
	private BodyTemperatureCalculator() {
	}

	public static double outdoorTarget(
		double severity, double normalTemperature, double finalOutdoorTarget, double exponent
	) {
		double clampedSeverity = clamp01(severity);
		double target = normalTemperature
			- (normalTemperature - finalOutdoorTarget) * Math.pow(clampedSeverity, Math.max(0.0001, exponent));
		return clamp(target, Math.min(finalOutdoorTarget, normalTemperature), normalTemperature);
	}

	public static double shelterTargetBonus(double exposure, double fullShelterBonus) {
		return Math.max(0.0, fullShelterBonus) * (1.0 - clamp01(exposure));
	}

	public static double shelterCoolingMultiplier(double exposure, double fullShelterMultiplier) {
		double sheltered = clamp(fullShelterMultiplier, 0.0, 1.0);
		return sheltered + (1.0 - sheltered) * clamp01(exposure);
	}

	public static double passiveWarmingRate(double exposure, double outdoorRate, double indoorRate) {
		double shelter = 1.0 - clamp01(exposure);
		return Math.max(0.0, outdoorRate)
			+ (Math.max(0.0, indoorRate) - Math.max(0.0, outdoorRate)) * shelter;
	}

	public static double baseOutdoorCooling(double severity, double maximumRate, double exponent) {
		return Math.max(0.0, maximumRate) * Math.pow(clamp01(severity), Math.max(0.0001, exponent));
	}

	public static double snowfallMultiplier(boolean snowing, double exposure, double configuredMultiplier) {
		return snowing
			? 1.0 + (Math.max(1.0, configuredMultiplier) - 1.0) * clamp01(exposure)
			: 1.0;
	}

	public static double smoothFalloff(double distance, double radius) {
		if (!(radius > 0.0) || distance >= radius) {
			return 0.0;
		}
		double proximity = clamp01(1.0 - Math.max(0.0, distance) / radius);
		return proximity * proximity * (3.0 - 2.0 * proximity);
	}

	public static HeatCombined combineHeat(
		double strongestTarget,
		double totalTarget,
		double strongestWarming,
		double totalWarming,
		double secondaryFactor,
		double targetCap,
		double warmingCap
	) {
		double factor = clamp(secondaryFactor, 0.0, 1.0);
		double target = strongestTarget + factor * Math.max(0.0, totalTarget - strongestTarget);
		double warming = strongestWarming + factor * Math.max(0.0, totalWarming - strongestWarming);
		return new HeatCombined(
			clamp(target, 0.0, Math.max(0.0, targetCap)),
			clamp(warming, 0.0, Math.max(0.0, warmingCap))
		);
	}

	public static double armorWarmthDivisor(
		double helmetMultiplier,
		double chestMultiplier,
		double legsMultiplier,
		double bootsMultiplier,
		double helmetWeight,
		double chestWeight,
		double legsWeight,
		double bootsWeight
	) {
		return 1.0
			+ Math.max(0.0, helmetWeight) * Math.max(0.0, helmetMultiplier - 1.0)
			+ Math.max(0.0, chestWeight) * Math.max(0.0, chestMultiplier - 1.0)
			+ Math.max(0.0, legsWeight) * Math.max(0.0, legsMultiplier - 1.0)
			+ Math.max(0.0, bootsWeight) * Math.max(0.0, bootsMultiplier - 1.0);
	}

	public static double finalArmorWarmthDivisor(double baseDivisor, double insulationBonus) {
		if (!Double.isFinite(baseDivisor) || !Double.isFinite(insulationBonus)) {
			return 1.0;
		}
		return Math.max(1.0, baseDivisor + Math.max(0.0, insulationBonus));
	}

	public static double damageRateMultiplier(
		double temperature, double threshold, double zeroMultiplier, double negativeStepMultiplier
	) {
		if (temperature > threshold) {
			return 0.0;
		}
		double safeZero = Math.max(0.0001, zeroMultiplier);
		if (temperature >= 0.0) {
			return Math.pow(safeZero, (threshold - temperature) / Math.max(0.0001, threshold));
		}
		return safeZero * Math.pow(Math.max(0.0001, negativeStepMultiplier), -temperature / 10.0);
	}

	public static double moveToward(double current, double target, double ratePerSecond, double elapsedSeconds) {
		double amount = Math.max(0.0, ratePerSecond) * Math.max(0.0, elapsedSeconds);
		if (current > target) {
			return Math.max(target, current - amount);
		}
		if (current < target) {
			return Math.min(target, current + amount);
		}
		return current;
	}

	public static double powderSnowTarget(double localTarget, double powderTarget) {
		return Math.min(localTarget, powderTarget);
	}

	public static double powderSnowCooling(double existingCooling, double powderCooling, double armorDivisor) {
		return Math.max(existingCooling, Math.max(0.0, powderCooling) / Math.max(1.0, armorDivisor));
	}

	public static double clamp(double value, double minimum, double maximum) {
		if (!Double.isFinite(value)) {
			return minimum;
		}
		return Math.max(minimum, Math.min(maximum, value));
	}

	public static double clamp01(double value) {
		return clamp(value, 0.0, 1.0);
	}

	public record HeatCombined(double targetBonus, double warmingBonus) {
	}
}
