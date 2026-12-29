package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record ServerConfigUpdatePayload(
	int maxSharedPlayers,
	boolean liveRefreshEnabled,
	int liveRefreshIntervalTicks
) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ServerConfigUpdatePayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("server_config_update")
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, ServerConfigUpdatePayload> STREAM_CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT,
		ServerConfigUpdatePayload::maxSharedPlayers,
		ByteBufCodecs.BOOL,
		ServerConfigUpdatePayload::liveRefreshEnabled,
		ByteBufCodecs.VAR_INT,
		ServerConfigUpdatePayload::liveRefreshIntervalTicks,
		ServerConfigUpdatePayload::new
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
