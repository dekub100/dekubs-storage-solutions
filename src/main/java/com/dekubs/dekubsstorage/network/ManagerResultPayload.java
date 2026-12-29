package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record ManagerResultPayload(StorageError error) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ManagerResultPayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("manager_result")
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, ManagerResultPayload> STREAM_CODEC = StreamCodec.composite(
		StorageError.STREAM_CODEC,
		ManagerResultPayload::error,
		ManagerResultPayload::new
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
