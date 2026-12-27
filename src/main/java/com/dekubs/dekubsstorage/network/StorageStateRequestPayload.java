package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record StorageStateRequestPayload(
	UUID networkId,
	int requestId,
	String query,
	int gridPage,
	int diskPage,
	StorageSort sort
) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<StorageStateRequestPayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("storage_state_request")
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, StorageStateRequestPayload> STREAM_CODEC = StreamCodec.composite(
		UUIDUtil.STREAM_CODEC,
		StorageStateRequestPayload::networkId,
		ByteBufCodecs.VAR_INT,
		StorageStateRequestPayload::requestId,
		ByteBufCodecs.stringUtf8(StorageHubLimits.MAX_QUERY_LENGTH),
		StorageStateRequestPayload::query,
		ByteBufCodecs.VAR_INT,
		StorageStateRequestPayload::gridPage,
		ByteBufCodecs.VAR_INT,
		StorageStateRequestPayload::diskPage,
		StorageSort.STREAM_CODEC,
		StorageStateRequestPayload::sort,
		StorageStateRequestPayload::new
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
