package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

public record StorageHubStatePayload(
	UUID networkId,
	int requestId,
	String query,
	StorageSort sort,
	int gridPage,
	int diskPage,
	int diskPages,
	int totalEntries,
	long usedCapacity,
	long totalCapacity,
	boolean canManageShares,
	List<GridEntry> entries,
	List<DiskBayEntry> diskEntries
) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<StorageHubStatePayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("storage_state")
	);

	private static final StreamCodec<RegistryFriendlyByteBuf, List<GridEntry>> GRID_ENTRIES_CODEC = GridEntry.STREAM_CODEC.apply(
		ByteBufCodecs.list(StorageHubLimits.GRID_PAGE_SIZE)
	);
	private static final StreamCodec<RegistryFriendlyByteBuf, List<DiskBayEntry>> DISK_ENTRIES_CODEC = DiskBayEntry.STREAM_CODEC.apply(
		ByteBufCodecs.list(StorageHubLimits.DISK_BAY_PAGE_SIZE)
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, StorageHubStatePayload> STREAM_CODEC = StreamCodec.composite(
		UUIDUtil.STREAM_CODEC,
		StorageHubStatePayload::networkId,
		ByteBufCodecs.VAR_INT,
		StorageHubStatePayload::requestId,
		ByteBufCodecs.stringUtf8(StorageHubLimits.MAX_QUERY_LENGTH),
		StorageHubStatePayload::query,
		StorageSort.STREAM_CODEC,
		StorageHubStatePayload::sort,
		ByteBufCodecs.VAR_INT,
		StorageHubStatePayload::gridPage,
		ByteBufCodecs.VAR_INT,
		StorageHubStatePayload::diskPage,
		ByteBufCodecs.VAR_INT,
		StorageHubStatePayload::diskPages,
		ByteBufCodecs.VAR_INT,
		StorageHubStatePayload::totalEntries,
		ByteBufCodecs.VAR_LONG,
		StorageHubStatePayload::usedCapacity,
		ByteBufCodecs.VAR_LONG,
		StorageHubStatePayload::totalCapacity,
		ByteBufCodecs.BOOL,
		StorageHubStatePayload::canManageShares,
		GRID_ENTRIES_CODEC,
		StorageHubStatePayload::entries,
		DISK_ENTRIES_CODEC,
		StorageHubStatePayload::diskEntries,
		StorageHubStatePayload::new
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	public record GridEntry(ItemStack key, long count) {
		public static final StreamCodec<RegistryFriendlyByteBuf, GridEntry> STREAM_CODEC = StreamCodec.composite(
			ItemStack.STREAM_CODEC,
			GridEntry::key,
			ByteBufCodecs.VAR_LONG,
			GridEntry::count,
			GridEntry::new
		);
	}

	public record DiskBayEntry(int slot, UUID diskId, ItemStack stack, int stored, int capacity) {
		public static final StreamCodec<RegistryFriendlyByteBuf, DiskBayEntry> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT,
			DiskBayEntry::slot,
			UUIDUtil.STREAM_CODEC,
			DiskBayEntry::diskId,
			ItemStack.STREAM_CODEC,
			DiskBayEntry::stack,
			ByteBufCodecs.VAR_INT,
			DiskBayEntry::stored,
			ByteBufCodecs.VAR_INT,
			DiskBayEntry::capacity,
			DiskBayEntry::new
		);
	}
}
