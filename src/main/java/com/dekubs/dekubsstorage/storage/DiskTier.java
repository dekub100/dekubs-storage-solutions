package com.dekubs.dekubsstorage.storage;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;

public record DiskTier(String id, int capacity, Item item) {
	public DiskTier {
		if (id == null || id.isEmpty()) {
			throw new IllegalArgumentException("Disk tier id must not be empty");
		}
		if (capacity <= 0) {
			throw new IllegalArgumentException("Disk tier capacity must be positive");
		}
		if (item == null) {
			throw new IllegalArgumentException("Disk tier item must not be null");
		}
	}

	public Component displayName() {
		return Component.translatable(this.item.getDescriptionId());
	}
}
