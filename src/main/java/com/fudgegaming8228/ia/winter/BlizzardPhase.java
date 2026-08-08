package com.fudgegaming8228.ia.winter;

import com.mojang.serialization.Codec;
import java.util.Locale;

public enum BlizzardPhase {
	INACTIVE,
	RAMP_IN,
	PEAK,
	RAMP_OUT;

	public static final Codec<BlizzardPhase> CODEC = Codec.STRING.xmap(
		BlizzardPhase::fromName,
		phase -> phase.name().toLowerCase(Locale.ROOT)
	);

	public static BlizzardPhase fromName(String name) {
		if (name == null) {
			return INACTIVE;
		}
		try {
			return valueOf(name.toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException ignored) {
			return INACTIVE;
		}
	}

	public boolean active() {
		return this != INACTIVE;
	}
}
