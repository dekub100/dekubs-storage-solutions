package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record OpenTerminalPayload() implements CustomPacketPayload {
	public static final OpenTerminalPayload INSTANCE = new OpenTerminalPayload();
	public static final CustomPacketPayload.Type<OpenTerminalPayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("open_terminal")
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, OpenTerminalPayload> STREAM_CODEC = StreamCodec.unit(
		INSTANCE
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
