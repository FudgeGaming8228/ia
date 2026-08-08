package com.fudgegaming8228.ia.winter;

import com.fudgegaming8228.ia.config.WinterConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.levelgen.Heightmap;

public final class WinterEnvironment {
	private static final int[] SAMPLE_OFFSETS = {
		0, 0,
		-3, -3,
		0, -3,
		3, -3,
		-3, 0,
		3, 0,
		-3, 3,
		0, 3,
		3, 3
	};

	private WinterEnvironment() {
	}

	public static double globalProgress(MinecraftServer server) {
		return WinterProgressionManager.getData(server).progress(WinterConfig.totalDurationTicks());
	}

	public static WinterStage globalStage(MinecraftServer server) {
		return WinterStage.fromProgress(globalProgress(server));
	}

	public static boolean isSnowing(MinecraftServer server) {
		WinterSavedData data = WinterProgressionManager.getData(server);
		return data.weatherState() == WinterWeatherState.SNOWING || data.blizzardActive();
	}

	public static double blizzardIntensity(MinecraftServer server) {
		return WinterProgressionManager.getData(server).blizzardIntensity();
	}

	public static BlizzardPhase blizzardPhase(MinecraftServer server) {
		return WinterProgressionManager.getData(server).blizzardPhase();
	}

	public static float blizzardWindAngle(MinecraftServer server) {
		return WinterProgressionManager.getData(server).blizzardWindAngleRadians();
	}

	public static double snowDensity(MinecraftServer server) {
		WinterSavedData data = WinterProgressionManager.getData(server);
		return WinterAtmosphere.snowDensity(
			data.progress(WinterConfig.totalDurationTicks()),
			data.blizzardIntensity()
		);
	}

	public static double accumulationMultiplier(MinecraftServer server) {
		WinterSavedData data = WinterProgressionManager.getData(server);
		return WinterAtmosphere.accumulationMultiplier(
			data.progress(WinterConfig.totalDurationTicks()),
			data.blizzardIntensity()
		);
	}

	public static double globalAmbientColdSeverity(MinecraftServer server) {
		double progress = globalProgress(server);
		return smoothstep(progress);
	}

	public static double ambientColdAt(ServerLevel level, BlockPos pos) {
		if (!WinterConfig.affects(level.dimension())) {
			return 0.0;
		}
		return ambientCold(globalProgress(level.getServer()), outdoorExposure(level, pos), isSnowing(level.getServer()));
	}

	public static double ambientColdFor(Entity entity) {
		if (!(entity.level() instanceof ServerLevel serverLevel)) {
			return 0.0;
		}
		return ambientColdAt(serverLevel, entity.blockPosition());
	}

	public static double ambientCold(double globalSeverity, double exposure, boolean snowing) {
		double weatherModifier = snowing ? 1.0 : 0.82;
		return Mth.clamp(smoothstep(globalSeverity) * Mth.clamp(exposure, 0.0, 1.0) * weatherModifier, 0.0, 1.0);
	}

	public static double outdoorExposure(LevelReader level, BlockPos position) {
		int exposedSamples = 0;
		int eyeY = position.getY();

		for (int index = 0; index < SAMPLE_OFFSETS.length; index += 2) {
			int x = position.getX() + SAMPLE_OFFSETS[index];
			int z = position.getZ() + SAMPLE_OFFSETS[index + 1];
			int solidCoverY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
			if (solidCoverY <= eyeY) {
				exposedSamples++;
			}
		}

		return exposureFromOpenSamples(exposedSamples, SAMPLE_OFFSETS.length / 2);
	}

	static double exposureFromOpenSamples(int exposedSamples, int totalSamples) {
		if (totalSamples <= 0) {
			return 0.0;
		}
		return Mth.clamp(exposedSamples / (double)totalSamples, 0.0, 1.0);
	}

	public static boolean isAffected(Level level) {
		return WinterConfig.affects(level.dimension());
	}

	public static double smoothstep(double value) {
		double clamped = Mth.clamp(value, 0.0, 1.0);
		return clamped * clamped * (3.0 - 2.0 * clamped);
	}
}
