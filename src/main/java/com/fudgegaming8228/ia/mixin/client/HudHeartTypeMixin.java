package com.fudgegaming8228.ia.mixin.client;

import com.fudgegaming8228.ia.client.ClientBodyTemperatureState;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "net.minecraft.client.gui.Hud$HeartType")
public abstract class HudHeartTypeMixin {
	@Redirect(
		method = "forPlayer",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/entity/player/Player;isFullyFrozen()Z"
		)
	)
	private static boolean ia$useBodyTemperatureForFrozenHearts(Player player) {
		return ClientBodyTemperatureState.frozenHearts();
	}
}
