package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record ManagerListRequestPayload(int page) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ManagerListRequestPayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("manager_list_request")
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, ManagerListRequestPayload> STREAM_CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT,
		ManagerListRequestPayload::page,
		ManagerListRequestPayload::new
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
