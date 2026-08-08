package com.fudgegaming8228.ia.mixin;

import com.fudgegaming8228.ia.insulation.InsulationApi;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RepairItemRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RepairItemRecipe.class)
public abstract class RepairItemRecipeMixin {
	@Inject(method = "canCombine", at = @At("HEAD"), cancellable = true)
	private static void ia$rejectInsulatedRepair(
		ItemStack first,
		ItemStack second,
		CallbackInfoReturnable<Boolean> callback
	) {
		if (InsulationApi.hasStoredData(first) || InsulationApi.hasStoredData(second)) {
			callback.setReturnValue(false);
		}
	}
}
