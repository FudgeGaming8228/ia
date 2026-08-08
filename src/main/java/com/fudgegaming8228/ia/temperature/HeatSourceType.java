package com.fudgegaming8228.ia.temperature;

import com.fudgegaming8228.ia.config.BodyTemperatureConfig;

public enum HeatSourceType {
	TORCH,
	FURNACE,
	FIRE,
	CAMPFIRE;

	public double radius() {
		return switch (this) {
			case TORCH -> BodyTemperatureConfig.TORCH_RADIUS.get();
			case FURNACE -> BodyTemperatureConfig.FURNACE_RADIUS.get();
			case FIRE -> BodyTemperatureConfig.FIRE_RADIUS.get();
			case CAMPFIRE -> BodyTemperatureConfig.CAMPFIRE_RADIUS.get();
		};
	}

	public double targetBonusF() {
		return switch (this) {
			case TORCH -> BodyTemperatureConfig.TORCH_TARGET_BONUS_F.get();
			case FURNACE -> BodyTemperatureConfig.FURNACE_TARGET_BONUS_F.get();
			case FIRE -> BodyTemperatureConfig.FIRE_TARGET_BONUS_F.get();
			case CAMPFIRE -> BodyTemperatureConfig.CAMPFIRE_TARGET_BONUS_F.get();
		};
	}

	public double warmingPerSecond() {
		return switch (this) {
			case TORCH -> BodyTemperatureConfig.TORCH_WARMING_PER_SECOND.get();
			case FURNACE -> BodyTemperatureConfig.FURNACE_WARMING_PER_SECOND.get();
			case FIRE -> BodyTemperatureConfig.FIRE_WARMING_PER_SECOND.get();
			case CAMPFIRE -> BodyTemperatureConfig.CAMPFIRE_WARMING_PER_SECOND.get();
		};
	}
}
