package com.dekubs.dekubsstorage.sound;

import com.dekubs.dekubsstorage.network.PlaySoundCuePayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

public final class SoundFeedback {
	private SoundFeedback() {
	}

	public static void play(ServerPlayer player, SoundCue cue) {
		if (player.connection == null) {
			return;
		}
		ServerPlayNetworking.send(player, new PlaySoundCuePayload(cue));
	}
}
