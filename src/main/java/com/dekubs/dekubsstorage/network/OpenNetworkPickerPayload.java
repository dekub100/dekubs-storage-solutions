package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jspecify.annotations.Nullable;

public record OpenNetworkPickerPayload(
	PickerTarget target,
	BlockPos pos,
	int slot,
	@Nullable UUID boundNetwork,
	@Nullable String boundName
) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<OpenNetworkPickerPayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("open_picker")
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, OpenNetworkPickerPayload> STREAM_CODEC = StreamCodec.of(
		(buffer, value) -> {
			PickerTarget.STREAM_CODEC.encode(buffer, value.target());
			BlockPos.STREAM_CODEC.encode(buffer, value.pos());
			ByteBufCodecs.VAR_INT.encode(buffer, value.slot());
			PayloadCodecs.OPTIONAL_UUID.encode(buffer, Optional.ofNullable(value.boundNetwork()));
			PayloadCodecs.OPTIONAL_NETWORK_NAME.encode(buffer, Optional.ofNullable(value.boundName()));
		},
		buffer -> new OpenNetworkPickerPayload(
			PickerTarget.STREAM_CODEC.decode(buffer),
			BlockPos.STREAM_CODEC.decode(buffer),
			ByteBufCodecs.VAR_INT.decode(buffer),
			PayloadCodecs.OPTIONAL_UUID.decode(buffer).orElse(null),
			PayloadCodecs.OPTIONAL_NETWORK_NAME.decode(buffer).orElse(null)
		)
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
