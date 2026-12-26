package com.dekubs.dekubsstorage.storage;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

public final class DiskTiers {
	private static final Map<Item, DiskTier> BY_ITEM = new LinkedHashMap<>();
	private static final Map<String, DiskTier> BY_ID = new LinkedHashMap<>();
	private static final List<DiskTier> ALL = new ArrayList<>();

	private DiskTiers() {
	}

	public static DiskTier register(String id, int capacity, Item item) {
		if (BY_ID.containsKey(id)) {
			throw new IllegalStateException("Duplicate disk tier id: " + id);
		}
		if (BY_ITEM.containsKey(item)) {
			throw new IllegalStateException("Item is already registered as a disk tier: " + item);
		}
		DiskTier tier = new DiskTier(id, capacity, item);
		BY_ID.put(id, tier);
		BY_ITEM.put(item, tier);
		ALL.add(tier);
		return tier;
	}

	public static @Nullable DiskTier forItem(Item item) {
		return BY_ITEM.get(item);
	}

	public static @Nullable DiskTier forItem(ItemStack stack) {
		return stack.isEmpty() ? null : BY_ITEM.get(stack.getItem());
	}

	public static @Nullable DiskTier byId(String id) {
		return BY_ID.get(id);
	}

	public static boolean isDiskItem(ItemStack stack) {
		return !stack.isEmpty() && stack.getCount() == 1 && BY_ITEM.containsKey(stack.getItem());
	}

	public static List<DiskTier> all() {
		return Collections.unmodifiableList(ALL);
	}
}
