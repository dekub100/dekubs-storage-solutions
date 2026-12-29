package com.dekubs.dekubsstorage.client.sound;

import com.dekubs.dekubsstorage.config.ClientConfig;
import com.dekubs.dekubsstorage.sound.SoundCue;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

public final class SoundCuePlayer {
	private static final long THROTTLE_NANOS = 150_000_000L;
	private static final Map<SoundCue, Long> LAST_PLAYED = new EnumMap<>(SoundCue.class);

	private SoundCuePlayer() {
	}

	public static void play(Minecraft client, SoundCue cue) {
		if (cue == null || !ClientConfig.get().soundsEnabled()) {
			return;
		}
		long now = System.nanoTime();
		Long last = LAST_PLAYED.get(cue);
		if (last != null && now - last < THROTTLE_NANOS) {
			return;
		}
		LAST_PLAYED.put(cue, now);
		SoundEvent sound;
		float pitch;
		float volume;
		switch (cue) {
			case DISK_INSTALL -> {
				sound = SoundEvents.ITEM_FRAME_ADD_ITEM;
				pitch = 1.1F;
				volume = 0.3F;
			}
			case DISK_REMOVE -> {
				sound = SoundEvents.ITEM_FRAME_REMOVE_ITEM;
				pitch = 0.9F;
				volume = 0.3F;
			}
			default -> {
				return;
			}
		}
		client.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
	}
}
