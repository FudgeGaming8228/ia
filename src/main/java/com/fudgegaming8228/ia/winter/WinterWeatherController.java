package com.fudgegaming8228.ia.winter;

import com.fudgegaming8228.ia.config.WinterConfig;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.saveddata.WeatherData;

public final class WinterWeatherController {
	private static final int TICKS_PER_MINUTE = 20 * 60;
	private static final int VANILLA_CONTROLLED_WEATHER_TIME = Integer.MAX_VALUE;
	private static final double[] COVERAGE_TARGETS = {
		0.25, 0.35, 0.50, 0.65, 0.80, 0.90, 0.97, 0.985, 1.0
	};

	private WinterWeatherController() {
	}

	public static boolean initializeIfNeeded(MinecraftServer server, WinterSavedData data) {
		if (data.initialized()) {
			return false;
		}

		long seed = mixSeed(server.overworld().getSeed());
		data.initialize(seed, 1);
		data.setWeather(WinterWeatherState.CLEAR, randomTicks(data, 4 * TICKS_PER_MINUTE, 8 * TICKS_PER_MINUTE));
		applyVanillaWeather(server.overworld(), data.weatherState(), data.weatherTicksRemaining());
		return true;
	}

	public static boolean reset(MinecraftServer server, WinterSavedData data) {
		long seed = mixSeed(server.overworld().getSeed());
		data.reset(seed, 1);
		data.setWeather(WinterWeatherState.CLEAR, randomTicks(data, 4 * TICKS_PER_MINUTE, 8 * TICKS_PER_MINUTE));
		applyVanillaWeather(server.overworld(), data.weatherState(), data.weatherTicksRemaining());
		return true;
	}

	public static boolean beforeLevelTicks(MinecraftServer server, WinterSavedData data, double progress) {
		ServerLevel overworld = server.overworld();
		WeatherData vanillaWeather = overworld.getWeatherData();
		boolean changed = false;

		// A vanilla "weather thunder" request is converted before the level can
		// evaluate lightning spawning, so it becomes heavy snow without lightning.
		if (vanillaWeather.isThundering()) {
			if (data.weatherState() != WinterWeatherState.SNOWING) {
				int duration = Math.max(vanillaWeather.getRainTime(), chooseSnowDuration(data, progress));
				data.setWeather(WinterWeatherState.SNOWING, duration);
			}
			applyVanillaWeather(overworld, WinterWeatherState.SNOWING, data.weatherTicksRemaining());
			changed = true;
		}

		if (isConstantSnow(data, progress)) {
			if (data.weatherState() != WinterWeatherState.SNOWING || !vanillaWeather.isRaining()) {
				data.setWeather(WinterWeatherState.SNOWING, Integer.MAX_VALUE);
				applyVanillaWeather(overworld, WinterWeatherState.SNOWING, Integer.MAX_VALUE);
				changed = true;
			}
			return changed;
		}
		if (data.weatherTicksRemaining() == Integer.MAX_VALUE) {
			data.setWeather(WinterWeatherState.SNOWING, chooseSnowDuration(data, progress));
			applyVanillaWeather(overworld, data.weatherState(), data.weatherTicksRemaining());
			changed = true;
		}

		// Adopt explicit vanilla /weather clear and /weather rain requests instead
		// of immediately fighting an administrator's requested state.
		boolean vanillaSnowing = vanillaWeather.isRaining();
		boolean customSnowing = data.weatherState() == WinterWeatherState.SNOWING;
		if (vanillaSnowing != customSnowing) {
			if (vanillaSnowing) {
				int remaining = vanillaWeather.getRainTime() > 0
					? vanillaWeather.getRainTime()
					: chooseSnowDuration(data, progress);
				data.setWeather(WinterWeatherState.SNOWING, remaining);
			} else {
				int remaining = vanillaWeather.getClearWeatherTime() > 0
					? vanillaWeather.getClearWeatherTime()
					: chooseClearDuration(data, progress);
				data.setWeather(WinterWeatherState.CLEAR, remaining);
			}
			applyVanillaWeather(overworld, data.weatherState(), data.weatherTicksRemaining());
			changed = true;
		}

		return changed;
	}

	public static boolean tickSchedule(MinecraftServer server, WinterSavedData data, double progress, boolean active) {
		if (isConstantSnow(data, progress)) {
			if (data.weatherState() != WinterWeatherState.SNOWING || data.weatherTicksRemaining() != Integer.MAX_VALUE) {
				data.setWeather(WinterWeatherState.SNOWING, Integer.MAX_VALUE);
				applyVanillaWeather(server.overworld(), WinterWeatherState.SNOWING, Integer.MAX_VALUE);
				return true;
			}
			return false;
		}
		if (data.weatherTicksRemaining() == Integer.MAX_VALUE) {
			data.setWeather(WinterWeatherState.SNOWING, chooseSnowDuration(data, progress));
			applyVanillaWeather(server.overworld(), data.weatherState(), data.weatherTicksRemaining());
			return true;
		}

		if (!active || !server.overworld().getGameRules().get(GameRules.ADVANCE_WEATHER)) {
			return false;
		}

		if (data.weatherTicksRemaining() > 0) {
			data.decrementWeatherTimer();
			return false;
		}

		WinterWeatherState nextState = data.weatherState() == WinterWeatherState.CLEAR
			? WinterWeatherState.SNOWING
			: WinterWeatherState.CLEAR;
		int duration = nextState == WinterWeatherState.SNOWING
			? chooseSnowDuration(data, progress)
			: chooseClearDuration(data, progress);
		data.setWeather(nextState, duration);
		applyVanillaWeather(server.overworld(), nextState, duration);
		return true;
	}

