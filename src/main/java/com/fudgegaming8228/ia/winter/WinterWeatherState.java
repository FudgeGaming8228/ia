package com.fudgegaming8228.ia.winter;

import com.mojang.serialization.Codec;
import java.util.Locale;

public enum WinterWeatherState {
	CLEAR,
	SNOWING;

	public static final Codec<WinterWeatherState> CODEC = Codec.STRING.xmap(WinterWeatherState::fromSerializedName, WinterWeatherState::serializedName);

	public String serializedName() {
		return this.name().toLowerCase(Locale.ROOT);
	}

	public static WinterWeatherState fromSerializedName(String name) {
		for (WinterWeatherState state : values()) {
			if (state.serializedName().equals(name)) {
				return state;
			}
		}
		return CLEAR;
	}
}
