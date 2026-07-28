package com.fudgegaming8228.ia.winter;

import com.fudgegaming8228.ia.IaMod;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

public final class WinterSavedData extends SavedData {
	public static final int CURRENT_DATA_VERSION = 1;

	public static final Codec<WinterSavedData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		Codec.INT.optionalFieldOf("data_version", CURRENT_DATA_VERSION).forGetter(WinterSavedData::dataVersion),
		Codec.LONG.optionalFieldOf("active_ticks", 0L).forGetter(WinterSavedData::activeTicks),
		Codec.BOOL.optionalFieldOf("administratively_paused", false).forGetter(WinterSavedData::administrativelyPaused),
		WinterWeatherState.CODEC.optionalFieldOf("weather_state", WinterWeatherState.CLEAR).forGetter(WinterSavedData::weatherState),
		Codec.INT.optionalFieldOf("weather_ticks_remaining", 0).forGetter(WinterSavedData::weatherTicksRemaining),
		Codec.LONG.optionalFieldOf("weather_random_state", 0L).forGetter(WinterSavedData::weatherRandomState),
		Codec.BOOL.optionalFieldOf("initialized", false).forGetter(WinterSavedData::initialized)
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

	public WinterSavedData() {
		this(CURRENT_DATA_VERSION, 0L, false, WinterWeatherState.CLEAR, 0, 0L, false);
	}

	private WinterSavedData(
		int dataVersion,
		long activeTicks,
		boolean administrativelyPaused,
		WinterWeatherState weatherState,
		int weatherTicksRemaining,
		long weatherRandomState,
		boolean initialized
	) {
		this.dataVersion = Math.max(1, dataVersion);
		this.activeTicks = Math.max(0L, activeTicks);
		this.administrativelyPaused = administrativelyPaused;
		this.weatherState = weatherState == null ? WinterWeatherState.CLEAR : weatherState;
		this.weatherTicksRemaining = Math.max(0, weatherTicksRemaining);
		this.weatherRandomState = weatherRandomState;
		this.initialized = initialized;
	}

	public int dataVersion() {
		return this.dataVersion;
	}

	public long activeTicks() {
		return this.activeTicks;
	}

	public boolean administrativelyPaused() {
		return this.administrativelyPaused;
	}

	public WinterWeatherState weatherState() {
		return this.weatherState;
	}

	public int weatherTicksRemaining() {
		return this.weatherTicksRemaining;
	}

	public long weatherRandomState() {
		return this.weatherRandomState;
	}

	public boolean initialized() {
		return this.initialized;
	}

	public double progress(long totalDurationTicks) {
		if (totalDurationTicks <= 0L) {
			return 1.0;
		}
		return Math.clamp(this.activeTicks / (double)totalDurationTicks, 0.0, 1.0);
	}

	public void initialize(long randomState, int firstClearTicks) {
		this.dataVersion = CURRENT_DATA_VERSION;
		this.activeTicks = 0L;
		this.administrativelyPaused = false;
		this.weatherState = WinterWeatherState.CLEAR;
		this.weatherTicksRemaining = Math.max(1, firstClearTicks);
		this.weatherRandomState = normalizeRandomState(randomState);
		this.initialized = true;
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

	public double nextRandomDouble() {
		long state = normalizeRandomState(this.weatherRandomState);
		state = state * 6364136223846793005L + 1442695040888963407L;
		this.weatherRandomState = state;
		this.setDirty();
		return (state >>> 11) * 0x1.0p-53;
	}

	private static long normalizeRandomState(long state) {
		return state == 0L ? 0x6A09E667F3BCC909L : state;
	}
}
