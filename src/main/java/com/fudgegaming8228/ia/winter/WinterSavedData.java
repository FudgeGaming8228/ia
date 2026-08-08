package com.fudgegaming8228.ia.winter;

import com.fudgegaming8228.ia.IaMod;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

public final class WinterSavedData extends SavedData {
	public static final int CURRENT_DATA_VERSION = 2;

	public static final Codec<WinterSavedData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		Codec.INT.optionalFieldOf("data_version", CURRENT_DATA_VERSION).forGetter(WinterSavedData::dataVersion),
		Codec.LONG.optionalFieldOf("active_ticks", 0L).forGetter(WinterSavedData::activeTicks),
		Codec.BOOL.optionalFieldOf("administratively_paused", false).forGetter(WinterSavedData::administrativelyPaused),
		WinterWeatherState.CODEC.optionalFieldOf("weather_state", WinterWeatherState.CLEAR).forGetter(WinterSavedData::weatherState),
		Codec.INT.optionalFieldOf("weather_ticks_remaining", 0).forGetter(WinterSavedData::weatherTicksRemaining),
		Codec.LONG.optionalFieldOf("weather_random_state", 0L).forGetter(WinterSavedData::weatherRandomState),
		Codec.BOOL.optionalFieldOf("initialized", false).forGetter(WinterSavedData::initialized),
		BlizzardSavedState.CODEC.optionalFieldOf("blizzard", BlizzardSavedState.INACTIVE).forGetter(WinterSavedData::blizzardState),
		Codec.BOOL.optionalFieldOf("accumulation_paused", false).forGetter(WinterSavedData::accumulationPaused)
	).apply(instance, WinterSavedData::new));

	public static final SavedDataType<WinterSavedData> TYPE = new SavedDataType<>(
		Identifier.fromNamespaceAndPath(IaMod.MOD_ID, "winter"),
		WinterSavedData::new,
		CODEC,
		null
	);

	private int dataVersion;
	private long activeTicks;
	private boolean administrativelyPaused;
	private WinterWeatherState weatherState;
	private int weatherTicksRemaining;
	private long weatherRandomState;
	private boolean initialized;
	private boolean blizzardManual;
	private BlizzardPhase blizzardPhase;
	private int blizzardPhaseTicksRemaining;
	private int blizzardPhaseTotalTicks;
	private int blizzardPeakDurationTicks;
	private int nextNaturalBlizzardTicks;
	private float blizzardWindAngleRadians;
	private long blizzardEventSeed;
	private boolean blizzardScheduleInitialized;
	private boolean accumulationPaused;

	public WinterSavedData() {
		this(
			CURRENT_DATA_VERSION,
			0L,
			false,
			WinterWeatherState.CLEAR,
			0,
			0L,
			false,
			BlizzardSavedState.INACTIVE,
			false
		);
	}

	private WinterSavedData(
		int dataVersion,
		long activeTicks,
		boolean administrativelyPaused,
		WinterWeatherState weatherState,
		int weatherTicksRemaining,
		long weatherRandomState,
		boolean initialized,
		BlizzardSavedState blizzard,
		boolean accumulationPaused
	) {
		this.dataVersion = CURRENT_DATA_VERSION;
		this.activeTicks = Math.max(0L, activeTicks);
		this.administrativelyPaused = administrativelyPaused;
		this.weatherState = weatherState == null ? WinterWeatherState.CLEAR : weatherState;
		this.weatherTicksRemaining = Math.max(0, weatherTicksRemaining);
		this.weatherRandomState = weatherRandomState;
		this.initialized = initialized;
		this.applyBlizzardState(blizzard == null ? BlizzardSavedState.INACTIVE : blizzard);
		this.accumulationPaused = accumulationPaused;
		if (dataVersion < CURRENT_DATA_VERSION) {
			this.blizzardScheduleInitialized = false;
			this.setDirty();
		}
	}

	public int dataVersion() { return this.dataVersion; }
	public long activeTicks() { return this.activeTicks; }
	public boolean administrativelyPaused() { return this.administrativelyPaused; }
	public WinterWeatherState weatherState() { return this.weatherState; }
	public int weatherTicksRemaining() { return this.weatherTicksRemaining; }
	public long weatherRandomState() { return this.weatherRandomState; }
	public boolean initialized() { return this.initialized; }
	public boolean blizzardManual() { return this.blizzardManual; }
	public BlizzardPhase blizzardPhase() { return this.blizzardPhase; }
	public int blizzardPhaseTicksRemaining() { return this.blizzardPhaseTicksRemaining; }
	public int blizzardPhaseTotalTicks() { return this.blizzardPhaseTotalTicks; }
	public int blizzardPeakDurationTicks() { return this.blizzardPeakDurationTicks; }
	public int nextNaturalBlizzardTicks() { return this.nextNaturalBlizzardTicks; }
	public float blizzardWindAngleRadians() { return this.blizzardWindAngleRadians; }
	public long blizzardEventSeed() { return this.blizzardEventSeed; }
	public boolean blizzardScheduleInitialized() { return this.blizzardScheduleInitialized; }
	public boolean accumulationPaused() { return this.accumulationPaused; }

	public BlizzardSavedState blizzardState() {
		return new BlizzardSavedState(
			this.blizzardManual,
			this.blizzardPhase,
			this.blizzardPhaseTicksRemaining,
			this.blizzardPhaseTotalTicks,
			this.blizzardPeakDurationTicks,
			this.nextNaturalBlizzardTicks,
			this.blizzardWindAngleRadians,
			this.blizzardEventSeed,
			this.blizzardScheduleInitialized
		);
	}

	public boolean blizzardActive() {
		return this.blizzardPhase.active();
	}

	public double blizzardIntensity() {
		return WinterAtmosphere.blizzardIntensity(
			this.blizzardPhase,
			this.blizzardPhaseTicksRemaining,
			this.blizzardPhaseTotalTicks
		);
	}

	public double progress(long totalDurationTicks) {
		return totalDurationTicks <= 0L
			? 1.0
			: Math.clamp(this.activeTicks / (double)totalDurationTicks, 0.0, 1.0);
	}

	public void initialize(long randomState, int firstClearTicks) {
		this.dataVersion = CURRENT_DATA_VERSION;
		this.activeTicks = 0L;
		this.administrativelyPaused = false;
		this.weatherState = WinterWeatherState.CLEAR;
		this.weatherTicksRemaining = Math.max(1, firstClearTicks);
		this.weatherRandomState = normalizeRandomState(randomState);
		this.initialized = true;
		this.applyBlizzardState(BlizzardSavedState.INACTIVE);
		this.accumulationPaused = false;
		this.setDirty();
	}

	public void reset(long randomState, int firstClearTicks) {
		this.initialize(randomState, firstClearTicks);
	}

	public void setActiveTicks(long activeTicks, long totalDurationTicks) {
		this.activeTicks = Math.clamp(activeTicks, 0L, Math.max(1L, totalDurationTicks));
		this.setDirty();
	}

	public void addActiveTicks(long delta, long totalDurationTicks) {
		long maximum = Math.max(1L, totalDurationTicks);
		long next;
		try {
			next = Math.addExact(this.activeTicks, delta);
		} catch (ArithmeticException ignored) {
			next = delta >= 0L ? maximum : 0L;
		}
		this.setActiveTicks(next, maximum);
	}

	public void setAdministrativelyPaused(boolean paused) {
		if (this.administrativelyPaused != paused) {
			this.administrativelyPaused = paused;
			this.setDirty();
		}
	}

	public void setWeather(WinterWeatherState state, int remainingTicks) {
		WinterWeatherState safeState = state == null ? WinterWeatherState.CLEAR : state;
		int safeTicks = Math.max(0, remainingTicks);
		if (this.weatherState != safeState || this.weatherTicksRemaining != safeTicks) {
			this.weatherState = safeState;
			this.weatherTicksRemaining = safeTicks;
			this.setDirty();
		}
	}

	public void decrementWeatherTimer() {
		if (this.weatherTicksRemaining > 0) {
			this.weatherTicksRemaining--;
			this.setDirty();
		}
	}

	public void startBlizzard(boolean manual, int peakTicks, int rampInTicks, float windAngle, long eventSeed) {
		this.blizzardManual = manual;
		this.blizzardPhase = BlizzardPhase.RAMP_IN;
		this.blizzardPhaseTicksRemaining = Math.max(1, rampInTicks);
		this.blizzardPhaseTotalTicks = this.blizzardPhaseTicksRemaining;
		this.blizzardPeakDurationTicks = Math.max(1, peakTicks);
		this.nextNaturalBlizzardTicks = 0;
		this.blizzardWindAngleRadians = normalizeAngle(windAngle);
		this.blizzardEventSeed = eventSeed;
		this.blizzardScheduleInitialized = true;
		this.setDirty();
	}

	public void setBlizzardPhase(BlizzardPhase phase, int ticks) {
		this.setBlizzardPhase(phase, ticks, ticks);
	}

	public void setBlizzardPhase(BlizzardPhase phase, int remainingTicks, int totalTicks) {
		this.blizzardPhase = phase == null ? BlizzardPhase.INACTIVE : phase;
		this.blizzardPhaseTicksRemaining = this.blizzardPhase.active() ? Math.max(1, remainingTicks) : 0;
		this.blizzardPhaseTotalTicks = this.blizzardPhase.active()
			? Math.max(this.blizzardPhaseTicksRemaining, totalTicks)
			: 0;
		if (!this.blizzardPhase.active()) {
			this.blizzardManual = false;
			this.blizzardPeakDurationTicks = 0;
		}
		this.setDirty();
	}

	public void decrementBlizzardPhaseTimer() {
		if (this.blizzardPhaseTicksRemaining > 0) {
			this.blizzardPhaseTicksRemaining--;
			this.setDirty();
		}
	}

	public void setNextNaturalBlizzardTicks(int ticks, boolean initialized) {
		this.nextNaturalBlizzardTicks = Math.max(0, ticks);
		this.blizzardScheduleInitialized = initialized;
		this.setDirty();
	}

	public void decrementNextNaturalBlizzardTimer() {
		if (this.nextNaturalBlizzardTicks > 0) {
			this.nextNaturalBlizzardTicks--;
			this.setDirty();
		}
	}

	public void setAccumulationPaused(boolean paused) {
		if (this.accumulationPaused != paused) {
			this.accumulationPaused = paused;
			this.setDirty();
		}
	}

	public double nextRandomDouble() {
		long state = normalizeRandomState(this.weatherRandomState);
		state = state * 6364136223846793005L + 1442695040888963407L;
		this.weatherRandomState = state;
		this.setDirty();
		return (state >>> 11) * 0x1.0p-53;
	}

	public long nextRandomLong() {
		this.nextRandomDouble();
		return this.weatherRandomState;
	}

	private void applyBlizzardState(BlizzardSavedState state) {
		this.blizzardManual = state.manual();
		this.blizzardPhase = state.phase();
		this.blizzardPhaseTicksRemaining = state.phaseTicksRemaining();
		this.blizzardPhaseTotalTicks = state.phaseTotalTicks();
		this.blizzardPeakDurationTicks = state.peakDurationTicks();
		this.nextNaturalBlizzardTicks = state.nextNaturalBlizzardTicks();
		this.blizzardWindAngleRadians = state.windAngleRadians();
		this.blizzardEventSeed = state.eventSeed();
		this.blizzardScheduleInitialized = state.scheduleInitialized();
	}

	private static float normalizeAngle(float angle) {
		if (!Float.isFinite(angle)) {
			return 0.0F;
		}
		double circle = Math.PI * 2.0;
		double normalized = angle % circle;
		return (float)(normalized < 0.0 ? normalized + circle : normalized);
	}

	private static long normalizeRandomState(long state) {
		return state == 0L ? 0x6A09E667F3BCC909L : state;
	}
}
