package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record ShareAddPayload(UUID networkId, String playerName) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ShareAddPayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("share_add")
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, ShareAddPayload> STREAM_CODEC = StreamCodec.composite(
		UUIDUtil.STREAM_CODEC,
		ShareAddPayload::networkId,
		ByteBufCodecs.stringUtf8(StorageHubLimits.MAX_PLAYER_NAME_LENGTH),
		ShareAddPayload::playerName,
		ShareAddPayload::new
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
