package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record PickerCreatePayload(PickerTarget target, BlockPos pos, int slot) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<PickerCreatePayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("picker_create")
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, PickerCreatePayload> STREAM_CODEC = StreamCodec.composite(
		PickerTarget.STREAM_CODEC,
		PickerCreatePayload::target,
		BlockPos.STREAM_CODEC,
		PickerCreatePayload::pos,
		ByteBufCodecs.VAR_INT,
		PickerCreatePayload::slot,
		PickerCreatePayload::new
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
