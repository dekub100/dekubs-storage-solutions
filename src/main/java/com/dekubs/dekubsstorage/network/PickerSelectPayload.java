package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record PickerSelectPayload(PickerTarget target, BlockPos pos, int slot, UUID networkId) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<PickerSelectPayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("picker_select")
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, PickerSelectPayload> STREAM_CODEC = StreamCodec.composite(
		PickerTarget.STREAM_CODEC,
		PickerSelectPayload::target,
		BlockPos.STREAM_CODEC,
		PickerSelectPayload::pos,
		ByteBufCodecs.VAR_INT,
		PickerSelectPayload::slot,
		UUIDUtil.STREAM_CODEC,
		PickerSelectPayload::networkId,
		PickerSelectPayload::new
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
