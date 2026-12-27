package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record InstallHeldDiskPayload(UUID networkId) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<InstallHeldDiskPayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("install_held_disk")
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, InstallHeldDiskPayload> STREAM_CODEC = StreamCodec.composite(
		UUIDUtil.STREAM_CODEC,
		InstallHeldDiskPayload::networkId,
		InstallHeldDiskPayload::new
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
