package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

public record TakeItemPayload(UUID networkId, ItemStack key, int amount, TakeMode mode) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<TakeItemPayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("take_item")
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, TakeItemPayload> STREAM_CODEC = StreamCodec.composite(
		UUIDUtil.STREAM_CODEC,
		TakeItemPayload::networkId,
		ItemStack.OPTIONAL_UNTRUSTED_STREAM_CODEC,
		TakeItemPayload::key,
		ByteBufCodecs.VAR_INT,
		TakeItemPayload::amount,
		TakeMode.STREAM_CODEC,
		TakeItemPayload::mode,
		TakeItemPayload::new
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
