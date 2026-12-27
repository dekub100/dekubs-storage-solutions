package com.dekubs.dekubsstorage.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public enum StorageSort {
	NAME_ASC,
	COUNT_DESC;

	public static final StreamCodec<ByteBuf, StorageSort> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(
		StorageSort::fromId,
		StorageSort::id
	);

	public int id() {
		return this.ordinal();
	}

	public static StorageSort fromId(int id) {
		StorageSort[] values = values();
		if (id < 0 || id >= values.length) {
			return StorageHubLimits.DEFAULT_SORT;
		}
		return values[id];
	}
}
