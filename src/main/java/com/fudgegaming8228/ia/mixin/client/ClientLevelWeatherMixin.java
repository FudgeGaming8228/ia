package com.fudgegaming8228.ia.mixin.client;

import com.fudgegaming8228.ia.client.ClientWinterState;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
public abstract class ClientLevelWeatherMixin {
	@Inject(method = "tickWeatherEffects", at = @At("HEAD"), cancellable = true)
	private void ia$suppressVanillaRainImpactsAndSounds(CallbackInfo callback) {
		ClientLevel level = (ClientLevel)(Object)this;
		if (ClientWinterState.shouldSuppressVanillaRainEffects(level)) {
			callback.cancel();
		}
	}
}
