package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record ActionResultPayload(UUID networkId, boolean success, StorageError error) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ActionResultPayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("action_result")
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, ActionResultPayload> STREAM_CODEC = StreamCodec.composite(
		UUIDUtil.STREAM_CODEC,
		ActionResultPayload::networkId,
		ByteBufCodecs.BOOL,
		ActionResultPayload::success,
		StorageError.STREAM_CODEC,
		ActionResultPayload::error,
		ActionResultPayload::new
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
