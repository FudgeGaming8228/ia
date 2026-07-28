package com.fudgegaming8228.ia.registry;

import com.fudgegaming8228.ia.IaMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
	private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, IaMod.MOD_ID);
	private static final ResourceKey<Item> DIRE_WOLF_SPAWN_EGG_KEY = ResourceKey.create(
		Registries.ITEM,
		Identifier.fromNamespaceAndPath(IaMod.MOD_ID, "dire_wolf_spawn_egg")
	);

	public static final RegistryObject<Item> DIRE_WOLF_SPAWN_EGG = ITEMS.register(
		"dire_wolf_spawn_egg",
		() -> new SpawnEggItem(
			new Item.Properties()
				.setId(DIRE_WOLF_SPAWN_EGG_KEY)
				.spawnEgg(ModEntityTypes.DIRE_WOLF.get())
		)
	);

	private ModItems() {
	}

	public static void init(BusGroup modBusGroup) {
		ITEMS.register(modBusGroup);
	}
}
