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
		2, 0,
		-2, 0,
		0, 2,
		0, -2,
		4, 0,
		-4, 0,
		0, 4,
		0, -4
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
		return WinterProgressionManager.getData(server).weatherState() == WinterWeatherState.SNOWING;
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
		int shallowCoverSamples = 0;
		BlockPos.MutableBlockPos sample = new BlockPos.MutableBlockPos();
		int sampleY = position.getY() + 1;

		for (int index = 0; index < SAMPLE_OFFSETS.length; index += 2) {
			int x = position.getX() + SAMPLE_OFFSETS[index];
			int z = position.getZ() + SAMPLE_OFFSETS[index + 1];
			sample.set(x, sampleY, z);

			int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
			if (surfaceY > sampleY + 12) {
				continue;
			}

			if (level.canSeeSky(sample)) {
				exposedSamples++;
			} else if (surfaceY <= sampleY + 3) {
				shallowCoverSamples++;
			}
		}

		double exposure = exposedSamples / (double)(SAMPLE_OFFSETS.length / 2);
		if (exposedSamples == 0 && shallowCoverSamples > 0) {
			exposure = Math.min(0.12, shallowCoverSamples * 0.02);
		}
		return Mth.clamp(exposure, 0.0, 1.0);
	}

	public static boolean isAffected(Level level) {
		return WinterConfig.affects(level.dimension());
	}

	public static double smoothstep(double value) {
		double clamped = Mth.clamp(value, 0.0, 1.0);
		return clamped * clamped * (3.0 - 2.0 * clamped);
	}
}
