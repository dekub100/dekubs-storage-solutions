package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record StorageViewerPagePayload(
	UUID networkId,
	int requestId,
	int page,
	int totalPages,
	int totalEntries,
	long usedCapacity,
	long totalCapacity,
	List<StorageHubStatePayload.GridEntry> entries
) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<StorageViewerPagePayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("storage_viewer_page")
	);

	private static final StreamCodec<RegistryFriendlyByteBuf, List<StorageHubStatePayload.GridEntry>> ENTRIES_CODEC =
		StorageHubStatePayload.GridEntry.STREAM_CODEC.apply(ByteBufCodecs.list(StorageHubLimits.GRID_PAGE_SIZE));

	public static final StreamCodec<RegistryFriendlyByteBuf, StorageViewerPagePayload> STREAM_CODEC = StreamCodec.composite(
		UUIDUtil.STREAM_CODEC,
		StorageViewerPagePayload::networkId,
		ByteBufCodecs.VAR_INT,
		StorageViewerPagePayload::requestId,
		ByteBufCodecs.VAR_INT,
		StorageViewerPagePayload::page,
		ByteBufCodecs.VAR_INT,
		StorageViewerPagePayload::totalPages,
		ByteBufCodecs.VAR_INT,
		StorageViewerPagePayload::totalEntries,
		ByteBufCodecs.VAR_LONG,
		StorageViewerPagePayload::usedCapacity,
		ByteBufCodecs.VAR_LONG,
		StorageViewerPagePayload::totalCapacity,
		ENTRIES_CODEC,
		StorageViewerPagePayload::entries,
		StorageViewerPagePayload::new
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
