package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record StorageGridChunkRequestPayload(
	UUID networkId,
	int requestId,
	String query,
	StorageSort sort,
	int startIndex
) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<StorageGridChunkRequestPayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("storage_grid_chunk_request")
	);

	private static final StreamCodec<RegistryFriendlyByteBuf, String> QUERY_CODEC = StreamCodec.of(
		(buffer, value) -> buffer.writeUtf(value, StorageHubLimits.MAX_QUERY_LENGTH),
		buffer -> buffer.readUtf(StorageHubLimits.MAX_QUERY_LENGTH)
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, StorageGridChunkRequestPayload> STREAM_CODEC = StreamCodec.of(
		(buffer, value) -> {
			UUIDUtil.STREAM_CODEC.encode(buffer, value.networkId());
			ByteBufCodecs.VAR_INT.encode(buffer, value.requestId());
			QUERY_CODEC.encode(buffer, value.query() == null ? "" : value.query());
			StorageSort.STREAM_CODEC.encode(buffer, value.sort() == null ? StorageHubLimits.DEFAULT_SORT : value.sort());
			ByteBufCodecs.VAR_INT.encode(buffer, value.startIndex());
		},
		buffer -> new StorageGridChunkRequestPayload(
			UUIDUtil.STREAM_CODEC.decode(buffer),
			ByteBufCodecs.VAR_INT.decode(buffer),
			QUERY_CODEC.decode(buffer),
			StorageSort.STREAM_CODEC.decode(buffer),
			ByteBufCodecs.VAR_INT.decode(buffer)
		)
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
