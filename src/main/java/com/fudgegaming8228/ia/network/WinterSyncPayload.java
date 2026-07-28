package com.fudgegaming8228.ia.network;

import com.fudgegaming8228.ia.IaMod;
import com.fudgegaming8228.ia.config.WinterConfig;
import com.fudgegaming8228.ia.winter.WinterSavedData;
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
	List<Identifier> affectedDimensions
) implements CustomPacketPayload {
	private static final int MAX_DIMENSIONS = 64;

	public static final Type<WinterSyncPayload> TYPE =
		CustomPacketPayload.createType(IaMod.MOD_ID, "winter_sync");
	public static final StreamCodec<RegistryFriendlyByteBuf, WinterSyncPayload> STREAM_CODEC =
		CustomPacketPayload.codec(WinterSyncPayload::write, WinterSyncPayload::read);

	public WinterSyncPayload {
		dataVersion = Math.max(1, dataVersion);
		totalTicks = Math.max(1L, totalTicks);
		activeTicks = Math.clamp(activeTicks, 0L, totalTicks);
		weatherTicksRemaining = Math.max(0, weatherTicksRemaining);
		finalFogEndDistance = Float.isFinite(finalFogEndDistance)
			? Math.clamp(finalFogEndDistance, 4.0F, 64.0F)
			: 7.0F;
		affectedDimensions = List.copyOf(affectedDimensions);
		if (affectedDimensions.size() > MAX_DIMENSIONS) {
			throw new IllegalArgumentException("Too many affected winter dimensions");
		}
	}

	public static WinterSyncPayload from(WinterSavedData data, long serverTick, boolean advancing) {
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
			data.weatherState() == WinterWeatherState.SNOWING,
			data.weatherTicksRemaining(),
			serverTick,
			WinterConfig.FORCE_ALL_PRECIPITATION_TO_SNOW.get(),
			WinterConfig.PERMANENT_SNOW_AT_MAXIMUM.get(),
			WinterConfig.FINAL_FOG_END_DISTANCE.get().floatValue(),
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
		float fogDistance = Math.clamp(buffer.readFloat(), 4.0F, 64.0F);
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
			List.copyOf(dimensions)
		);
	}
}
