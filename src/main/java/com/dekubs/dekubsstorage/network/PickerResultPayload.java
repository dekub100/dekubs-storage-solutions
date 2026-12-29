package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record PickerResultPayload(StorageError error) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<PickerResultPayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("picker_result")
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, PickerResultPayload> STREAM_CODEC = StreamCodec.composite(
		StorageError.STREAM_CODEC,
		PickerResultPayload::error,
		PickerResultPayload::new
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
