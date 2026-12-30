package com.dekubs.dekubsstorage.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.ItemStack;

public final class DiskRecord {
	public static final Codec<DiskRecord> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		Codec.intRange(1, Integer.MAX_VALUE).fieldOf("capacity").forGetter(DiskRecord::capacity),
		StoredItem.CODEC.listOf().optionalFieldOf("items", List.of()).forGetter(DiskRecord::items)
	).apply(instance, DiskRecord::new));

	private final int capacity;
	private final LinkedHashMap<ItemKey, Integer> items = new LinkedHashMap<>();
	private int stored;

	public DiskRecord(int capacity) {
		this(capacity, List.of());
	}

	public DiskRecord(int capacity, List<StoredItem> items) {
		if (capacity <= 0) {
			throw new IllegalArgumentException("Disk capacity must be positive");
		}
		this.capacity = capacity;
		if (items != null) {
			for (StoredItem item : items) {
				if (item == null || !item.isValid() || this.stored >= this.capacity) {
					continue;
				}
				ItemKey key = ItemKey.of(item.key());
				int room = this.capacity - this.stored;
				int accepted = Math.min(item.count(), room);
				if (accepted <= 0) {
					continue;
				}
				int merged = Math.min(Integer.MAX_VALUE, this.items.getOrDefault(key, 0) + accepted);
				this.items.put(key, merged);
				this.stored += accepted;
			}
		}
	}

	public int capacity() {
		return this.capacity;
	}

	public DiskRecord withCapacity(int newCapacity) {
		if (newCapacity <= 0) {
			throw new IllegalArgumentException("Disk capacity must be positive");
		}
		if (newCapacity < this.stored) {
			throw new IllegalArgumentException("Disk capacity cannot be below stored item count");
		}
		return new DiskRecord(newCapacity, this.items());
	}

	public List<StoredItem> items() {
		List<StoredItem> result = new ArrayList<>(this.items.size());
		for (Map.Entry<ItemKey, Integer> entry : this.items.entrySet()) {
			result.add(new StoredItem(entry.getKey().stack(), entry.getValue()));
		}
		return List.copyOf(result);
	}

	public int storedCount() {
		return this.stored;
	}

	public int typeCount() {
		return this.items.size();
	}

	public boolean isEmpty() {
		return this.items.isEmpty();
	}

	public int remainingCapacity() {
		return Math.max(0, this.capacity - this.stored);
	}

	Map<ItemKey, Integer> itemCounts() {
		return Collections.unmodifiableMap(this.items);
	}

	public int countOf(ItemStack stack) {
		if (stack == null || stack.isEmpty()) {
			return 0;
		}
		return this.countOf(ItemKey.of(stack));
	}

	int countOf(ItemKey key) {
		if (key == null) {
			return 0;
		}
		Integer count = this.items.get(key);
		return count == null ? 0 : count;
	}

	public int deposit(ItemStack stack, int amount) {
		if (stack == null || stack.isEmpty() || amount <= 0) {
			return 0;
		}
		return this.deposit(ItemKey.of(stack), amount);
	}

	int deposit(ItemKey key, int amount) {
		if (key == null || amount <= 0) {
			return 0;
		}
		int accepted = Math.min(amount, this.remainingCapacity());
		if (accepted <= 0) {
			return 0;
		}
		long merged = (long) this.items.getOrDefault(key, 0) + accepted;
		this.items.put(key, (int) Math.min(Integer.MAX_VALUE, merged));
		this.stored = (int) Math.min(Integer.MAX_VALUE, (long) this.stored + accepted);
		return accepted;
	}

	public int take(ItemStack stack, int amount) {
		if (stack == null || stack.isEmpty() || amount <= 0) {
			return 0;
		}
		return this.take(ItemKey.of(stack), amount);
	}

	int take(ItemKey key, int amount) {
		if (key == null || amount <= 0) {
			return 0;
		}
		Integer count = this.items.get(key);
		if (count == null) {
			return 0;
		}
		int removed = Math.min(amount, count);
		int left = count - removed;
		if (left <= 0) {
			this.items.remove(key);
		} else {
			this.items.put(key, left);
		}
		this.stored -= removed;
		return removed;
	}
}
