package com.fudgegaming8228.ia.client;

import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import net.minecraftforge.client.event.ViewportEvent;

public final class WinterFogHandler {
	private static final float[] STAGE_FOG_ENDS = {
		4096.0F, 128.0F, 96.0F, 64.0F, 40.0F, 24.0F, 12.0F, 9.0F, 7.0F
	};

	private WinterFogHandler() {
	}

	public static void init() {
		// In eventbus 7 a cancellable event listener returns true. Cancellation
		// is required for Forge to retain the adjusted fog plane distances.
		ViewportEvent.RenderFog.BUS.addListener((Predicate<ViewportEvent.RenderFog>)WinterFogHandler::renderFog);
		ViewportEvent.ComputeFogColor.BUS.addListener(WinterFogHandler::computeFogColor);
	}

	private static boolean renderFog(ViewportEvent.RenderFog event) {
		Minecraft minecraft = Minecraft.getInstance();
		if (!(minecraft.level instanceof ClientLevel level)
			|| !ClientWinterState.isAffected(level)
			|| event.getType() != FogType.ATMOSPHERIC) {
			return false;
		}

		float progress = ClientWinterState.visualProgress();
		float exposure = normalizedExposure(ClientWinterState.outdoorExposure());
		float blizzardIntensity = ClientWinterState.blizzardIntensity();
		float weatherStrength = ClientWinterState.isSnowing() ? 1.0F : smoothClearWeatherFactor(progress);
		float effect = Mth.clamp(exposure * weatherStrength, 0.0F, 1.0F);
		if (effect <= 0.005F) {
			return false;
		}

		float configuredFinal = ClientWinterState.finalFogEndDistance();
		float normalTargetEnd = fogEndAtProgress(progress, configuredFinal);
		float targetEnd = Mth.lerp(
			blizzardIntensity,
			normalTargetEnd,
			Math.min(normalTargetEnd, ClientWinterState.blizzardFogEnd())
		);
		float currentEnd = event.getFarPlaneDistance();
		float desiredEnd = Mth.lerp(effect, currentEnd, Math.min(currentEnd, targetEnd));
		if (desiredEnd >= currentEnd - 0.01F) {
			return false;
		}

		float normalTargetStart = normalTargetEnd <= 12.0F ? 2.0F : Math.max(2.0F, normalTargetEnd * 0.42F);
		float targetStart = Mth.lerp(
			blizzardIntensity,
			normalTargetStart,
			Math.min(normalTargetStart, ClientWinterState.blizzardFogStart())
		);
		float currentStart = event.getNearPlaneDistance();
		float desiredStart = Math.min(desiredEnd - 0.25F, Mth.lerp(effect, currentStart, Math.min(currentStart, targetStart)));
		event.setNearPlaneDistance(Math.max(0.0F, desiredStart));
		event.setFarPlaneDistance(Math.max(4.0F, desiredEnd));
		return true;
	}

	private static void computeFogColor(ViewportEvent.ComputeFogColor event) {
		Minecraft minecraft = Minecraft.getInstance();
		if (!(minecraft.level instanceof ClientLevel level)
			|| !ClientWinterState.isAffected(level)
			|| event.getCamera().getFluidInCamera() != FogType.NONE
			|| hasVisionBlockingEffect(event)) {
			return;
		}

		float severity = ClientWinterState.visualProgress();
		float weatherStrength = ClientWinterState.isSnowing() ? 1.0F : 0.35F;
		float blizzard = ClientWinterState.blizzardIntensity();
		float blend = Mth.clamp(
			ClientWinterState.outdoorExposure()
				* Math.max(severity * severity, blizzard)
				* weatherStrength
				* Mth.lerp(blizzard, 0.62F, 0.78F),
			0.0F,
			0.78F
		);
		event.setRed(Mth.lerp(blend, event.getRed(), 0.76F));
		event.setGreen(Mth.lerp(blend, event.getGreen(), 0.82F));
		event.setBlue(Mth.lerp(blend, event.getBlue(), 0.88F));
	}

	private static boolean hasVisionBlockingEffect(ViewportEvent event) {
		return event.getCamera().entity() instanceof LivingEntity living
			&& (living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS));
	}

	private static float fogEndAtProgress(float progress, float configuredFinal) {
		float scaled = Mth.clamp(progress, 0.0F, 1.0F) * 8.0F;
		int lower = Math.min(7, Mth.floor(scaled));
		float local = scaled - lower;
		local = local * local * (3.0F - 2.0F * local);
		float upperValue = lower == 7 ? configuredFinal : STAGE_FOG_ENDS[lower + 1];
		float lowerValue = STAGE_FOG_ENDS[lower];
		if (lower == 7) {
			upperValue = configuredFinal;
		}
		return Mth.lerp(local, lowerValue, upperValue);
	}

	private static float smoothClearWeatherFactor(float progress) {
		float value = Mth.clamp((progress - 0.35F) / 0.65F, 0.0F, 1.0F);
		return value * value * (3.0F - 2.0F * value) * 0.72F;
	}

	private static float normalizedExposure(float exposure) {
		return Mth.clamp((exposure - 0.08F) / 0.77F, 0.0F, 1.0F);
	}
}
