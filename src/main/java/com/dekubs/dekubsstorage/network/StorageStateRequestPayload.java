package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jspecify.annotations.Nullable;

public record StorageStateRequestPayload(
	@Nullable UUID networkId,
	@Nullable UUID hubId,
	int requestId,
	String query,
	int gridPage,
	int diskPage,
	StorageSort sort
) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<StorageStateRequestPayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("storage_state_request")
	);

	private static final StreamCodec<RegistryFriendlyByteBuf, String> QUERY_CODEC = StreamCodec.of(
		(buffer, value) -> buffer.writeUtf(value, StorageHubLimits.MAX_QUERY_LENGTH),
		buffer -> buffer.readUtf(StorageHubLimits.MAX_QUERY_LENGTH)
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, StorageStateRequestPayload> STREAM_CODEC = StreamCodec.of(
		(buffer, value) -> {
			PayloadCodecs.OPTIONAL_UUID.encode(buffer, Optional.ofNullable(value.networkId()));
			PayloadCodecs.OPTIONAL_UUID.encode(buffer, Optional.ofNullable(value.hubId()));
			ByteBufCodecs.VAR_INT.encode(buffer, value.requestId());
			QUERY_CODEC.encode(buffer, value.query() == null ? "" : value.query());
			ByteBufCodecs.VAR_INT.encode(buffer, value.gridPage());
			ByteBufCodecs.VAR_INT.encode(buffer, value.diskPage());
			StorageSort.STREAM_CODEC.encode(buffer, value.sort() == null ? StorageHubLimits.DEFAULT_SORT : value.sort());
		},
		buffer -> new StorageStateRequestPayload(
			PayloadCodecs.OPTIONAL_UUID.decode(buffer).orElse(null),
			PayloadCodecs.OPTIONAL_UUID.decode(buffer).orElse(null),
			ByteBufCodecs.VAR_INT.decode(buffer),
			QUERY_CODEC.decode(buffer),
			ByteBufCodecs.VAR_INT.decode(buffer),
			ByteBufCodecs.VAR_INT.decode(buffer),
			StorageSort.STREAM_CODEC.decode(buffer)
		)
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
