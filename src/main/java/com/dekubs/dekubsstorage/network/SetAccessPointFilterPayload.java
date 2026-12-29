package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

public record SetAccessPointFilterPayload(BlockPos pos, ItemStack filter) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SetAccessPointFilterPayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("set_access_point_filter")
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, SetAccessPointFilterPayload> STREAM_CODEC = StreamCodec.composite(
		BlockPos.STREAM_CODEC,
		SetAccessPointFilterPayload::pos,
		ItemStack.OPTIONAL_UNTRUSTED_STREAM_CODEC,
		SetAccessPointFilterPayload::filter,
		SetAccessPointFilterPayload::new
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
