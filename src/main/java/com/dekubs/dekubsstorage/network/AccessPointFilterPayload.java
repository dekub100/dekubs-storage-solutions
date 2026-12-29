package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

public record AccessPointFilterPayload(BlockPos pos, ItemStack filter) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<AccessPointFilterPayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("access_point_filter")
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, AccessPointFilterPayload> STREAM_CODEC = StreamCodec.composite(
		BlockPos.STREAM_CODEC,
		AccessPointFilterPayload::pos,
		ItemStack.OPTIONAL_STREAM_CODEC,
		AccessPointFilterPayload::filter,
		AccessPointFilterPayload::new
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
