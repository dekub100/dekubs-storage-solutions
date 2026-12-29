package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

public record StorageHubStatePayload(
	@Nullable UUID hubId,
	@Nullable UUID networkId,
	@Nullable String networkName,
	boolean unbound,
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
	boolean canManageDiskBay,
	boolean canChangeNetwork,
	List<GridEntry> entries,
	List<DiskBayEntry> diskEntries
) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<StorageHubStatePayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("storage_state")
	);

	private static final StreamCodec<RegistryFriendlyByteBuf, String> QUERY_CODEC = StreamCodec.of(
		(buffer, value) -> buffer.writeUtf(value, StorageHubLimits.MAX_QUERY_LENGTH),
		buffer -> buffer.readUtf(StorageHubLimits.MAX_QUERY_LENGTH)
	);
	private static final StreamCodec<RegistryFriendlyByteBuf, List<GridEntry>> GRID_ENTRIES_CODEC = GridEntry.STREAM_CODEC.apply(
		ByteBufCodecs.list(StorageHubLimits.GRID_PAGE_SIZE)
	);
	private static final StreamCodec<RegistryFriendlyByteBuf, List<DiskBayEntry>> DISK_ENTRIES_CODEC = DiskBayEntry.STREAM_CODEC.apply(
		ByteBufCodecs.list(StorageHubLimits.DISK_BAY_PAGE_SIZE)
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, StorageHubStatePayload> STREAM_CODEC = StreamCodec.of(
		(buffer, value) -> {
			PayloadCodecs.OPTIONAL_UUID.encode(buffer, Optional.ofNullable(value.hubId()));
			PayloadCodecs.OPTIONAL_UUID.encode(buffer, Optional.ofNullable(value.networkId()));
			PayloadCodecs.OPTIONAL_NETWORK_NAME.encode(buffer, Optional.ofNullable(value.networkName()));
			ByteBufCodecs.BOOL.encode(buffer, value.unbound());
			ByteBufCodecs.VAR_INT.encode(buffer, value.requestId());
			QUERY_CODEC.encode(buffer, value.query() == null ? "" : value.query());
			StorageSort.STREAM_CODEC.encode(buffer, value.sort() == null ? StorageHubLimits.DEFAULT_SORT : value.sort());
			ByteBufCodecs.VAR_INT.encode(buffer, value.gridPage());
			ByteBufCodecs.VAR_INT.encode(buffer, value.diskPage());
			ByteBufCodecs.VAR_INT.encode(buffer, value.diskPages());
			ByteBufCodecs.VAR_INT.encode(buffer, value.totalEntries());
			ByteBufCodecs.VAR_LONG.encode(buffer, value.usedCapacity());
			ByteBufCodecs.VAR_LONG.encode(buffer, value.totalCapacity());
			ByteBufCodecs.BOOL.encode(buffer, value.canManageShares());
			ByteBufCodecs.BOOL.encode(buffer, value.canManageDiskBay());
			ByteBufCodecs.BOOL.encode(buffer, value.canChangeNetwork());
			GRID_ENTRIES_CODEC.encode(buffer, value.entries() == null ? List.of() : value.entries());
			DISK_ENTRIES_CODEC.encode(buffer, value.diskEntries() == null ? List.of() : value.diskEntries());
		},
		buffer -> new StorageHubStatePayload(
			PayloadCodecs.OPTIONAL_UUID.decode(buffer).orElse(null),
			PayloadCodecs.OPTIONAL_UUID.decode(buffer).orElse(null),
			PayloadCodecs.OPTIONAL_NETWORK_NAME.decode(buffer).orElse(null),
			ByteBufCodecs.BOOL.decode(buffer),
			ByteBufCodecs.VAR_INT.decode(buffer),
			QUERY_CODEC.decode(buffer),
			StorageSort.STREAM_CODEC.decode(buffer),
			ByteBufCodecs.VAR_INT.decode(buffer),
			ByteBufCodecs.VAR_INT.decode(buffer),
			ByteBufCodecs.VAR_INT.decode(buffer),
			ByteBufCodecs.VAR_INT.decode(buffer),
			ByteBufCodecs.VAR_LONG.decode(buffer),
			ByteBufCodecs.VAR_LONG.decode(buffer),
			ByteBufCodecs.BOOL.decode(buffer),
			ByteBufCodecs.BOOL.decode(buffer),
			ByteBufCodecs.BOOL.decode(buffer),
			GRID_ENTRIES_CODEC.decode(buffer),
			DISK_ENTRIES_CODEC.decode(buffer)
		)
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
