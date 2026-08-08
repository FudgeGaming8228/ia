package com.fudgegaming8228.ia.insulation;

import net.minecraft.ChatFormatting;
import net.minecraft.resources.Identifier;

public record InsulationType(
	Identifier id,
	Identifier materialItemId,
	String displayTranslationKey,
	int capacity,
	double warmthPerUnit,
	ChatFormatting formatting,
	int tier
) {
	public InsulationType {
		if (capacity <= 0) {
			throw new IllegalArgumentException("Insulation capacity must be positive");
		}
		if (!Double.isFinite(warmthPerUnit) || warmthPerUnit <= 0.0) {
			throw new IllegalArgumentException("Insulation warmth must be finite and positive");
		}
	}

	public double maximumWarmth() {
		return this.capacity * this.warmthPerUnit;
	}
}
