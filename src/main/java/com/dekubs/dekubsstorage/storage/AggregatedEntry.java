package com.dekubs.dekubsstorage.storage;

import net.minecraft.world.item.ItemStack;

public record AggregatedEntry(ItemStack key, long count) {
	public AggregatedEntry {
		key = key.copyWithCount(1);
	}
}
