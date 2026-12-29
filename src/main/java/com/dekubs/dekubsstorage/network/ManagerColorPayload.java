package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import com.dekubs.dekubsstorage.storage.NetworkColor;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record ManagerColorPayload(UUID networkId, NetworkColor color) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ManagerColorPayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("manager_color")
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, ManagerColorPayload> STREAM_CODEC = StreamCodec.composite(
		UUIDUtil.STREAM_CODEC,
		ManagerColorPayload::networkId,
		NetworkColor.STREAM_CODEC,
		ManagerColorPayload::color,
		ManagerColorPayload::new
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
