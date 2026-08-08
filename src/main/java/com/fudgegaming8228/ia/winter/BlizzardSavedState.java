package com.fudgegaming8228.ia.winter;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record BlizzardSavedState(
	boolean manual,
	BlizzardPhase phase,
	int phaseTicksRemaining,
	int phaseTotalTicks,
	int peakDurationTicks,
	int nextNaturalBlizzardTicks,
	float windAngleRadians,
	long eventSeed,
	boolean scheduleInitialized
) {
	public static final BlizzardSavedState INACTIVE =
		new BlizzardSavedState(false, BlizzardPhase.INACTIVE, 0, 0, 0, 0, 0.0F, 0L, false);

	public static final Codec<BlizzardSavedState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		Codec.BOOL.optionalFieldOf("manual", false).forGetter(BlizzardSavedState::manual),
		BlizzardPhase.CODEC.optionalFieldOf("phase", BlizzardPhase.INACTIVE).forGetter(BlizzardSavedState::phase),
		Codec.INT.optionalFieldOf("phase_ticks_remaining", 0).forGetter(BlizzardSavedState::phaseTicksRemaining),
		Codec.INT.optionalFieldOf("phase_total_ticks", 0).forGetter(BlizzardSavedState::phaseTotalTicks),
		Codec.INT.optionalFieldOf("peak_duration_ticks", 0).forGetter(BlizzardSavedState::peakDurationTicks),
		Codec.INT.optionalFieldOf("next_natural_blizzard_ticks", 0).forGetter(BlizzardSavedState::nextNaturalBlizzardTicks),
		Codec.FLOAT.optionalFieldOf("wind_angle_radians", 0.0F).forGetter(BlizzardSavedState::windAngleRadians),
		Codec.LONG.optionalFieldOf("event_seed", 0L).forGetter(BlizzardSavedState::eventSeed),
		Codec.BOOL.optionalFieldOf("schedule_initialized", false).forGetter(BlizzardSavedState::scheduleInitialized)
	).apply(instance, BlizzardSavedState::new));

	public BlizzardSavedState {
		phase = phase == null ? BlizzardPhase.INACTIVE : phase;
		phaseTicksRemaining = Math.max(0, phaseTicksRemaining);
		phaseTotalTicks = Math.max(0, phaseTotalTicks);
		peakDurationTicks = Math.max(0, peakDurationTicks);
		nextNaturalBlizzardTicks = Math.max(0, nextNaturalBlizzardTicks);
		windAngleRadians = Float.isFinite(windAngleRadians)
			? (float)Math.floorMod((long)(windAngleRadians * 1_000_000.0F), (long)(Math.PI * 2.0 * 1_000_000.0)) / 1_000_000.0F
			: 0.0F;
		if (!phase.active()) {
			manual = false;
			phaseTicksRemaining = 0;
			phaseTotalTicks = 0;
			peakDurationTicks = 0;
		}
	}
}
