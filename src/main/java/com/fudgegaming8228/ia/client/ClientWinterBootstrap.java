package com.fudgegaming8228.ia.client;

import net.minecraft.client.Minecraft;
import net.minecraftforge.event.TickEvent;

public final class ClientWinterBootstrap {
	private static final GlobalSnowRenderer SNOW_RENDERER = new GlobalSnowRenderer();
	private static boolean rendererInstalled;

	private ClientWinterBootstrap() {
	}

	public static void init() {
		ClientEntityRenderers.init();
		TickEvent.ClientTickEvent.Post.BUS.addListener(event -> onClientTick());
		WinterFogHandler.init();
	}

	private static void onClientTick() {
		Minecraft minecraft = Minecraft.getInstance();
		ClientWinterState.tick(minecraft);
		if (!rendererInstalled && minecraft.levelRenderer != null) {
			minecraft.levelRenderer.setWeatherEffects(SNOW_RENDERER);
			rendererInstalled = true;
		}
	}
}
