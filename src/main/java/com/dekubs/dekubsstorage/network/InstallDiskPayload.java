package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record InstallDiskPayload(UUID networkId, int slot) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<InstallDiskPayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("install_disk")
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, InstallDiskPayload> STREAM_CODEC = StreamCodec.composite(
		UUIDUtil.STREAM_CODEC,
		InstallDiskPayload::networkId,
		ByteBufCodecs.VAR_INT,
		InstallDiskPayload::slot,
		InstallDiskPayload::new
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
