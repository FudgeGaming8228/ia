package com.fudgegaming8228.ia.client;

import com.fudgegaming8228.ia.network.WinterSyncPayload;
import com.fudgegaming8228.ia.winter.WinterEnvironment;
import com.fudgegaming8228.ia.winter.WinterStage;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

public final class ClientWinterState {
	private static final int EXPOSURE_SAMPLE_INTERVAL = 10;

	private static boolean synchronizedWithServer;
	private static long localTicks;
	private static long receivedAtLocalTick;
	private static long activeTicks;
	private static long totalTicks = 1L;
	private static boolean administrativelyPaused;
	private static boolean advancing;
	private static boolean snowing;
	private static int weatherTicksRemaining;
	private static long serverTick;
	private static boolean forceAllPrecipitationToSnow = true;
	private static boolean permanentSnowAtMaximum = true;
	private static float finalFogEndDistance = 7.0F;
	private static Set<Identifier> affectedDimensions = Set.of(Identifier.withDefaultNamespace("overworld"));

	private static float visualProgress;
	private static float snowBlend;
	private static float outdoorExposure;
	private static int exposureSampleCountdown;

	private ClientWinterState() {
	}

	public static void accept(WinterSyncPayload payload) {
		synchronizedWithServer = true;
		activeTicks = Math.max(0L, payload.activeTicks());
		totalTicks = Math.max(1L, payload.totalTicks());
		administrativelyPaused = payload.administrativelyPaused();
		advancing = payload.advancing();
		snowing = payload.snowing();
		weatherTicksRemaining = Math.max(0, payload.weatherTicksRemaining());
		serverTick = payload.serverTick();
		forceAllPrecipitationToSnow = payload.forceAllPrecipitationToSnow();
		permanentSnowAtMaximum = payload.permanentSnowAtMaximum();
		finalFogEndDistance = Math.clamp(payload.finalFogEndDistance(), 4.0F, 64.0F);
		affectedDimensions = payload.affectedDimensions().stream().collect(Collectors.toUnmodifiableSet());
		receivedAtLocalTick = localTicks;
	}

	public static void tick(Minecraft minecraft) {
		if (minecraft.level == null || minecraft.player == null) {
			reset();
			return;
		}

		localTicks++;
		float targetProgress = (float)rawProgress();
		visualProgress += (targetProgress - visualProgress) * (targetProgress > visualProgress ? 0.04F : 0.12F);
		snowBlend += ((snowing ? 1.0F : 0.0F) - snowBlend) * (snowing ? 0.08F : 0.035F);

		if (--exposureSampleCountdown <= 0) {
			exposureSampleCountdown = EXPOSURE_SAMPLE_INTERVAL;
			float sample = (float)WinterEnvironment.outdoorExposure(minecraft.level, minecraft.player.blockPosition());
			float speed = sample > outdoorExposure ? 0.28F : 0.16F;
			outdoorExposure += (sample - outdoorExposure) * speed;
		}
	}

	public static boolean hasServerState() {
		return synchronizedWithServer;
	}

	public static boolean isAffected(ClientLevel level) {
		return synchronizedWithServer && level != null && affectedDimensions.contains(level.dimension().identifier());
	}

	public static double rawProgress() {
		long estimatedActiveTicks = activeTicks;
		if (advancing && !administrativelyPaused) {
			long elapsed = Math.max(0L, localTicks - receivedAtLocalTick);
			estimatedActiveTicks = saturatingAdd(activeTicks, elapsed);
		}
		return Mth.clamp(estimatedActiveTicks / (double)Math.max(1L, totalTicks), 0.0, 1.0);
	}

	public static float visualProgress() {
		return Mth.clamp(visualProgress, 0.0F, 1.0F);
	}

	public static WinterStage stage() {
		return WinterStage.fromProgress(rawProgress());
	}

	public static boolean isSnowing() {
		return snowing;
	}

	public static float snowIntensity() {
		if (!snowing) {
			return snowBlend;
		}
		float severity = (float)WinterEnvironment.smoothstep(visualProgress());
		return Mth.clamp(snowBlend * (0.35F + 0.65F * severity), 0.0F, 1.0F);
	}

	public static float outdoorExposure() {
		return Mth.clamp(outdoorExposure, 0.0F, 1.0F);
	}

	public static boolean shouldForceGlobalSnow(ClientLevel level) {
		return isAffected(level) && forceAllPrecipitationToSnow && (snowing || snowBlend > 0.01F);
	}

	public static boolean permanentSnowAtMaximum() {
		return permanentSnowAtMaximum;
	}

	public static float finalFogEndDistance() {
		return finalFogEndDistance;
	}

	public static int weatherTicksRemaining() {
		return weatherTicksRemaining;
	}

	public static long serverTick() {
		return serverTick;
	}

	private static void reset() {
		synchronizedWithServer = false;
		receivedAtLocalTick = localTicks;
		activeTicks = 0L;
		totalTicks = 1L;
		administrativelyPaused = false;
		advancing = false;
		snowing = false;
		weatherTicksRemaining = 0;
		snowBlend = 0.0F;
		visualProgress = 0.0F;
		outdoorExposure = 0.0F;
		exposureSampleCountdown = 0;
	}

	private static long saturatingAdd(long left, long right) {
		if (right > 0L && left > Long.MAX_VALUE - right) {
			return Long.MAX_VALUE;
		}
		return left + right;
	}
}
