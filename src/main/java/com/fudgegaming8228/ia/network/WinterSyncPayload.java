package com.fudgegaming8228.ia.network;

import com.fudgegaming8228.ia.IaMod;
import com.fudgegaming8228.ia.config.WinterConfig;
import com.fudgegaming8228.ia.winter.BlizzardPhase;
import com.fudgegaming8228.ia.winter.WinterAtmosphere;
import com.fudgegaming8228.ia.winter.WinterSavedData;
import com.fudgegaming8228.ia.winter.WinterWeatherController;
import com.fudgegaming8228.ia.winter.WinterWeatherState;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record WinterSyncPayload(
	int dataVersion,
	long activeTicks,
	long totalTicks,
	boolean administrativelyPaused,
	boolean advancing,
	boolean snowing,
	int weatherTicksRemaining,
	long serverTick,
	boolean forceAllPrecipitationToSnow,
	boolean permanentSnowAtMaximum,
	float finalFogEndDistance,
	boolean blizzardManual,
	BlizzardPhase blizzardPhase,
	int blizzardPhaseTicksRemaining,
	int blizzardPhaseTotalTicks,
	float blizzardIntensity,
	float windAngleRadians,
	long blizzardEventSeed,
	float snowDensity,
	boolean constantSnow,
	float accumulationMultiplier,
	int snowDepthCap,
	float blizzardFogStart,
	float blizzardFogEnd,
	float maximumWindStrength,
	List<Identifier> affectedDimensions
) implements CustomPacketPayload {
	private static final int MAX_DIMENSIONS = 64;
	public static final Type<WinterSyncPayload> TYPE = CustomPacketPayload.createType(IaMod.MOD_ID, "winter_sync");
	public static final StreamCodec<RegistryFriendlyByteBuf, WinterSyncPayload> STREAM_CODEC =
		CustomPacketPayload.codec(WinterSyncPayload::write, WinterSyncPayload::read);

	public WinterSyncPayload {
		dataVersion = Math.max(1, dataVersion);
		totalTicks = Math.max(1L, totalTicks);
		activeTicks = Math.clamp(activeTicks, 0L, totalTicks);
		weatherTicksRemaining = Math.max(0, weatherTicksRemaining);
		finalFogEndDistance = finiteClamp(finalFogEndDistance, 7.0F, 4.0F, 64.0F);
		blizzardPhase = blizzardPhase == null ? BlizzardPhase.INACTIVE : blizzardPhase;
		blizzardPhaseTicksRemaining = Math.max(0, blizzardPhaseTicksRemaining);
		blizzardPhaseTotalTicks = Math.max(blizzardPhaseTicksRemaining, blizzardPhaseTotalTicks);
		blizzardIntensity = finiteClamp(blizzardIntensity, 0.0F, 0.0F, 1.0F);
		windAngleRadians = Float.isFinite(windAngleRadians) ? windAngleRadians : 0.0F;
		snowDensity = finiteClamp(snowDensity, 0.7F, 0.0F, 32.0F);
		accumulationMultiplier = finiteClamp(accumulationMultiplier, 0.15F, 0.0F, 100.0F);
		snowDepthCap = Math.clamp(snowDepthCap, 1, 64);
		blizzardFogStart = finiteClamp(blizzardFogStart, 1.5F, 0.0F, 64.0F);
		blizzardFogEnd = finiteClamp(blizzardFogEnd, 5.5F, blizzardFogStart + 0.25F, 128.0F);
		maximumWindStrength = finiteClamp(maximumWindStrength, 1.0F, 0.0F, 4.0F);
		affectedDimensions = List.copyOf(affectedDimensions);
		if (affectedDimensions.size() > MAX_DIMENSIONS) {
			throw new IllegalArgumentException("Too many affected winter dimensions");
		}
	}

	public static WinterSyncPayload from(WinterSavedData data, long serverTick, boolean advancing) {
		double progress = data.progress(WinterConfig.totalDurationTicks());
		double intensity = data.blizzardIntensity();
		List<Identifier> dimensions = WinterConfig.AFFECTED_DIMENSIONS.get().stream()
			.map(Identifier::tryParse)
			.filter(java.util.Objects::nonNull)
			.limit(MAX_DIMENSIONS)
			.toList();
		return new WinterSyncPayload(
			data.dataVersion(),
			data.activeTicks(),
			WinterConfig.totalDurationTicks(),
			data.administrativelyPaused(),
			advancing,
			data.weatherState() == WinterWeatherState.SNOWING || data.blizzardActive(),
			data.weatherTicksRemaining(),
			serverTick,
			WinterConfig.FORCE_ALL_PRECIPITATION_TO_SNOW.get(),
			WinterConfig.PERMANENT_SNOW_AT_MAXIMUM.get(),
			WinterConfig.FINAL_FOG_END_DISTANCE.get().floatValue(),
			data.blizzardManual(),
			data.blizzardPhase(),
			data.blizzardPhaseTicksRemaining(),
			data.blizzardPhaseTotalTicks(),
			(float)intensity,
			data.blizzardWindAngleRadians(),
			data.blizzardEventSeed(),
			(float)WinterAtmosphere.snowDensity(progress, intensity),
			WinterWeatherController.isConstantSnow(data, progress),
			(float)WinterAtmosphere.accumulationMultiplier(progress, intensity),
			WinterAtmosphere.depthCap(progress, intensity),
			WinterConfig.blizzardFogStart(),
			WinterConfig.blizzardFogEnd(),
			WinterConfig.BLIZZARD_MAXIMUM_VISUAL_WIND_STRENGTH.get().floatValue(),
			dimensions
		);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	private void write(RegistryFriendlyByteBuf buffer) {
		buffer.writeVarInt(this.dataVersion);
		buffer.writeLong(this.activeTicks);
		buffer.writeLong(this.totalTicks);
		buffer.writeBoolean(this.administrativelyPaused);
		buffer.writeBoolean(this.advancing);
		buffer.writeBoolean(this.snowing);
		buffer.writeVarInt(this.weatherTicksRemaining);
		buffer.writeLong(this.serverTick);
		buffer.writeBoolean(this.forceAllPrecipitationToSnow);
		buffer.writeBoolean(this.permanentSnowAtMaximum);
		buffer.writeFloat(this.finalFogEndDistance);
		buffer.writeBoolean(this.blizzardManual);
		buffer.writeByte(this.blizzardPhase.ordinal());
		buffer.writeVarInt(this.blizzardPhaseTicksRemaining);
		buffer.writeVarInt(this.blizzardPhaseTotalTicks);
		buffer.writeFloat(this.blizzardIntensity);
		buffer.writeFloat(this.windAngleRadians);
		buffer.writeLong(this.blizzardEventSeed);
		buffer.writeFloat(this.snowDensity);
		buffer.writeBoolean(this.constantSnow);
		buffer.writeFloat(this.accumulationMultiplier);
		buffer.writeVarInt(this.snowDepthCap);
		buffer.writeFloat(this.blizzardFogStart);
		buffer.writeFloat(this.blizzardFogEnd);
		buffer.writeFloat(this.maximumWindStrength);
		buffer.writeVarInt(Math.min(this.affectedDimensions.size(), MAX_DIMENSIONS));
		for (int index = 0; index < this.affectedDimensions.size() && index < MAX_DIMENSIONS; index++) {
			buffer.writeIdentifier(this.affectedDimensions.get(index));
		}
	}

	private static WinterSyncPayload read(RegistryFriendlyByteBuf buffer) {
		int dataVersion = Math.max(1, buffer.readVarInt());
		long activeTicks = Math.max(0L, buffer.readLong());
		long totalTicks = Math.max(1L, buffer.readLong());
		boolean paused = buffer.readBoolean();
		boolean advancing = buffer.readBoolean();
		boolean snowing = buffer.readBoolean();
		int remaining = Math.max(0, buffer.readVarInt());
		long serverTick = buffer.readLong();
		boolean forceSnow = buffer.readBoolean();
		boolean permanentSnow = buffer.readBoolean();
		float fogDistance = buffer.readFloat();
		boolean manual = buffer.readBoolean();
		int phaseOrdinal = Byte.toUnsignedInt(buffer.readByte());
		BlizzardPhase[] phases = BlizzardPhase.values();
		BlizzardPhase phase = phases[Math.clamp(phaseOrdinal, 0, phases.length - 1)];
		int phaseRemaining = Math.max(0, buffer.readVarInt());
		int phaseTotal = Math.max(phaseRemaining, buffer.readVarInt());
		float intensity = buffer.readFloat();
		float wind = buffer.readFloat();
		long eventSeed = buffer.readLong();
		float density = buffer.readFloat();
		boolean constant = buffer.readBoolean();
		float accumulation = buffer.readFloat();
		int depth = buffer.readVarInt();
		float blizzardFogStart = buffer.readFloat();
		float blizzardFogEnd = buffer.readFloat();
		float maximumWind = buffer.readFloat();
		int dimensionCount = buffer.readVarInt();
		if (dimensionCount < 0 || dimensionCount > MAX_DIMENSIONS) {
			throw new IllegalArgumentException("Invalid affected winter dimension count: " + dimensionCount);
		}
		List<Identifier> dimensions = new ArrayList<>(dimensionCount);
		for (int index = 0; index < dimensionCount; index++) {
			dimensions.add(buffer.readIdentifier());
		}
		return new WinterSyncPayload(
			dataVersion,
			Math.min(activeTicks, totalTicks),
			totalTicks,
			paused,
			advancing,
			snowing,
			remaining,
			serverTick,
			forceSnow,
			permanentSnow,
			fogDistance,
			manual,
			phase,
			phaseRemaining,
			phaseTotal,
			intensity,
			wind,
			eventSeed,
			density,
			constant,
			accumulation,
			depth,
			blizzardFogStart,
			blizzardFogEnd,
			maximumWind,
			List.copyOf(dimensions)
		);
	}

	private static float finiteClamp(float value, float fallback, float minimum, float maximum) {
		return Float.isFinite(value) ? Math.clamp(value, minimum, maximum) : fallback;
	}
}
