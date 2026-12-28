package com.dekubs.dekubsstorage.menu;

import com.dekubs.dekubsstorage.storage.NetworkRecord;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import org.jspecify.annotations.Nullable;

public record WirelessAccessPointOpenData(@Nullable UUID boundNetwork, @Nullable String cachedNetworkName) {
	private static final StreamCodec<RegistryFriendlyByteBuf, Optional<UUID>> OPTIONAL_NETWORK_ID = ByteBufCodecs.optional(
		UUIDUtil.STREAM_CODEC
	);
	private static final StreamCodec<RegistryFriendlyByteBuf, Optional<String>> OPTIONAL_NAME = ByteBufCodecs.optional(
		ByteBufCodecs.stringUtf8(NetworkRecord.MAX_NAME_LENGTH)
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, WirelessAccessPointOpenData> STREAM_CODEC = StreamCodec.of(
		(buffer, value) -> {
			OPTIONAL_NETWORK_ID.encode(buffer, Optional.ofNullable(value.boundNetwork()));
			OPTIONAL_NAME.encode(buffer, Optional.ofNullable(value.cachedNetworkName()));
		},
		buffer -> new WirelessAccessPointOpenData(
			OPTIONAL_NETWORK_ID.decode(buffer).orElse(null),
			OPTIONAL_NAME.decode(buffer).orElse(null)
		)
	);
}
