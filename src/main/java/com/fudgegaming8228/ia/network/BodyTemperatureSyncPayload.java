package com.fudgegaming8228.ia.network;

import com.fudgegaming8228.ia.IaMod;
import com.fudgegaming8228.ia.config.BodyTemperatureConfig;
import com.fudgegaming8228.ia.temperature.BodyTemperatureData;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record BodyTemperatureSyncPayload(
	double temperatureF,
	double localTargetF,
	double signedRateFPerSecond,
	boolean powderSnow,
	boolean frozenHearts,
	byte trend,
	double minimumTemperatureF,
	double normalTemperatureF,
	double frozenThresholdF,
	double damageThresholdF
) implements CustomPacketPayload {
	public static final Type<BodyTemperatureSyncPayload> TYPE =
		CustomPacketPayload.createType(IaMod.MOD_ID, "body_temperature_sync");
	public static final StreamCodec<RegistryFriendlyByteBuf, BodyTemperatureSyncPayload> STREAM_CODEC =
		CustomPacketPayload.codec(BodyTemperatureSyncPayload::write, BodyTemperatureSyncPayload::read);

	public BodyTemperatureSyncPayload {
		requireFinite(temperatureF, "temperatureF");
		requireFinite(localTargetF, "localTargetF");
		requireFinite(signedRateFPerSecond, "signedRateFPerSecond");
		requireFinite(minimumTemperatureF, "minimumTemperatureF");
		requireFinite(normalTemperatureF, "normalTemperatureF");
		requireFinite(frozenThresholdF, "frozenThresholdF");
		requireFinite(damageThresholdF, "damageThresholdF");
		trend = (byte)Math.clamp(trend, -1, 1);
	}

	public static BodyTemperatureSyncPayload from(BodyTemperatureData data) {
		return new BodyTemperatureSyncPayload(
			data.temperatureF(),
			data.localTargetF(),
			data.signedRateFPerSecond(),
			data.powderSnow(),
			data.frozenHearts(),
			trend(data.signedRateFPerSecond()),
			BodyTemperatureConfig.minimumTemperature(),
			BodyTemperatureConfig.normalTemperature(),
			BodyTemperatureConfig.frozenHeartThreshold(),
			BodyTemperatureConfig.damageThreshold()
		);
	}

	public static byte trend(double signedRate) {
		if (signedRate < -0.05) {
			return -1;
		}
		if (signedRate > 0.05) {
			return 1;
		}
		return 0;
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	private void write(RegistryFriendlyByteBuf buffer) {
		buffer.writeDouble(this.temperatureF);
		buffer.writeDouble(this.localTargetF);
		buffer.writeDouble(this.signedRateFPerSecond);
		buffer.writeBoolean(this.powderSnow);
		buffer.writeBoolean(this.frozenHearts);
		buffer.writeByte(this.trend);
		buffer.writeDouble(this.minimumTemperatureF);
		buffer.writeDouble(this.normalTemperatureF);
		buffer.writeDouble(this.frozenThresholdF);
		buffer.writeDouble(this.damageThresholdF);
	}

	private static BodyTemperatureSyncPayload read(RegistryFriendlyByteBuf buffer) {
		return new BodyTemperatureSyncPayload(
			buffer.readDouble(),
			buffer.readDouble(),
			buffer.readDouble(),
			buffer.readBoolean(),
			buffer.readBoolean(),
			buffer.readByte(),
			buffer.readDouble(),
			buffer.readDouble(),
			buffer.readDouble(),
			buffer.readDouble()
		);
	}

	private static void requireFinite(double value, String field) {
		if (!Double.isFinite(value)) {
			throw new IllegalArgumentException("Non-finite body-temperature payload field: " + field);
		}
	}
}
