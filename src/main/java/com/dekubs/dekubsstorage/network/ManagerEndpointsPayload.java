package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import com.dekubs.dekubsstorage.storage.EndpointLocation;
import com.dekubs.dekubsstorage.storage.EndpointType;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record ManagerEndpointsPayload(
	UUID networkId,
	int page,
	int totalPages,
	int totalEntries,
	List<ManagerEndpointEntry> entries,
	StorageError error
) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ManagerEndpointsPayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("manager_endpoints")
	);

	private static final StreamCodec<RegistryFriendlyByteBuf, List<ManagerEndpointEntry>> ENTRIES_CODEC = ManagerEndpointEntry.STREAM_CODEC
		.apply(ByteBufCodecs.list(StorageHubLimits.MANAGER_ENDPOINT_PAGE_SIZE));

	public static final StreamCodec<RegistryFriendlyByteBuf, ManagerEndpointsPayload> STREAM_CODEC = StreamCodec.composite(
		UUIDUtil.STREAM_CODEC,
		ManagerEndpointsPayload::networkId,
		ByteBufCodecs.VAR_INT,
		ManagerEndpointsPayload::page,
		ByteBufCodecs.VAR_INT,
		ManagerEndpointsPayload::totalPages,
		ByteBufCodecs.VAR_INT,
		ManagerEndpointsPayload::totalEntries,
		ENTRIES_CODEC,
		ManagerEndpointsPayload::entries,
		StorageError.STREAM_CODEC,
		ManagerEndpointsPayload::error,
		ManagerEndpointsPayload::new
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	public record ManagerEndpointEntry(EndpointType type, EndpointLocation location, int diskCount) {
		public static final StreamCodec<RegistryFriendlyByteBuf, ManagerEndpointEntry> STREAM_CODEC = StreamCodec.of(
			(buffer, value) -> {
				EndpointType.STREAM_CODEC.encode(buffer, value.type());
				Identifier.STREAM_CODEC.encode(buffer, value.location().dimension());
				BlockPos.STREAM_CODEC.encode(buffer, value.location().pos());
				ByteBufCodecs.VAR_INT.encode(buffer, value.diskCount());
			},
			buffer -> new ManagerEndpointEntry(
				EndpointType.STREAM_CODEC.decode(buffer),
				new EndpointLocation(
					Identifier.STREAM_CODEC.decode(buffer),
					BlockPos.STREAM_CODEC.decode(buffer)
				),
				ByteBufCodecs.VAR_INT.decode(buffer)
			)
		);
	}
}
