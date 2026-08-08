package com.fudgegaming8228.ia.temperature;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public final class BodyTemperatureApi {
	private BodyTemperatureApi() {
	}

	public static BodyTemperatureData get(Player player) {
		return player.getCapability(BodyTemperatureCapabilities.BODY_TEMPERATURE)
			.orElseThrow(() -> new IllegalStateException("Body-temperature capability is missing from player"));
	}

	public static double getTemperatureF(Player player) {
		return get(player).temperatureF();
	}

	public static void setTemperatureF(ServerPlayer player, double temperatureF) {
		BodyTemperatureData data = get(player);
		data.setTemperatureF(temperatureF);
		BodyTemperatureManager.syncNow(player, data);
	}

	public static boolean hasFrozenHearts(Player player) {
		return get(player).frozenHearts();
	}

	public static boolean hasHypothermia(Player player) {
		return get(player).temperatureF()
			<= com.fudgegaming8228.ia.config.BodyTemperatureConfig.damageThreshold();
	}

	public static double getEnvironmentalTargetF(Player player) {
		return get(player).localTargetF();
	}

	public static double getSignedRateFPerSecond(Player player) {
		return get(player).signedRateFPerSecond();
	}

	public static double getArmorWarmthDivisor(Player player) {
		return get(player).armorWarmthDivisor();
	}

	public static double getOutdoorExposure(Player player) {
		return get(player).outdoorExposure();
	}

	public static HeatSourceScanner.Result getCachedHeat(Player player) {
		BodyTemperatureData data = get(player);
		return new HeatSourceScanner.Result(
			data.combinedHeatTargetBonus(),
			data.combinedHeatWarmingBonus(),
			data.strongestHeatSource()
		);
	}
}
