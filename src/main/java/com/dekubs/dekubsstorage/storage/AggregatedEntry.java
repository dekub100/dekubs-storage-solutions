package com.dekubs.dekubsstorage.storage;

import java.util.Locale;
import java.util.stream.Collectors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

public final class AggregatedEntry {
	private final ItemStack key;
	private final long count;
	private final String displayName;
	private final String itemId;
	private final String lowercaseDisplayName;
	private final String lowercaseItemId;
	private final String componentTieBreaker;

	public AggregatedEntry(ItemStack key, long count) {
		this.key = key.copyWithCount(1);
		this.count = count;
		this.displayName = this.key.getHoverName().getString();
		Identifier id = BuiltInRegistries.ITEM.getKey(this.key.getItem());
		this.itemId = id == null ? "" : id.toString();
		this.lowercaseDisplayName = this.displayName.toLowerCase(Locale.ROOT);
		this.lowercaseItemId = this.itemId.toLowerCase(Locale.ROOT);
		this.componentTieBreaker = this.key.getComponents()
			.stream()
			.map(Object::toString)
			.sorted()
			.collect(Collectors.joining(","));
	}

	public ItemStack key() {
		return this.key;
	}

	public long count() {
		return this.count;
	}

	public String displayName() {
		return this.displayName;
	}

	public String itemId() {
		return this.itemId;
	}

	public String lowercaseDisplayName() {
		return this.lowercaseDisplayName;
	}

	public String lowercaseItemId() {
		return this.lowercaseItemId;
	}

	public String componentTieBreaker() {
		return this.componentTieBreaker;
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof AggregatedEntry entry
			&& this.count == entry.count
			&& ItemStack.isSameItemSameComponents(this.key, entry.key);
	}

	@Override
	public int hashCode() {
		return 31 * ItemStack.hashItemAndComponents(this.key) + Long.hashCode(this.count);
	}
}
