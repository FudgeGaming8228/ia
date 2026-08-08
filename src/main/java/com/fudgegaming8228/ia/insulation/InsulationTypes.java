package com.fudgegaming8228.ia.insulation;

import com.fudgegaming8228.ia.IaMod;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.Identifier;

public final class InsulationTypes {
	public static final InsulationType FEATHERS = type(
		"feathers",
		Identifier.withDefaultNamespace("feather"),
		"insulation.ia.type.feathers",
		6,
		0.06,
		ChatFormatting.WHITE,
		1
	);
	public static final InsulationType MAGMA_CREAM = type(
		"magma_cream",
		Identifier.withDefaultNamespace("magma_cream"),
		"insulation.ia.type.magma_cream",
		4,
		0.10,
		ChatFormatting.GOLD,
		2
	);
	public static final InsulationType ADVANCED = type(
		"advanced_insulation",
		Identifier.fromNamespaceAndPath(IaMod.MOD_ID, "advanced_insulation"),
		"insulation.ia.type.advanced",
		3,
		0.15,
		ChatFormatting.LIGHT_PURPLE,
		3
	);

	public static final List<InsulationType> ALL = List.of(FEATHERS, MAGMA_CREAM, ADVANCED);
	private static final Map<Identifier, InsulationType> BY_ID = Map.of(
		FEATHERS.id(), FEATHERS,
		MAGMA_CREAM.id(), MAGMA_CREAM,
		ADVANCED.id(), ADVANCED
	);
	private static final Map<Identifier, InsulationType> BY_ITEM = Map.of(
		FEATHERS.materialItemId(), FEATHERS,
		MAGMA_CREAM.materialItemId(), MAGMA_CREAM,
		ADVANCED.materialItemId(), ADVANCED
	);

	private InsulationTypes() {
	}

	public static Optional<InsulationType> byId(Identifier id) {
		return Optional.ofNullable(BY_ID.get(id));
	}

	public static Optional<InsulationType> byMaterialItem(Identifier itemId) {
		return Optional.ofNullable(BY_ITEM.get(itemId));
	}

	private static InsulationType type(
		String path,
		Identifier itemId,
		String displayKey,
		int capacity,
		double warmth,
		ChatFormatting formatting,
		int tier
	) {
		return new InsulationType(
			Identifier.fromNamespaceAndPath(IaMod.MOD_ID, path),
			itemId,
			displayKey,
			capacity,
			warmth,
			formatting,
			tier
		);
	}
}
