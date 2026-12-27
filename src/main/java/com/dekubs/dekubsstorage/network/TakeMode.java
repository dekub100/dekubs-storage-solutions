package com.dekubs.dekubsstorage.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public enum TakeMode {
	CURSOR,
	QUICK_MOVE;

	public static final StreamCodec<ByteBuf, TakeMode> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(
		TakeMode::fromId,
		TakeMode::id
	);

	public int id() {
		return this.ordinal();
	}

	public static TakeMode fromId(int id) {
		TakeMode[] values = values();
		if (id < 0 || id >= values.length) {
			return TakeMode.CURSOR;
		}
		return values[id];
	}
}
