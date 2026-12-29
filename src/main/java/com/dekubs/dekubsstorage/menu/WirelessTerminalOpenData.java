package com.dekubs.dekubsstorage.menu;

import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record WirelessTerminalOpenData(UUID networkId, int terminalSlot) {
	public static final StreamCodec<RegistryFriendlyByteBuf, WirelessTerminalOpenData> STREAM_CODEC = StreamCodec.composite(
		UUIDUtil.STREAM_CODEC,
		WirelessTerminalOpenData::networkId,
		ByteBufCodecs.VAR_INT,
		WirelessTerminalOpenData::terminalSlot,
		WirelessTerminalOpenData::new
	);
}
