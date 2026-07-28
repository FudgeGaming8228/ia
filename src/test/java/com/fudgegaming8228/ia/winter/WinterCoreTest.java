package com.fudgegaming8228.ia.winter;

public final class WinterCoreTest {
	private static final double EPSILON = 1.0E-9;

	private WinterCoreTest() {
	}

	public static void main(String[] args) {
		stageBoundariesAreStable();
		savedDataClampsAndUsesDeterministicRandomState();
		weatherCoverageMatchesItsTargets();
		ambientColdReachesItsRequiredMaximum();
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

	private static void checkClose(double actual, double expected, String message) {
		check(Math.abs(actual - expected) <= EPSILON, message + ": expected " + expected + ", got " + actual);
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
