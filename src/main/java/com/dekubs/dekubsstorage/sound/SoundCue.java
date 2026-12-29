package com.dekubs.dekubsstorage.sound;

import io.netty.buffer.ByteBuf;
import java.util.function.IntFunction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;

public enum SoundCue {
	DISK_INSTALL(0),
	DISK_REMOVE(1);

	private static final IntFunction<SoundCue> BY_ID = ByIdMap.continuous(
		SoundCue::id,
		values(),
		ByIdMap.OutOfBoundsStrategy.ZERO
	);
	public static final StreamCodec<ByteBuf, SoundCue> STREAM_CODEC = ByteBufCodecs.idMapper(BY_ID, SoundCue::id);

	private final int id;

	SoundCue(int id) {
		this.id = id;
	}

	public int id() {
		return this.id;
	}
}
