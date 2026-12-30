package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record StorageGridChunkPayload(
	UUID networkId,
	int requestId,
	String query,
	StorageSort sort,
	int startIndex,
	int totalEntries,
	List<StorageHubStatePayload.GridEntry> entries
) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<StorageGridChunkPayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("storage_grid_chunk")
	);

	private static final StreamCodec<RegistryFriendlyByteBuf, String> QUERY_CODEC = StreamCodec.of(
		(buffer, value) -> buffer.writeUtf(value, StorageHubLimits.MAX_QUERY_LENGTH),
		buffer -> buffer.readUtf(StorageHubLimits.MAX_QUERY_LENGTH)
	);
	private static final StreamCodec<RegistryFriendlyByteBuf, List<StorageHubStatePayload.GridEntry>> ENTRIES_CODEC =
		StorageHubStatePayload.GridEntry.STREAM_CODEC.apply(ByteBufCodecs.list(StorageHubLimits.GRID_CHUNK_SIZE));

	public static final StreamCodec<RegistryFriendlyByteBuf, StorageGridChunkPayload> STREAM_CODEC = StreamCodec.of(
		(buffer, value) -> {
			UUIDUtil.STREAM_CODEC.encode(buffer, value.networkId());
			ByteBufCodecs.VAR_INT.encode(buffer, value.requestId());
			QUERY_CODEC.encode(buffer, value.query() == null ? "" : value.query());
			StorageSort.STREAM_CODEC.encode(buffer, value.sort() == null ? StorageHubLimits.DEFAULT_SORT : value.sort());
			ByteBufCodecs.VAR_INT.encode(buffer, value.startIndex());
			ByteBufCodecs.VAR_INT.encode(buffer, value.totalEntries());
			ENTRIES_CODEC.encode(buffer, value.entries() == null ? List.of() : value.entries());
		},
		buffer -> new StorageGridChunkPayload(
			UUIDUtil.STREAM_CODEC.decode(buffer),
			ByteBufCodecs.VAR_INT.decode(buffer),
			QUERY_CODEC.decode(buffer),
			StorageSort.STREAM_CODEC.decode(buffer),
			ByteBufCodecs.VAR_INT.decode(buffer),
			ByteBufCodecs.VAR_INT.decode(buffer),
			ENTRIES_CODEC.decode(buffer)
		)
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
