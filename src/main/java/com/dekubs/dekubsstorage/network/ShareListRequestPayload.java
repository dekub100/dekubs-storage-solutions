package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record ShareListRequestPayload(UUID networkId) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ShareListRequestPayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("share_list_request")
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, ShareListRequestPayload> STREAM_CODEC = StreamCodec.composite(
		UUIDUtil.STREAM_CODEC,
		ShareListRequestPayload::networkId,
		ShareListRequestPayload::new
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
