package com.fudgegaming8228.ia;

import com.fudgegaming8228.ia.client.ClientWinterBootstrap;
import com.fudgegaming8228.ia.config.WinterConfig;
import com.fudgegaming8228.ia.network.WinterNetwork;
import com.fudgegaming8228.ia.registry.ModEntityTypes;
import com.fudgegaming8228.ia.registry.ModItems;
import com.fudgegaming8228.ia.winter.WinterProgressionManager;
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
		ModEntityTypes.init(context.getModBusGroup());
		ModItems.init(context.getModBusGroup());
		context.registerConfig(ModConfig.Type.SERVER, WinterConfig.SPEC);
		WinterNetwork.init();
		WinterProgressionManager.init();
		// The branch is evaluated before the client bootstrap class is resolved,
		// keeping all Minecraft client types unloaded on a dedicated server.
		if (FMLEnvironment.dist == Dist.CLIENT) {
			ClientWinterBootstrap.init();
		}
		LOGGER.info("IA winter progression and Dire Wolf registrations initialized.");
	}
}
