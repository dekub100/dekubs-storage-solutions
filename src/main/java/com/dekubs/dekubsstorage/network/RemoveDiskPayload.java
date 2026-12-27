package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record RemoveDiskPayload(UUID networkId, UUID diskId, TakeMode mode) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<RemoveDiskPayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("remove_disk")
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, RemoveDiskPayload> STREAM_CODEC = StreamCodec.composite(
		UUIDUtil.STREAM_CODEC,
		RemoveDiskPayload::networkId,
		UUIDUtil.STREAM_CODEC,
		RemoveDiskPayload::diskId,
		TakeMode.STREAM_CODEC,
		RemoveDiskPayload::mode,
		RemoveDiskPayload::new
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
