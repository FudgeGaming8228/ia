package com.fudgegaming8228.ia.network;

import com.fudgegaming8228.ia.IaMod;
import com.fudgegaming8228.ia.winter.WinterSavedData;
import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.Channel;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.PacketDistributor;

public final class WinterNetwork {
	private static Channel<CustomPacketPayload> channel;
	private static Consumer<WinterSyncPayload> clientHandler =
		payload -> { throw new IllegalStateException("Winter client handler was not installed"); };

	private WinterNetwork() {
	}

	public static void init() {
		var play = ChannelBuilder
			.named(IaMod.MOD_ID + ":main")
			.networkProtocolVersion(2)
			.payloadChannel()
			.play()
			.clientbound();
		play.addMain(WinterSyncPayload.TYPE, WinterSyncPayload.STREAM_CODEC, WinterNetwork::handleClientSync);
		channel = play.build();
	}

	public static void sendToPlayer(ServerPlayer player, WinterSavedData data, boolean advancing) {
		if (channel != null) {
			channel.send(
				WinterSyncPayload.from(data, player.level().getServer().getTickCount(), advancing),
				PacketDistributor.PLAYER.with(player)
			);
		}
	}

	public static void sendToAll(MinecraftServer server, WinterSavedData data, boolean advancing) {
		if (channel != null && !server.getPlayerList().getPlayers().isEmpty()) {
			channel.send(
				WinterSyncPayload.from(data, server.getTickCount(), advancing),
				PacketDistributor.ALL.noArg()
			);
		}
	}

	public static void installClientHandler(Consumer<WinterSyncPayload> handler) {
		clientHandler = Objects.requireNonNull(handler);
	}

	private static void handleClientSync(WinterSyncPayload payload, net.minecraftforge.event.network.CustomPayloadEvent.Context context) {
		if (!context.isClientSide()) {
			throw new IllegalStateException("Received a clientbound winter payload on the server");
		}
		clientHandler.accept(payload);
	}
}
