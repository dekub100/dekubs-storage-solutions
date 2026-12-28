package com.dekubs.dekubsstorage.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public enum StorageSort {
	NAME_ASC,
	COUNT_DESC,
	NAME_DESC,
	COUNT_ASC;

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

	public StorageSort next() {
		return switch (this) {
			case NAME_ASC -> NAME_DESC;
			case NAME_DESC -> COUNT_DESC;
			case COUNT_DESC -> COUNT_ASC;
			case COUNT_ASC -> NAME_ASC;
		};
	}

	public String translationKey() {
		return switch (this) {
			case NAME_ASC -> "gui.dekubs_storage.sort.name_asc";
			case NAME_DESC -> "gui.dekubs_storage.sort.name_desc";
			case COUNT_DESC -> "gui.dekubs_storage.sort.count_desc";
			case COUNT_ASC -> "gui.dekubs_storage.sort.count_asc";
		};
	}
}
