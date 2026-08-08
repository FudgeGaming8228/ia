package com.fudgegaming8228.ia.client;

import com.fudgegaming8228.ia.network.BodyTemperatureSyncPayload;
import net.minecraft.client.Minecraft;

public final class ClientBodyTemperatureState {
	private static boolean synchronizedWithServer;
	private static double displayedTemperatureF = 98.0;
	private static double synchronizedTemperatureF = 98.0;
	private static double localTargetF = 98.0;
	private static double signedRateFPerSecond;
	private static boolean powderSnow;
	private static boolean frozenHearts;
	private static byte trend;
	private static double minimumTemperatureF = -50.0;
	private static double normalTemperatureF = 98.0;
	private static double frozenThresholdF = 30.0;
	private static double damageThresholdF = 10.0;
	private static int ticksSinceSync;

	private ClientBodyTemperatureState() {
	}

	public static void accept(BodyTemperatureSyncPayload payload) {
		if (!synchronizedWithServer) {
			displayedTemperatureF = payload.temperatureF();
		}
		synchronizedWithServer = true;
		synchronizedTemperatureF = payload.temperatureF();
		localTargetF = payload.localTargetF();
		signedRateFPerSecond = payload.signedRateFPerSecond();
		powderSnow = payload.powderSnow();
		frozenHearts = payload.frozenHearts();
		trend = payload.trend();
		minimumTemperatureF = payload.minimumTemperatureF();
		normalTemperatureF = payload.normalTemperatureF();
		frozenThresholdF = payload.frozenThresholdF();
		damageThresholdF = payload.damageThresholdF();
		ticksSinceSync = 0;
	}

	public static void tick(Minecraft minecraft) {
		if (minecraft.level == null || minecraft.player == null) {
			reset();
			return;
		}
		if (!synchronizedWithServer) {
			return;
		}
		ticksSinceSync++;
		double prediction = synchronizedTemperatureF + signedRateFPerSecond * Math.min(ticksSinceSync, 20) / 20.0;
		if (signedRateFPerSecond > 0.0) {
			prediction = Math.min(prediction, localTargetF);
		} else if (signedRateFPerSecond < 0.0) {
			prediction = Math.max(prediction, localTargetF);
		}
		prediction = Math.max(
			Math.min(synchronizedTemperatureF, localTargetF),
			Math.min(Math.max(synchronizedTemperatureF, localTargetF), prediction)
		);
		displayedTemperatureF += (prediction - displayedTemperatureF) * 0.2;
	}

	public static boolean hasServerState() { return synchronizedWithServer; }
	public static double displayedTemperatureF() { return displayedTemperatureF; }
	public static double localTargetF() { return localTargetF; }
	public static double signedRateFPerSecond() { return signedRateFPerSecond; }
	public static boolean powderSnow() { return powderSnow; }
	public static boolean frozenHearts() { return frozenHearts; }
	public static byte trend() { return trend; }
	public static double minimumTemperatureF() { return minimumTemperatureF; }
	public static double normalTemperatureF() { return normalTemperatureF; }
	public static double frozenThresholdF() { return frozenThresholdF; }
	public static double damageThresholdF() { return damageThresholdF; }

	private static void reset() {
		synchronizedWithServer = false;
		displayedTemperatureF = 98.0;
		synchronizedTemperatureF = 98.0;
		localTargetF = 98.0;
		signedRateFPerSecond = 0.0;
		powderSnow = false;
		frozenHearts = false;
		trend = 0;
		ticksSinceSync = 0;
	}
}
