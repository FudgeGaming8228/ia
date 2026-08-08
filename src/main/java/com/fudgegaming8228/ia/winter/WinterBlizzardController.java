package com.fudgegaming8228.ia.winter;

import com.fudgegaming8228.ia.config.WinterConfig;

public final class WinterBlizzardController {
	private WinterBlizzardController() {
	}

	public static boolean tick(WinterSavedData data, double progress, boolean activeTime) {
		int stage = WinterStage.fromProgress(progress).index();
		boolean naturallyEligible = naturallyEligible(stage);

		if (data.blizzardActive()) {
			if (!data.blizzardManual() && !naturallyEligible && data.blizzardPhase() != BlizzardPhase.RAMP_OUT) {
				beginRampOut(data);
				return true;
			}
			if (!activeTime) {
				return false;
			}
			data.decrementBlizzardPhaseTimer();
			if (data.blizzardPhaseTicksRemaining() > 0) {
				return false;
			}
			return advancePhase(data, stage);
		}

		if (!naturallyEligible) {
			if (data.blizzardScheduleInitialized() || data.nextNaturalBlizzardTicks() != 0) {
				data.setNextNaturalBlizzardTicks(0, false);
				return true;
			}
			return false;
		}

		if (!data.blizzardScheduleInitialized()) {
			data.setNextNaturalBlizzardTicks(
				randomRange(
					data,
					WinterConfig.firstBlizzardDelayMinimumTicks(),
					WinterConfig.firstBlizzardDelayMaximumTicks()
				),
				true
			);
			return true;
		}

		int maximumGap = WinterConfig.gapMaximumTicks(stage);
		if (data.nextNaturalBlizzardTicks() > maximumGap) {
			data.setNextNaturalBlizzardTicks(maximumGap, true);
			return true;
		}
		if (!activeTime) {
			return false;
		}
		if (data.nextNaturalBlizzardTicks() > 0) {
			data.decrementNextNaturalBlizzardTimer();
			return false;
		}

		start(data, false, randomPeakDuration(data, stage));
		return true;
	}

	public static void start(WinterSavedData data, boolean manual, int peakTicks) {
		float wind = (float)(data.nextRandomDouble() * Math.PI * 2.0);
		data.startBlizzard(
			manual,
			Math.max(1, peakTicks),
			Math.max(1, WinterConfig.value(WinterConfig.BLIZZARD_RAMP_IN_TICKS)),
			wind,
			data.nextRandomLong()
		);
	}

	public static void stop(WinterSavedData data, boolean immediate, int currentStage) {
		if (!data.blizzardActive()) {
			if (naturallyEligible(currentStage)) {
				scheduleGap(data, currentStage);
			}
			return;
		}
		if (immediate) {
			data.setBlizzardPhase(BlizzardPhase.INACTIVE, 0);
			if (naturallyEligible(currentStage)) {
				scheduleGap(data, currentStage);
			} else {
				data.setNextNaturalBlizzardTicks(0, false);
			}
		} else {
			beginRampOut(data);
		}
	}

	public static void reconcileStage(WinterSavedData data, int stage) {
		if (!naturallyEligible(stage)) {
			if (data.blizzardActive() && !data.blizzardManual() && data.blizzardPhase() != BlizzardPhase.RAMP_OUT) {
				beginRampOut(data);
			} else if (!data.blizzardActive()) {
				data.setNextNaturalBlizzardTicks(0, false);
			}
		} else if (!data.blizzardActive() && !data.blizzardScheduleInitialized()) {
			data.setNextNaturalBlizzardTicks(
				randomRange(
					data,
					WinterConfig.firstBlizzardDelayMinimumTicks(),
					WinterConfig.firstBlizzardDelayMaximumTicks()
				),
				true
			);
		}
	}

	private static boolean advancePhase(WinterSavedData data, int stage) {
		return switch (data.blizzardPhase()) {
			case RAMP_IN -> {
				data.setBlizzardPhase(BlizzardPhase.PEAK, data.blizzardPeakDurationTicks());
				yield true;
			}
			case PEAK -> {
				data.setBlizzardPhase(
					BlizzardPhase.RAMP_OUT,
					Math.max(1, WinterConfig.value(WinterConfig.BLIZZARD_RAMP_OUT_TICKS))
				);
				yield true;
			}
			case RAMP_OUT -> {
				data.setBlizzardPhase(BlizzardPhase.INACTIVE, 0);
				if (naturallyEligible(stage)) {
					scheduleGap(data, stage);
				} else {
					data.setNextNaturalBlizzardTicks(0, false);
				}
				yield true;
			}
			case INACTIVE -> false;
		};
	}

	private static void beginRampOut(WinterSavedData data) {
		int total = Math.max(1, WinterConfig.value(WinterConfig.BLIZZARD_RAMP_OUT_TICKS));
		int remaining = Math.max(1, (int)Math.round(total * data.blizzardIntensity()));
		data.setBlizzardPhase(BlizzardPhase.RAMP_OUT, remaining, total);
	}

	private static void scheduleGap(WinterSavedData data, int stage) {
		data.setNextNaturalBlizzardTicks(
			randomRange(data, WinterConfig.gapMinimumTicks(stage), WinterConfig.gapMaximumTicks(stage)),
			true
		);
	}

	private static int randomPeakDuration(WinterSavedData data, int stage) {
		return randomRange(data, WinterConfig.peakMinimumTicks(stage), WinterConfig.peakMaximumTicks(stage));
	}

	private static int randomRange(WinterSavedData data, int minimum, int maximum) {
		int low = Math.max(0, Math.min(minimum, maximum));
		int high = Math.max(low, Math.max(minimum, maximum));
		if (high == low) {
			return low;
		}
		return low + (int)Math.floor(data.nextRandomDouble() * (high - low + 1L));
	}

	public static boolean naturallyEligible(int stage) {
		return WinterConfig.value(WinterConfig.ENABLE_NATURAL_BLIZZARDS)
			&& stage >= WinterConfig.value(WinterConfig.MINIMUM_NATURAL_BLIZZARD_STAGE);
	}
}
