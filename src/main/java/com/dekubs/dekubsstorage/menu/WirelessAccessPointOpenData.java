package com.dekubs.dekubsstorage.menu;

import com.dekubs.dekubsstorage.network.PayloadCodecs;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import org.jspecify.annotations.Nullable;

public record WirelessAccessPointOpenData(
	BlockPos pos,
	@Nullable UUID boundNetwork,
	@Nullable String cachedNetworkName,
	boolean canManageBinding
) {
	public static final StreamCodec<RegistryFriendlyByteBuf, WirelessAccessPointOpenData> STREAM_CODEC = StreamCodec.of(
		(buffer, value) -> {
			BlockPos.STREAM_CODEC.encode(buffer, value.pos());
			PayloadCodecs.OPTIONAL_UUID.encode(buffer, Optional.ofNullable(value.boundNetwork()));
			PayloadCodecs.OPTIONAL_NETWORK_NAME.encode(buffer, Optional.ofNullable(value.cachedNetworkName()));
			ByteBufCodecs.BOOL.encode(buffer, value.canManageBinding());
		},
		buffer -> new WirelessAccessPointOpenData(
			BlockPos.STREAM_CODEC.decode(buffer),
			PayloadCodecs.OPTIONAL_UUID.decode(buffer).orElse(null),
			PayloadCodecs.OPTIONAL_NETWORK_NAME.decode(buffer).orElse(null),
			ByteBufCodecs.BOOL.decode(buffer)
		)
	);
}
