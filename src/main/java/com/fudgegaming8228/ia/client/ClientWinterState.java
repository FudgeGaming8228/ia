package com.fudgegaming8228.ia.client;

import com.fudgegaming8228.ia.network.WinterSyncPayload;
import com.fudgegaming8228.ia.winter.BlizzardPhase;
import com.fudgegaming8228.ia.winter.WinterAtmosphere;
import com.fudgegaming8228.ia.winter.WinterEnvironment;
import com.fudgegaming8228.ia.winter.WinterStage;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

public final class ClientWinterState {
	private static final int EXPOSURE_SAMPLE_INTERVAL = 5;
	private static final float EXPOSURE_SMOOTHING = 0.035F;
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
	private static boolean blizzardManual;
	private static BlizzardPhase blizzardPhase = BlizzardPhase.INACTIVE;
	private static int blizzardPhaseTicksRemaining;
	private static int blizzardPhaseTotalTicks;
	private static float authoritativeBlizzardIntensity;
	private static float visualBlizzardIntensity;
	private static float windAngleRadians;
	private static long blizzardEventSeed;
	private static float targetSnowDensity = 0.7F;
	private static float visualSnowDensity = 0.7F;
	private static boolean constantSnow;
	private static float accumulationMultiplier = 0.15F;
	private static int snowDepthCap = 1;
	private static float blizzardFogStart = 1.5F;
	private static float blizzardFogEnd = 5.5F;
	private static float maximumWindStrength = 1.0F;
	private static float visualWindStrength;
	private static Set<Identifier> affectedDimensions = Set.of(Identifier.withDefaultNamespace("overworld"));
	private static float visualProgress;
	private static float snowBlend;
	private static float outdoorExposure;
	private static float targetOutdoorExposure;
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
		blizzardManual = payload.blizzardManual();
		blizzardPhase = payload.blizzardPhase();
		blizzardPhaseTicksRemaining = payload.blizzardPhaseTicksRemaining();
		blizzardPhaseTotalTicks = payload.blizzardPhaseTotalTicks();
		authoritativeBlizzardIntensity = payload.blizzardIntensity();
		windAngleRadians = payload.windAngleRadians();
		blizzardEventSeed = payload.blizzardEventSeed();
		targetSnowDensity = payload.snowDensity();
		constantSnow = payload.constantSnow();
		accumulationMultiplier = payload.accumulationMultiplier();
		snowDepthCap = payload.snowDepthCap();
		blizzardFogStart = payload.blizzardFogStart();
		blizzardFogEnd = payload.blizzardFogEnd();
		maximumWindStrength = payload.maximumWindStrength();
		if (!blizzardPhase.active() && authoritativeBlizzardIntensity <= 0.0F) {
			visualBlizzardIntensity = 0.0F;
			visualWindStrength = 0.0F;
		}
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
		snowBlend += (((snowing || constantSnow || blizzardPhase.active()) ? 1.0F : 0.0F) - snowBlend)
			* ((snowing || constantSnow) ? 0.08F : 0.035F);
		float derivedIntensity = estimatedBlizzardIntensity();
		visualBlizzardIntensity += (derivedIntensity - visualBlizzardIntensity)
			* (derivedIntensity > visualBlizzardIntensity ? 0.08F : 0.055F);
		visualSnowDensity += (targetSnowDensity - visualSnowDensity) * 0.08F;
		float targetWind = visualBlizzardIntensity * maximumWindStrength;
		visualWindStrength += (targetWind - visualWindStrength) * 0.08F;

