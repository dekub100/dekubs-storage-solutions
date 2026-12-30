package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record ManagerEndpointsRequestPayload(UUID networkId, int page) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ManagerEndpointsRequestPayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("manager_endpoints_request")
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, ManagerEndpointsRequestPayload> STREAM_CODEC = StreamCodec.composite(
		UUIDUtil.STREAM_CODEC,
		ManagerEndpointsRequestPayload::networkId,
		ByteBufCodecs.VAR_INT,
		ManagerEndpointsRequestPayload::page,
		ManagerEndpointsRequestPayload::new
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
