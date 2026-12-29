package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record NetworkPickerListPayload(
	int page,
	int totalPages,
	int totalEntries,
	List<NetworkPickerEntry> entries
) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<NetworkPickerListPayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("picker_list")
	);

	private static final StreamCodec<RegistryFriendlyByteBuf, List<NetworkPickerEntry>> ENTRIES_CODEC = NetworkPickerEntry.STREAM_CODEC
		.apply(ByteBufCodecs.list(StorageHubLimits.PICKER_PAGE_SIZE));

	public static final StreamCodec<RegistryFriendlyByteBuf, NetworkPickerListPayload> STREAM_CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT,
		NetworkPickerListPayload::page,
		ByteBufCodecs.VAR_INT,
		NetworkPickerListPayload::totalPages,
		ByteBufCodecs.VAR_INT,
		NetworkPickerListPayload::totalEntries,
		ENTRIES_CODEC,
		NetworkPickerListPayload::entries,
		NetworkPickerListPayload::new
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
