package com.fudgegaming8228.ia.winter;

import net.minecraft.util.Mth;

public enum WinterStage {
	NORMALCY(0, "Normalcy"),
	FIRST_FLURRIES(1, "First Flurries"),
	SETTLING_WINTER(2, "Settling Winter"),
	DEEP_WINTER(3, "Deep Winter"),
	SEVERE_WINTER(4, "Severe Winter"),
	BLIZZARD_SEASON(5, "Blizzard Season"),
	WHITEOUT(6, "Whiteout"),
	FINAL_FREEZE(7, "Final Freeze");

	public static final int COUNT = values().length;

	private final int index;
	private final String displayName;

	WinterStage(int index, String displayName) {
		this.index = index;
		this.displayName = displayName;
	}

	public int index() {
		return this.index;
	}

	public String displayName() {
		return this.displayName;
	}

	public double startProgress() {
		return this.index / (double)COUNT;
	}

	public static WinterStage fromProgress(double progress) {
		double clamped = Mth.clamp(progress, 0.0, 1.0);
		int index = clamped >= 1.0 ? COUNT - 1 : (int)(clamped * COUNT);
		return values()[Mth.clamp(index, 0, COUNT - 1)];
	}

	public static WinterStage byIndex(int index) {
		return values()[Mth.clamp(index, 0, COUNT - 1)];
	}
}
