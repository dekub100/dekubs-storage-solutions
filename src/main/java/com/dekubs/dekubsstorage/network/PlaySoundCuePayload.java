package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import com.dekubs.dekubsstorage.sound.SoundCue;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record PlaySoundCuePayload(SoundCue cue) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<PlaySoundCuePayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("play_sound_cue")
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, PlaySoundCuePayload> STREAM_CODEC = StreamCodec.composite(
		SoundCue.STREAM_CODEC,
		PlaySoundCuePayload::cue,
		PlaySoundCuePayload::new
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
