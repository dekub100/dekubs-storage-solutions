package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import com.dekubs.dekubsstorage.storage.NetworkColor;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record ManagerListPayload(
	int page,
	int totalPages,
	int totalEntries,
	List<ManagerEntry> entries
) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ManagerListPayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("manager_list")
	);

	private static final StreamCodec<RegistryFriendlyByteBuf, List<ManagerEntry>> ENTRIES_CODEC = ManagerEntry.STREAM_CODEC
		.apply(ByteBufCodecs.list(StorageHubLimits.MANAGER_PAGE_SIZE));

	public static final StreamCodec<RegistryFriendlyByteBuf, ManagerListPayload> STREAM_CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT,
		ManagerListPayload::page,
		ByteBufCodecs.VAR_INT,
		ManagerListPayload::totalPages,
		ByteBufCodecs.VAR_INT,
		ManagerListPayload::totalEntries,
		ENTRIES_CODEC,
		ManagerListPayload::entries,
		ManagerListPayload::new
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	public record ManagerEntry(
		UUID networkId,
		String name,
		NetworkColor color,
		String role,
		int hubCount,
		int diskCount,
		long stored,
		long capacity
	) {
		public static final StreamCodec<RegistryFriendlyByteBuf, ManagerEntry> STREAM_CODEC = StreamCodec.of(
			(buffer, value) -> {
				UUIDUtil.STREAM_CODEC.encode(buffer, value.networkId());
				ByteBufCodecs.stringUtf8(StorageHubLimits.MAX_NETWORK_NAME_LENGTH).encode(buffer, value.name());
				NetworkColor.STREAM_CODEC.encode(buffer, value.color());
				ByteBufCodecs.stringUtf8(StorageHubLimits.MAX_ROLE_LENGTH).encode(buffer, value.role());
				ByteBufCodecs.VAR_INT.encode(buffer, value.hubCount());
				ByteBufCodecs.VAR_INT.encode(buffer, value.diskCount());
				ByteBufCodecs.VAR_LONG.encode(buffer, value.stored());
				ByteBufCodecs.VAR_LONG.encode(buffer, value.capacity());
			},
			buffer -> new ManagerEntry(
				UUIDUtil.STREAM_CODEC.decode(buffer),
				ByteBufCodecs.stringUtf8(StorageHubLimits.MAX_NETWORK_NAME_LENGTH).decode(buffer),
				NetworkColor.STREAM_CODEC.decode(buffer),
				ByteBufCodecs.stringUtf8(StorageHubLimits.MAX_ROLE_LENGTH).decode(buffer),
				ByteBufCodecs.VAR_INT.decode(buffer),
				ByteBufCodecs.VAR_INT.decode(buffer),
				ByteBufCodecs.VAR_LONG.decode(buffer),
				ByteBufCodecs.VAR_LONG.decode(buffer)
			)
		);
	}
}
