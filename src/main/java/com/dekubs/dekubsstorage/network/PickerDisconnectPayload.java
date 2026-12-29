package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record PickerDisconnectPayload(PickerTarget target, BlockPos pos, int slot) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<PickerDisconnectPayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("picker_disconnect")
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, PickerDisconnectPayload> STREAM_CODEC = StreamCodec.composite(
		PickerTarget.STREAM_CODEC,
		PickerDisconnectPayload::target,
		BlockPos.STREAM_CODEC,
		PickerDisconnectPayload::pos,
		ByteBufCodecs.VAR_INT,
		PickerDisconnectPayload::slot,
		PickerDisconnectPayload::new
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
