package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record ServerConfigPayload(
	int maxSharedPlayers,
	boolean liveRefreshEnabled,
	int liveRefreshIntervalTicks,
	boolean canEditServerConfig
) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ServerConfigPayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("server_config")
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, ServerConfigPayload> STREAM_CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT,
		ServerConfigPayload::maxSharedPlayers,
		ByteBufCodecs.BOOL,
		ServerConfigPayload::liveRefreshEnabled,
		ByteBufCodecs.VAR_INT,
		ServerConfigPayload::liveRefreshIntervalTicks,
		ByteBufCodecs.BOOL,
		ServerConfigPayload::canEditServerConfig,
		ServerConfigPayload::new
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
