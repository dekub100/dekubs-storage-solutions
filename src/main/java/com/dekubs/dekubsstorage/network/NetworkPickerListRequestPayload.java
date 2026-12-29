package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record NetworkPickerListRequestPayload(int page) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<NetworkPickerListRequestPayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("picker_list_request")
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, NetworkPickerListRequestPayload> STREAM_CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT,
		NetworkPickerListRequestPayload::page,
		NetworkPickerListRequestPayload::new
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