	public static void applyCurrentWeather(MinecraftServer server, WinterSavedData data) {
		applyVanillaWeather(server.overworld(), data.weatherState(), data.weatherTicksRemaining());
	}

	public static int firstSnowDelay(WinterSavedData data) {
		return randomTicks(data, 4 * TICKS_PER_MINUTE, 8 * TICKS_PER_MINUTE);
	}

	public static double targetSnowCoverage(double progress) {
		double scaled = Mth.clamp(progress, 0.0, 1.0) * 8.0;
		int lower = Math.min(7, (int)Math.floor(scaled));
		int upper = Math.min(8, lower + 1);
		double local = scaled - lower;
		double eased = local * local * (3.0 - 2.0 * local);
		return Mth.lerp(eased, COVERAGE_TARGETS[lower], COVERAGE_TARGETS[upper]);
	}

	private static int chooseSnowDuration(WinterSavedData data, double progress) {
		double severity = Mth.clamp(progress, 0.0, 1.0);
		int minimum;
		int maximum;
		if (severity < 0.35) {
			minimum = 2 * TICKS_PER_MINUTE;
			maximum = 4 * TICKS_PER_MINUTE;
		} else if (severity < 0.75) {
			minimum = 5 * TICKS_PER_MINUTE;
			maximum = 9 * TICKS_PER_MINUTE;
		} else {
			minimum = 10 * TICKS_PER_MINUTE;
			maximum = 15 * TICKS_PER_MINUTE;
		}
		return randomTicks(data, minimum, maximum);
	}

	private static int chooseClearDuration(WinterSavedData data, double progress) {
		double coverage = Math.min(0.995, targetSnowCoverage(progress));
		double severity = Mth.clamp(progress, 0.0, 1.0);

		int representativeSnowTicks;
		if (severity < 0.35) {
			representativeSnowTicks = 3 * TICKS_PER_MINUTE;
		} else if (severity < 0.75) {
			representativeSnowTicks = 7 * TICKS_PER_MINUTE;
		} else {
			representativeSnowTicks = 12 * TICKS_PER_MINUTE;
		}

		double expected = representativeSnowTicks * (1.0 - coverage) / coverage;
		double variation = 0.72 + data.nextRandomDouble() * 0.56;
		int result = (int)Math.round(expected * variation);
		return Mth.clamp(result, 10 * 20, 15 * TICKS_PER_MINUTE);
	}

	private static int randomTicks(WinterSavedData data, int minimum, int maximum) {
		if (maximum <= minimum) {
			return Math.max(1, minimum);
		}
		return minimum + (int)Math.floor(data.nextRandomDouble() * (maximum - minimum + 1L));
	}

	private static void applyVanillaWeather(ServerLevel overworld, WinterWeatherState state, int remainingTicks) {
		WeatherData weather = overworld.getWeatherData();
		boolean hadThunderLevel = overworld.getThunderLevel(1.0F) > 0.0F;
		weather.setThundering(false);
		weather.setThunderTime(VANILLA_CONTROLLED_WEATHER_TIME);
		overworld.setThunderLevel(0.0F);
		if (hadThunderLevel) {
			overworld.getServer()
				.getPlayerList()
				.broadcastAll(
					new ClientboundGameEventPacket(ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE, 0.0F),
					overworld.dimension()
				);
		}

		if (state == WinterWeatherState.SNOWING) {
			weather.setClearWeatherTime(0);
			weather.setRainTime(VANILLA_CONTROLLED_WEATHER_TIME);
			weather.setRaining(true);
		} else {
			weather.setRainTime(0);
			weather.setClearWeatherTime(VANILLA_CONTROLLED_WEATHER_TIME);
			weather.setRaining(false);
		}
	}

	public static boolean isConstantSnow(WinterSavedData data, double progress) {
		return WinterAtmosphere.constantSnow(progress, data.blizzardActive());
	}

	private static long mixSeed(long seed) {
		long value = seed ^ 0x9E3779B97F4A7C15L;
		value ^= value >>> 30;
		value *= 0xBF58476D1CE4E5B9L;
		value ^= value >>> 27;
		value *= 0x94D049BB133111EBL;
		value ^= value >>> 31;
		return value;
	}
}
