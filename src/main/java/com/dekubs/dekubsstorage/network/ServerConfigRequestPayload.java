package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record ServerConfigRequestPayload() implements CustomPacketPayload {
	public static final ServerConfigRequestPayload INSTANCE = new ServerConfigRequestPayload();
	public static final CustomPacketPayload.Type<ServerConfigRequestPayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("server_config_request")
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, ServerConfigRequestPayload> STREAM_CODEC = StreamCodec.unit(
		INSTANCE
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
