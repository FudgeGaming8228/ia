package com.fudgegaming8228.ia;

import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(IaMod.MOD_ID)
public final class IaMod {
	public static final String MOD_ID = "ia";
	public static final Logger LOGGER = LogUtils.getLogger();

	public IaMod(FMLJavaModLoadingContext context) {
		LOGGER.info("IA initialized.");
	}
}
