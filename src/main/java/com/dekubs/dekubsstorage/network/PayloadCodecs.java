package com.dekubs.dekubsstorage.network;

import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public final class PayloadCodecs {
	public static final StreamCodec<RegistryFriendlyByteBuf, Optional<UUID>> OPTIONAL_UUID = ByteBufCodecs.optional(
		UUIDUtil.STREAM_CODEC
	);
	public static final StreamCodec<RegistryFriendlyByteBuf, Optional<String>> OPTIONAL_NETWORK_NAME = ByteBufCodecs.optional(
		ByteBufCodecs.stringUtf8(StorageHubLimits.MAX_NETWORK_NAME_LENGTH)
	);

	private PayloadCodecs() {
	}
}
