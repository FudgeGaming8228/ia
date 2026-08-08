package com.fudgegaming8228.ia;

import com.fudgegaming8228.ia.client.ClientWinterBootstrap;
import com.fudgegaming8228.ia.config.BodyTemperatureConfig;
import com.fudgegaming8228.ia.config.ClientBodyTemperatureConfig;
import com.fudgegaming8228.ia.config.WinterConfig;
import com.fudgegaming8228.ia.network.BodyTemperatureNetwork;
import com.fudgegaming8228.ia.network.WinterNetwork;
import com.fudgegaming8228.ia.insulation.InsulationInventoryHandler;
import com.fudgegaming8228.ia.insulation.InsulationTransformationHandler;
import com.fudgegaming8228.ia.registry.ModDataComponents;
import com.fudgegaming8228.ia.registry.ModEntityTypes;
import com.fudgegaming8228.ia.registry.ModItems;
import com.fudgegaming8228.ia.winter.WinterProgressionManager;
import com.fudgegaming8228.ia.temperature.BodyTemperatureManager;
import com.mojang.logging.LogUtils;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(IaMod.MOD_ID)
public final class IaMod {
	public static final String MOD_ID = "ia";
	public static final Logger LOGGER = LogUtils.getLogger();

	public IaMod(FMLJavaModLoadingContext context) {
		ModDataComponents.init(context.getModBusGroup());
		ModEntityTypes.init(context.getModBusGroup());
		ModItems.init(context.getModBusGroup());
		context.registerConfig(ModConfig.Type.SERVER, WinterConfig.SPEC);
		context.registerConfig(
			ModConfig.Type.SERVER,
			BodyTemperatureConfig.SPEC,
			"ia-body-temperature-server.toml"
		);
		context.registerConfig(
			ModConfig.Type.CLIENT,
			ClientBodyTemperatureConfig.SPEC,
			"ia-body-temperature-client.toml"
		);
		WinterNetwork.init();
		BodyTemperatureNetwork.init();
		WinterProgressionManager.init();
		BodyTemperatureManager.init();
		InsulationInventoryHandler.init();
		InsulationTransformationHandler.init();
		// The branch is evaluated before the client bootstrap class is resolved,
		// keeping all Minecraft client types unloaded on a dedicated server.
		if (FMLEnvironment.dist == Dist.CLIENT) {
			ClientWinterBootstrap.init();
		}
		LOGGER.info("IA winter progression, body temperature, armor insulation, and Dire Wolf registrations initialized.");
	}
}
