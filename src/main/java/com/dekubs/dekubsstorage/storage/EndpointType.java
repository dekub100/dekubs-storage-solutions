package com.dekubs.dekubsstorage.storage;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public enum EndpointType {
	STORAGE_HUB,
	WIRELESS_ACCESS_POINT;

	public static final StreamCodec<ByteBuf, EndpointType> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(
		EndpointType::fromId,
		EndpointType::id
	);

	public int id() {
		return this.ordinal();
	}

	public static EndpointType fromId(int id) {
		EndpointType[] values = values();
		if (id < 0 || id >= values.length) {
			return STORAGE_HUB;
		}
		return values[id];
	}
}
