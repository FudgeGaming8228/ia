package com.fudgegaming8228.ia.temperature;

import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.common.util.LazyOptional;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class BodyTemperatureProvider implements ICapabilitySerializable<CompoundTag> {
	private final BodyTemperatureData data = new BodyTemperatureData();
	private final LazyOptional<BodyTemperatureData> optional = LazyOptional.of(() -> this.data);

	@Override
	public <T> @NotNull LazyOptional<T> getCapability(
		@NotNull Capability<T> capability, @Nullable Direction side
	) {
		return BodyTemperatureCapabilities.BODY_TEMPERATURE.orEmpty(capability, this.optional);
	}

	@Override
	public CompoundTag serializeNBT(HolderLookup.Provider registryAccess) {
		return this.data.save();
	}

	@Override
	public void deserializeNBT(HolderLookup.Provider registryAccess, CompoundTag nbt) {
		this.data.load(nbt);
	}

	public void invalidate() {
		this.optional.invalidate();
	}
}