		if (--exposureSampleCountdown <= 0) {
			exposureSampleCountdown = EXPOSURE_SAMPLE_INTERVAL;
			BlockPos cameraPosition = BlockPos.containing(minecraft.gameRenderer.mainCamera().position());
			targetOutdoorExposure = (float)WinterEnvironment.outdoorExposure(minecraft.level, cameraPosition);
		}
		outdoorExposure += (targetOutdoorExposure - outdoorExposure) * EXPOSURE_SMOOTHING;
	}

	public static boolean hasServerState() { return synchronizedWithServer; }
	public static boolean isAffected(ClientLevel level) {
		return synchronizedWithServer && level != null && affectedDimensions.contains(level.dimension().identifier());
	}
	public static double rawProgress() {
		long estimatedActiveTicks = activeTicks;
		if (advancing && !administrativelyPaused) {
			estimatedActiveTicks = saturatingAdd(activeTicks, Math.max(0L, localTicks - receivedAtLocalTick));
		}
		return Mth.clamp(estimatedActiveTicks / (double)Math.max(1L, totalTicks), 0.0, 1.0);
	}
	public static float visualProgress() { return Mth.clamp(visualProgress, 0.0F, 1.0F); }
	public static WinterStage stage() { return WinterStage.fromProgress(rawProgress()); }
	public static boolean isSnowing() { return snowing || constantSnow || blizzardPhase.active(); }
	public static float snowIntensity() {
		float alpha = 0.50F + 0.50F * Math.min(1.0F, visualSnowDensity / 5.25F);
		return Mth.clamp(snowBlend * alpha, 0.0F, 1.0F);
	}
	public static float snowDensity() { return Math.max(0.0F, visualSnowDensity); }
	public static float outdoorExposure() { return Mth.clamp(outdoorExposure, 0.0F, 1.0F); }
	public static boolean shouldForceGlobalSnow(ClientLevel level) {
		return isAffected(level)
			&& forceAllPrecipitationToSnow
			&& (isSnowing() || snowBlend > 0.01F);
	}
	public static boolean shouldSuppressVanillaRainEffects(ClientLevel level) {
		return shouldForceGlobalSnow(level);
	}
	public static boolean permanentSnowAtMaximum() { return permanentSnowAtMaximum; }
	public static float finalFogEndDistance() { return finalFogEndDistance; }
	public static int weatherTicksRemaining() { return weatherTicksRemaining; }
	public static long serverTick() { return serverTick; }
	public static boolean blizzardActive() { return blizzardPhase.active() || visualBlizzardIntensity > 0.01F; }
	public static boolean blizzardManual() { return blizzardManual; }
	public static BlizzardPhase blizzardPhase() { return blizzardPhase; }
	public static float blizzardIntensity() { return Mth.clamp(visualBlizzardIntensity, 0.0F, 1.0F); }
	public static float windAngleRadians() { return windAngleRadians; }
	public static long blizzardEventSeed() { return blizzardEventSeed; }
	public static float windStrength() { return Math.max(0.0F, visualWindStrength); }
	public static boolean constantSnow() { return constantSnow; }
	public static float accumulationMultiplier() { return accumulationMultiplier; }
	public static int snowDepthCap() { return snowDepthCap; }
	public static float blizzardFogStart() { return blizzardFogStart; }
	public static float blizzardFogEnd() { return blizzardFogEnd; }

	private static float estimatedBlizzardIntensity() {
		if (!blizzardPhase.active()) {
			return 0.0F;
		}
		long elapsed = Math.max(0L, localTicks - receivedAtLocalTick);
		int remaining = (int)Math.max(0L, blizzardPhaseTicksRemaining - elapsed);
		float derived = (float)WinterAtmosphere.blizzardIntensity(blizzardPhase, remaining, blizzardPhaseTotalTicks);
		if (Math.abs(derived - authoritativeBlizzardIntensity) > 0.2F && elapsed < 5L) {
			return authoritativeBlizzardIntensity;
		}
		return derived;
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
		blizzardManual = false;
		blizzardPhase = BlizzardPhase.INACTIVE;
		blizzardPhaseTicksRemaining = 0;
		blizzardPhaseTotalTicks = 0;
		authoritativeBlizzardIntensity = 0.0F;
		visualBlizzardIntensity = 0.0F;
		targetSnowDensity = 0.7F;
		visualSnowDensity = 0.7F;
		constantSnow = false;
		visualWindStrength = 0.0F;
		snowBlend = 0.0F;
		visualProgress = 0.0F;
		outdoorExposure = 0.0F;
		targetOutdoorExposure = 0.0F;
		exposureSampleCountdown = 0;
	}

	private static long saturatingAdd(long left, long right) {
		return right > 0L && left > Long.MAX_VALUE - right ? Long.MAX_VALUE : left + right;
	}
}
