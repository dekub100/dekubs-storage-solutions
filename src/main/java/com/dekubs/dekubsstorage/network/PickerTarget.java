package com.dekubs.dekubsstorage.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public enum PickerTarget {
	HUB,
	TERMINAL,
	WAP;

	public static final StreamCodec<ByteBuf, PickerTarget> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(
		PickerTarget::fromId,
		PickerTarget::id
	);

	public int id() {
		return this.ordinal();
	}

	public static PickerTarget fromId(int id) {
		PickerTarget[] values = values();
		if (id < 0 || id >= values.length) {
			return HUB;
		}
		return values[id];
	}
}
