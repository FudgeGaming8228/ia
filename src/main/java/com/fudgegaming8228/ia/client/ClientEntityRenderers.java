package com.fudgegaming8228.ia.client;

import com.fudgegaming8228.ia.client.renderer.DireWolfRenderer;
import com.fudgegaming8228.ia.registry.ModEntityTypes;
import com.fudgegaming8228.ia.registry.ModItems;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;

public final class ClientEntityRenderers {
	private ClientEntityRenderers() {
	}

	public static void init() {
		EntityRenderersEvent.RegisterRenderers.BUS.addListener(event ->
			event.registerEntityRenderer(ModEntityTypes.DIRE_WOLF.get(), DireWolfRenderer::new)
		);
		BuildCreativeModeTabContentsEvent.BUS.addListener(event -> {
			if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
				event.accept(ModItems.DIRE_WOLF_SPAWN_EGG);
			}
			if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
				event.accept(ModItems.ADVANCED_INSULATION);
			}
		});
	}
}
