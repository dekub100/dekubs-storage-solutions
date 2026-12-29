package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record ManagerDeletePayload(UUID networkId) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ManagerDeletePayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("manager_delete")
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, ManagerDeletePayload> STREAM_CODEC = StreamCodec.composite(
		UUIDUtil.STREAM_CODEC,
		ManagerDeletePayload::networkId,
		ManagerDeletePayload::new
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
