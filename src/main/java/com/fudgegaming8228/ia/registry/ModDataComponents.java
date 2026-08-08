package com.fudgegaming8228.ia.registry;

import com.fudgegaming8228.ia.IaMod;
import com.fudgegaming8228.ia.insulation.InsulationData;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class ModDataComponents {
	private static final DeferredRegister<DataComponentType<?>> COMPONENTS =
		DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, IaMod.MOD_ID);

	public static final RegistryObject<DataComponentType<InsulationData>> INSULATION = COMPONENTS.register(
		"insulation",
		() -> DataComponentType.<InsulationData>builder()
			.persistent(InsulationData.CODEC)
			.networkSynchronized(InsulationData.STREAM_CODEC)
			.build()
	);

	private ModDataComponents() {
	}

	public static void init(BusGroup modBusGroup) {
		COMPONENTS.register(modBusGroup);
	}
}
