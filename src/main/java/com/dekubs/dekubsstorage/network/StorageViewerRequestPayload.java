package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record StorageViewerRequestPayload(UUID networkId, int requestId, int page) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<StorageViewerRequestPayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("storage_viewer_request")
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, StorageViewerRequestPayload> STREAM_CODEC = StreamCodec.composite(
		UUIDUtil.STREAM_CODEC,
		StorageViewerRequestPayload::networkId,
		ByteBufCodecs.VAR_INT,
		StorageViewerRequestPayload::requestId,
		ByteBufCodecs.VAR_INT,
		StorageViewerRequestPayload::page,
		StorageViewerRequestPayload::new
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
