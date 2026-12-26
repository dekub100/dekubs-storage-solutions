package com.dekubs.dekubsstorage.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.item.ItemStack;

public record StoredItem(ItemStack key, int count) {
	public static final Codec<StoredItem> CODEC = RecordCodecBuilder.<StoredItem>create(instance -> instance.group(
		ItemStack.CODEC.fieldOf("item").forGetter(StoredItem::key),
		Codec.intRange(1, Integer.MAX_VALUE).fieldOf("count").forGetter(StoredItem::count)
	).apply(instance, StoredItem::new)).validate(item -> item.key().isEmpty()
		? DataResult.error(() -> "Stored item key must not be empty")
		: DataResult.success(item));

	public StoredItem {
		key = key == null ? ItemStack.EMPTY : key.copyWithCount(1);
	}

	public boolean isValid() {
		return !this.key.isEmpty() && this.count > 0;
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof StoredItem item
			&& this.count == item.count
			&& ItemStack.isSameItemSameComponents(this.key, item.key);
	}

	@Override
	public int hashCode() {
		return 31 * ItemStack.hashItemAndComponents(this.key) + this.count;
	}
}
