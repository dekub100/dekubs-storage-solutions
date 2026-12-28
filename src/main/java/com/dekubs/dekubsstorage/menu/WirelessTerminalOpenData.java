package com.dekubs.dekubsstorage.menu;

import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

public record WirelessTerminalOpenData(UUID networkId) {
	public static final StreamCodec<RegistryFriendlyByteBuf, WirelessTerminalOpenData> STREAM_CODEC = StreamCodec.of(
		(buffer, value) -> UUIDUtil.STREAM_CODEC.encode(buffer, value.networkId()),
		buffer -> new WirelessTerminalOpenData(UUIDUtil.STREAM_CODEC.decode(buffer))
	);
}
