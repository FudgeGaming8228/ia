package com.fudgegaming8228.ia.temperature;

import com.fudgegaming8228.ia.IaMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.server.level.ServerLevel;

public final class BodyTemperatureDamage {
	public static final ResourceKey<DamageType> HYPOTHERMIA = ResourceKey.create(
		Registries.DAMAGE_TYPE,
		Identifier.fromNamespaceAndPath(IaMod.MOD_ID, "hypothermia")
	);

	private BodyTemperatureDamage() {
	}

	public static DamageSource source(ServerLevel level) {
		return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(HYPOTHERMIA));
	}
}
