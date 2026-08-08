package com.fudgegaming8228.ia.insulation;

import java.util.function.Predicate;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.AnvilUpdateEvent;
import net.minecraftforge.event.GrindstoneEvent;

public final class InsulationTransformationHandler {
	private InsulationTransformationHandler() {
	}

	public static void init() {
		AnvilUpdateEvent.BUS.addListener(
			(Predicate<AnvilUpdateEvent>)event -> unsafeSecondaryArmor(event.getRight())
		);
		GrindstoneEvent.OnPlaceItem.BUS.addListener(
			(Predicate<GrindstoneEvent.OnPlaceItem>)event -> unsafeSecondaryArmor(event.getBottomItem())
		);
	}

	private static boolean unsafeSecondaryArmor(ItemStack stack) {
		return !stack.isEmpty()
			&& stack.is(InsulationApi.INSULATABLE_ARMOR)
			&& InsulationApi.hasStoredData(stack);
	}
}
