package com.dekubs.dekubsstorage.storage;

import net.minecraft.world.item.ItemStack;

public final class ItemKey {
	private final ItemStack stack;

	private ItemKey(ItemStack stack) {
		this.stack = stack.copyWithCount(1);
	}

	public static ItemKey of(ItemStack stack) {
		if (stack.isEmpty()) {
			throw new IllegalArgumentException("Item key must not be empty");
		}
		return new ItemKey(stack);
	}

	public ItemStack stack() {
		return this.stack;
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof ItemKey key && ItemStack.isSameItemSameComponents(this.stack, key.stack);
	}

	@Override
	public int hashCode() {
		return ItemStack.hashItemAndComponents(this.stack);
	}
}
