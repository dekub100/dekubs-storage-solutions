package com.dekubs.dekubsstorage.menu;

import com.dekubs.dekubsstorage.network.PayloadCodecs;
import com.dekubs.dekubsstorage.network.StorageHubLimits;
import com.dekubs.dekubsstorage.network.StorageHubStatePayload;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import org.jspecify.annotations.Nullable;

public record StorageHubOpenData(
	BlockPos pos,
	UUID hubId,
	@Nullable UUID networkId,
	@Nullable String networkName,
	boolean unbound,
	List<StorageHubStatePayload.DiskBayEntry> diskEntries
) {
	private static final StreamCodec<RegistryFriendlyByteBuf, List<StorageHubStatePayload.DiskBayEntry>> DISK_ENTRIES_CODEC = StorageHubStatePayload.DiskBayEntry.STREAM_CODEC
		.apply(ByteBufCodecs.list(StorageHubLimits.DISK_BAY_PAGE_SIZE));

	public static final StreamCodec<RegistryFriendlyByteBuf, StorageHubOpenData> STREAM_CODEC = StreamCodec.of(
		(buffer, value) -> {
			BlockPos.STREAM_CODEC.encode(buffer, value.pos());
			UUIDUtil.STREAM_CODEC.encode(buffer, value.hubId());
			PayloadCodecs.OPTIONAL_UUID.encode(buffer, Optional.ofNullable(value.networkId()));
			PayloadCodecs.OPTIONAL_NETWORK_NAME.encode(buffer, Optional.ofNullable(value.networkName()));
			ByteBufCodecs.BOOL.encode(buffer, value.unbound());
			DISK_ENTRIES_CODEC.encode(buffer, value.diskEntries() == null ? List.of() : value.diskEntries());
		},
		buffer -> new StorageHubOpenData(
			BlockPos.STREAM_CODEC.decode(buffer),
			UUIDUtil.STREAM_CODEC.decode(buffer),
			PayloadCodecs.OPTIONAL_UUID.decode(buffer).orElse(null),
			PayloadCodecs.OPTIONAL_NETWORK_NAME.decode(buffer).orElse(null),
			ByteBufCodecs.BOOL.decode(buffer),
			DISK_ENTRIES_CODEC.decode(buffer)
		)
	);
}
