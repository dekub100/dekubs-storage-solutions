package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record ManagerCreatePayload() implements CustomPacketPayload {
	public static final ManagerCreatePayload INSTANCE = new ManagerCreatePayload();
	public static final CustomPacketPayload.Type<ManagerCreatePayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("manager_create")
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, ManagerCreatePayload> STREAM_CODEC = StreamCodec.unit(
		INSTANCE
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
