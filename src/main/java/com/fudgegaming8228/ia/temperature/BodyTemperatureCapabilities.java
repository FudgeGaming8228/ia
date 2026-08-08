package com.fudgegaming8228.ia.temperature;

import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;

public final class BodyTemperatureCapabilities {
	public static final Capability<BodyTemperatureData> BODY_TEMPERATURE =
		CapabilityManager.get(new CapabilityToken<>() {});

	private BodyTemperatureCapabilities() {
	}
}
