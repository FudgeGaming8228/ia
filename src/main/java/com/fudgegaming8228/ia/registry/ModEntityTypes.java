package com.fudgegaming8228.ia.registry;

import com.fudgegaming8228.ia.IaMod;
import com.fudgegaming8228.ia.entity.DireWolf;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class ModEntityTypes {
	private static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
		DeferredRegister.create(Registries.ENTITY_TYPE, IaMod.MOD_ID);
	private static final ResourceKey<EntityType<?>> DIRE_WOLF_KEY = ResourceKey.create(
		Registries.ENTITY_TYPE,
		Identifier.fromNamespaceAndPath(IaMod.MOD_ID, "dire_wolf")
	);

	public static final RegistryObject<EntityType<DireWolf>> DIRE_WOLF = ENTITY_TYPES.register(
		"dire_wolf",
		() -> EntityType.Builder.of(DireWolf::new, MobCategory.CREATURE)
			.sized(1.15F, 1.3F)
			.eyeHeight(1.05F)
			.clientTrackingRange(10)
			.build(DIRE_WOLF_KEY)
	);

	private ModEntityTypes() {
	}

	public static void init(BusGroup modBusGroup) {
		ENTITY_TYPES.register(modBusGroup);
		EntityAttributeCreationEvent.BUS.addListener(ModEntityTypes::registerAttributes);
		SpawnPlacementRegisterEvent.BUS.addListener(ModEntityTypes::registerSpawnPlacements);
	}

	private static void registerAttributes(EntityAttributeCreationEvent event) {
		AttributeSupplier attributes = DireWolf.createAttributes().build();
		event.put(DIRE_WOLF.get(), attributes);
	}

	private static void registerSpawnPlacements(SpawnPlacementRegisterEvent event) {
		event.register(
			DIRE_WOLF.get(),
			SpawnPlacementTypes.ON_GROUND,
			Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
			DireWolf::checkSpawnRules,
			SpawnPlacementRegisterEvent.Operation.REPLACE
		);
	}
}
