package com.dekubs.dekubsstorage.menu;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

public record StorageHubOpenData(BlockPos pos, UUID networkId) {
	public static final StreamCodec<RegistryFriendlyByteBuf, StorageHubOpenData> STREAM_CODEC = StreamCodec.composite(
		BlockPos.STREAM_CODEC,
		StorageHubOpenData::pos,
		UUIDUtil.STREAM_CODEC,
		StorageHubOpenData::networkId,
		StorageHubOpenData::new
	);
}
