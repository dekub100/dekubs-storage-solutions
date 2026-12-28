package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record ShareListPayload(
	UUID networkId,
	String customName,
	List<ShareEntry> entries,
	StorageError error
) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ShareListPayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("share_list")
	);

	private static final StreamCodec<RegistryFriendlyByteBuf, List<ShareEntry>> ENTRIES_CODEC = ShareEntry.STREAM_CODEC.apply(
		ByteBufCodecs.list(StorageHubLimits.HARD_MAX_SHARE_ENTRIES)
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, ShareListPayload> STREAM_CODEC = StreamCodec.composite(
		UUIDUtil.STREAM_CODEC,
		ShareListPayload::networkId,
		ByteBufCodecs.stringUtf8(StorageHubLimits.MAX_NETWORK_NAME_LENGTH),
		ShareListPayload::customName,
		ENTRIES_CODEC,
		ShareListPayload::entries,
		StorageError.STREAM_CODEC,
		ShareListPayload::error,
		ShareListPayload::new
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	public record ShareEntry(UUID playerId, String name) {
		public static final StreamCodec<RegistryFriendlyByteBuf, ShareEntry> STREAM_CODEC = StreamCodec.composite(
			UUIDUtil.STREAM_CODEC,
			ShareEntry::playerId,
			ByteBufCodecs.stringUtf8(StorageHubLimits.MAX_SHARE_NAME_LENGTH),
			ShareEntry::name,
			ShareEntry::new
		);
	}
}
