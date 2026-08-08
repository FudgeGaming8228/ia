package com.fudgegaming8228.ia.network;

import com.fudgegaming8228.ia.IaMod;
import com.fudgegaming8228.ia.temperature.BodyTemperatureData;
import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.Channel;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.PacketDistributor;

public final class BodyTemperatureNetwork {
	private static Channel<CustomPacketPayload> channel;
	private static Consumer<BodyTemperatureSyncPayload> clientHandler =
		payload -> { throw new IllegalStateException("Body-temperature client handler was not installed"); };

	private BodyTemperatureNetwork() {
	}

	public static void init() {
		var play = ChannelBuilder
			.named(IaMod.MOD_ID + ":body_temperature")
			.networkProtocolVersion(1)
			.payloadChannel()
			.play()
			.clientbound();
		play.addMain(
			BodyTemperatureSyncPayload.TYPE,
			BodyTemperatureSyncPayload.STREAM_CODEC,
			BodyTemperatureNetwork::handleClientSync
		);
		channel = play.build();
	}

	public static void sendToPlayer(ServerPlayer player, BodyTemperatureData data) {
		if (channel != null) {
			channel.send(
				BodyTemperatureSyncPayload.from(data),
				PacketDistributor.PLAYER.with(player)
			);
		}
	}

	public static void installClientHandler(Consumer<BodyTemperatureSyncPayload> handler) {
		clientHandler = Objects.requireNonNull(handler);
	}

	private static void handleClientSync(
		BodyTemperatureSyncPayload payload,
		net.minecraftforge.event.network.CustomPayloadEvent.Context context
	) {
		if (!context.isClientSide()) {
			throw new IllegalStateException("Received a clientbound body-temperature payload on the server");
		}
		clientHandler.accept(payload);
	}
}
