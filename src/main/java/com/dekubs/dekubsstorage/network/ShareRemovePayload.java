package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record ShareRemovePayload(UUID networkId, UUID playerId) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ShareRemovePayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("share_remove")
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, ShareRemovePayload> STREAM_CODEC = StreamCodec.composite(
		UUIDUtil.STREAM_CODEC,
		ShareRemovePayload::networkId,
		UUIDUtil.STREAM_CODEC,
		ShareRemovePayload::playerId,
		ShareRemovePayload::new
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
