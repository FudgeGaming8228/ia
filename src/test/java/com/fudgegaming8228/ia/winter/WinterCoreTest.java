package com.fudgegaming8228.ia.winter;

import com.fudgegaming8228.ia.config.BodyTemperatureConfig;
import com.fudgegaming8228.ia.config.WinterConfig;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class WinterCoreTest {
	private static final double EPSILON = 1.0E-9;

	private WinterCoreTest() {
	}

	public static void main(String[] args) throws Exception {
		stageBoundariesAreStable();
		savedDataClampsAndUsesDeterministicRandomState();
		weatherCoverageMatchesItsTargets();
		ambientColdReachesItsRequiredMaximum();
		outdoorExposureUsesAreaCoverage();
		snowDensityAndAccumulationAreContinuous();
		blizzardIntensityAndTemperatureAreBounded();
		blizzardSchedulingRangesAreValid();
		accumulationDepthIsBoundedAndDeterministic();
		staticWinterArchitectureIsSafe();
		System.out.println("Winter core checks passed.");
	}

	private static void stageBoundariesAreStable() {
		for (int index = 0; index < WinterStage.COUNT; index++) {
			WinterStage expected = WinterStage.values()[index];
			check(WinterStage.byIndex(index) == expected, "Stage index mapping changed at " + index);
			check(
				WinterStage.fromProgress(index / (double)WinterStage.COUNT) == expected,
				"Stage progress boundary changed at " + index
			);
		}
		check(WinterStage.fromProgress(-10.0) == WinterStage.NORMALCY, "Negative progress was not clamped");
		check(WinterStage.fromProgress(10.0) == WinterStage.FINAL_FREEZE, "Excess progress was not clamped");
	}

	private static void savedDataClampsAndUsesDeterministicRandomState() {
		WinterSavedData data = new WinterSavedData();
		data.initialize(123456789L, 500);
		check(data.dataVersion() == WinterSavedData.CURRENT_DATA_VERSION, "Unexpected saved-data version");
		check(data.activeTicks() == 0L, "A new world did not start at zero");
		check(data.weatherState() == WinterWeatherState.CLEAR, "A new world did not start clear");
		check(data.weatherTicksRemaining() == 500, "Initial weather delay was not retained");

		data.setActiveTicks(200L, 100L);
		check(data.activeTicks() == 100L, "Active ticks exceeded the configured maximum");
		data.addActiveTicks(-500L, 100L);
		check(data.activeTicks() == 0L, "Active ticks became negative");

		WinterSavedData first = new WinterSavedData();
		WinterSavedData second = new WinterSavedData();
		first.initialize(987654321L, 1);
		second.initialize(987654321L, 1);
		for (int index = 0; index < 12; index++) {
			check(
				Double.doubleToLongBits(first.nextRandomDouble()) == Double.doubleToLongBits(second.nextRandomDouble()),
				"Persisted weather RNG is not deterministic"
			);
		}
	}

	private static void weatherCoverageMatchesItsTargets() {
		double[] expected = {0.25, 0.35, 0.50, 0.65, 0.80, 0.90, 0.97, 0.985, 1.0};
		for (int index = 0; index < expected.length; index++) {
			double progress = index / 8.0;
			checkClose(
				WinterWeatherController.targetSnowCoverage(progress),
				expected[index],
				"Coverage target changed at progress " + progress
			);
		}

		double previous = 0.0;
		for (int index = 0; index <= 1000; index++) {
			double current = WinterWeatherController.targetSnowCoverage(index / 1000.0);
			check(current + EPSILON >= previous, "Snow coverage stopped being monotonic");
			previous = current;
		}
	}

	private static void ambientColdReachesItsRequiredMaximum() {
		checkClose(WinterEnvironment.ambientCold(0.0, 1.0, true), 0.0, "Opening ambient cold was not zero");
		checkClose(WinterEnvironment.ambientCold(1.0, 1.0, true), 1.0, "Maximum ambient cold did not reach one");
		checkClose(WinterEnvironment.ambientCold(1.0, 0.0, true), 0.0, "Full shelter did not suppress ambient cold");
	}

	private static void outdoorExposureUsesAreaCoverage() {
		checkClose(WinterEnvironment.exposureFromOpenSamples(9, 9), 1.0, "Open sky must be fully exposed");
		checkClose(WinterEnvironment.exposureFromOpenSamples(8, 9), 8.0 / 9.0,
			"One narrow obstruction must leave the player mostly outdoors");
		checkClose(WinterEnvironment.exposureFromOpenSamples(0, 9), 0.0, "A broad roof must provide full shelter");
	}

	private static void snowDensityAndAccumulationAreContinuous() {
		double[] density = {0.70, 0.90, 1.20, 1.60, 2.20, 3.00, 4.00, 5.25};
		double[] attempts = {3.6, 6.0, 10.8, 16.8, 24.0, 30.0, 37.2, 45.6};
		for (int stage = 0; stage < 8; stage++) {
			double progress = stage / 8.0;
			checkClose(WinterAtmosphere.baseSnowDensity(progress), density[stage], "Density anchor " + stage);
			checkClose(
				WinterAtmosphere.attemptsPerSecondPerPlayer(progress, 0.0),
				attempts[stage],
				"Accumulation rate " + stage
			);
		}
		checkClose(WinterAtmosphere.snowDensity(1.0, 1.0), 8.0, "Peak blizzard density");
		checkClose(
			WinterAtmosphere.accumulationMultiplier(7.0 / 8.0, 1.0),
			1.90 * 3.75,
			"Peak blizzard accumulation multiplier"
		);
		double previous = WinterAtmosphere.baseSnowDensity(0.0);
		for (int index = 1; index <= 10_000; index++) {
			double current = WinterAtmosphere.baseSnowDensity(index / 10_000.0);
			check(current >= 0.0 && current + EPSILON >= previous, "Snow density must be continuous and monotonic");
			previous = current;
		}
	}

	private static void blizzardIntensityAndTemperatureAreBounded() {
		checkClose(WinterAtmosphere.blizzardIntensity(BlizzardPhase.INACTIVE, 0, 400), 0.0, "Inactive intensity");
		checkClose(WinterAtmosphere.blizzardIntensity(BlizzardPhase.RAMP_IN, 400, 400), 0.0, "Ramp-in start");
		checkClose(WinterAtmosphere.blizzardIntensity(BlizzardPhase.RAMP_IN, 0, 400), 1.0, "Ramp-in end");
		checkClose(WinterAtmosphere.blizzardIntensity(BlizzardPhase.PEAK, 1, 100), 1.0, "Peak intensity");
		checkClose(WinterAtmosphere.blizzardIntensity(BlizzardPhase.RAMP_OUT, 0, 600), 0.0, "Ramp-out end");
		for (int remaining = 0; remaining <= 600; remaining++) {
			double value = WinterAtmosphere.blizzardIntensity(BlizzardPhase.RAMP_OUT, remaining, 600);
			check(value >= 0.0 && value <= 1.0, "Blizzard intensity escaped [0,1]");
		}
		checkClose(
			WinterAtmosphere.blizzardAdjustedOutdoorTarget(-40.0, 0.0),
			-40.0,
			"Normal maximum-winter target"
		);
		checkClose(
			WinterAtmosphere.blizzardAdjustedOutdoorTarget(-40.0, 1.0),
			-50.0,
			"Peak blizzard target"
		);
		checkClose(
			WinterAtmosphere.blizzardAdjustedOutdoorTarget(-40.0, 0.5),
			-45.0,
			"Half-intensity target"
		);
		checkClose(
			WinterAtmosphere.weatherCoolingMultiplier(true, 1.0, 1.25, 1.0),
			1.75,
			"Peak outdoor weather multiplier"
		);
		checkClose(
			WinterAtmosphere.weatherCoolingMultiplier(true, 0.0, 1.25, 1.0),
			1.0,
			"Sheltered weather multiplier"
		);
		check(BodyTemperatureConfig.FINAL_OUTDOOR_TARGET_F.getDefault() == -40.0, "Normal final target changed");
	}

	private static void blizzardSchedulingRangesAreValid() {
		check(!WinterBlizzardController.naturallyEligible(3), "Stage 3 scheduled a natural blizzard");
		check(WinterBlizzardController.naturallyEligible(4), "Stage 4 did not allow natural blizzards");
		for (int stage = 4; stage <= 7; stage++) {
			check(WinterConfig.peakMinimumTicks(stage) <= WinterConfig.peakMaximumTicks(stage), "Invalid peak range");
			check(WinterConfig.gapMinimumTicks(stage) <= WinterConfig.gapMaximumTicks(stage), "Invalid gap range");
		}
		WinterSavedData data = new WinterSavedData();
		data.initialize(1234L, 1);
		data.startBlizzard(false, 2000, 400, 1.25F, 99L);
		check(data.blizzardPhase() == BlizzardPhase.RAMP_IN, "Blizzard phase was not persisted in state");
		check(data.blizzardPeakDurationTicks() == 2000, "Peak duration changed");
		checkClose(data.blizzardWindAngleRadians(), 1.25, "Wind angle changed");
		check(data.blizzardEventSeed() == 99L, "Event seed changed");
	}

	private static void accumulationDepthIsBoundedAndDeterministic() {
		int[] depth = {1, 1, 2, 3, 4, 6, 8, 12};
		for (int stage = 0; stage < 8; stage++) {
			check(WinterAtmosphere.baseDepthCap(stage / 8.0) == depth[stage], "Depth cap changed at stage " + stage);
		}
		check(WinterAtmosphere.depthCap(1.0, 1.0) == 16, "Peak blizzard depth must be 16");
		for (int x = -100; x <= 100; x++) {
			int first = SnowAccumulationManager.localDepthCap(12345L, x, x * 3, 16);
			int second = SnowAccumulationManager.localDepthCap(12345L, x, x * 3, 16);
			check(first == second && first >= 1 && first <= 16, "Local depth hash is unstable or unbounded");
		}
	}

	private static void staticWinterArchitectureIsSafe() throws Exception {
		Path project = Path.of(System.getProperty("ia.projectDir"));
		Path javaRoot = project.resolve("src/main/java/com/fudgegaming8228/ia");
		String accumulation = Files.readString(javaRoot.resolve("winter/SnowAccumulationManager.java"), StandardCharsets.UTF_8);
		check(accumulation.contains("getChunkSource().hasChunk"), "Accumulation must require loaded chunks");
		check(!accumulation.contains("getChunk("), "Accumulation loop must not load chunks");
		check(accumulation.contains("Heightmap.Types.MOTION_BLOCKING"), "Accumulation heightmap changed");
		check(accumulation.contains("level.canSeeSky(target)"), "Accumulation exposure check is missing");
		check(accumulation.contains("getBlockEntity"), "Block entities are not protected");
		check(accumulation.contains("getFluidState().isEmpty"), "Fluids are not protected");
		check(accumulation.contains("getEntities"), "Entity collision protection is missing");
		check(accumulation.contains("REPLACEABLE") && accumulation.contains("PROTECTED_SUPPORT"), "Safety tags are unused");
		String weather = Files.readString(javaRoot.resolve("winter/WinterWeatherController.java"), StandardCharsets.UTF_8);
		check(weather.contains("isConstantSnow(data, progress)"), "Stage 4 constant snow is not authoritative");
		check(weather.contains("setThundering(false)"), "Thunder suppression was removed");
		String renderer = Files.readString(javaRoot.resolve("client/GlobalSnowRenderer.java"), StandardCharsets.UTF_8);
		check(renderer.contains("extends WeatherEffectRenderer"), "Existing custom renderer was not extended");
		check(renderer.contains("case DECREASED -> 0.65F") && renderer.contains("case MINIMAL -> 0.35F"),
			"Particle-setting density scaling is missing");
		long rendererCount;
		try (var paths = Files.walk(javaRoot)) {
			rendererCount = paths.filter(path -> path.toString().endsWith(".java"))
				.map(path -> {
					try {
						return Files.readString(path, StandardCharsets.UTF_8);
					} catch (Exception exception) {
						throw new RuntimeException(exception);
					}
				})
				.filter(text -> text.contains("extends WeatherEffectRenderer"))
				.count();
		}
		check(rendererCount == 1L, "More than one snow renderer exists");
		String network = Files.readString(javaRoot.resolve("network/WinterNetwork.java"), StandardCharsets.UTF_8);
		check(!network.contains("com.fudgegaming8228.ia.client"), "Common winter network imports client classes");
		for (String tag : new String[]{"snow_accumulation_replaceable.json", "snow_accumulation_protected.json"}) {
			Path path = project.resolve("src/main/resources/data/ia/tags/block").resolve(tag);
			check(Files.exists(path) && Files.readString(path).contains("\"values\""), "Missing accumulation tag " + tag);
		}
	}

	private static void checkClose(double actual, double expected, String message) {
		check(Math.abs(actual - expected) <= EPSILON, message + ": expected " + expected + ", got " + actual);
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
