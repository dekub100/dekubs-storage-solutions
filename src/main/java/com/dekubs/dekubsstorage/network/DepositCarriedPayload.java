package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record DepositCarriedPayload(UUID networkId, int amount) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<DepositCarriedPayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("deposit_carried")
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, DepositCarriedPayload> STREAM_CODEC = StreamCodec.composite(
		UUIDUtil.STREAM_CODEC,
		DepositCarriedPayload::networkId,
		ByteBufCodecs.VAR_INT,
		DepositCarriedPayload::amount,
		DepositCarriedPayload::new
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
