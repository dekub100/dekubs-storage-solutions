package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jspecify.annotations.Nullable;

public record ActionResultPayload(
	@Nullable UUID networkId,
	@Nullable UUID hubId,
	boolean success,
	StorageError error
) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ActionResultPayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("action_result")
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, ActionResultPayload> STREAM_CODEC = StreamCodec.of(
		(buffer, value) -> {
			PayloadCodecs.OPTIONAL_UUID.encode(buffer, Optional.ofNullable(value.networkId()));
			PayloadCodecs.OPTIONAL_UUID.encode(buffer, Optional.ofNullable(value.hubId()));
			ByteBufCodecs.BOOL.encode(buffer, value.success());
			StorageError.STREAM_CODEC.encode(buffer, value.error());
		},
		buffer -> new ActionResultPayload(
			PayloadCodecs.OPTIONAL_UUID.decode(buffer).orElse(null),
			PayloadCodecs.OPTIONAL_UUID.decode(buffer).orElse(null),
			ByteBufCodecs.BOOL.decode(buffer),
			StorageError.STREAM_CODEC.decode(buffer)
		)
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
