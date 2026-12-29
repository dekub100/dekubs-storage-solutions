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

public record NetworkNamesPayload(List<NetworkNameEntry> entries) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<NetworkNamesPayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("network_names")
	);

	private static final StreamCodec<RegistryFriendlyByteBuf, List<NetworkNameEntry>> ENTRIES_CODEC = NetworkNameEntry.STREAM_CODEC
		.apply(ByteBufCodecs.list(StorageHubLimits.MAX_SYNCED_NETWORK_NAMES));

	public static final StreamCodec<RegistryFriendlyByteBuf, NetworkNamesPayload> STREAM_CODEC = StreamCodec.composite(
		ENTRIES_CODEC,
		NetworkNamesPayload::entries,
		NetworkNamesPayload::new
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	public record NetworkNameEntry(UUID networkId, String customName, NetworkColor color) {
		public static final StreamCodec<RegistryFriendlyByteBuf, NetworkNameEntry> STREAM_CODEC = StreamCodec.composite(
			UUIDUtil.STREAM_CODEC,
			NetworkNameEntry::networkId,
			ByteBufCodecs.stringUtf8(StorageHubLimits.MAX_NETWORK_NAME_LENGTH),
			NetworkNameEntry::customName,
			NetworkColor.STREAM_CODEC,
			NetworkNameEntry::color,
			NetworkNameEntry::new
		);
	}
}
