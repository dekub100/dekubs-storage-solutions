package com.dekubs.dekubsstorage.storage;

import com.dekubs.dekubsstorage.DekubsStorage;
import com.dekubs.dekubsstorage.registry.ModComponents;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

public final class DiskStore extends SavedData {
	public enum InstallResult {
		SUCCESS,
		INVALID_DISK,
		ALREADY_INSTALLED
	}

	private record DiskEntry(UUID id, DiskRecord record) {
		static final Codec<DiskEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			UUIDUtil.CODEC.fieldOf("id").forGetter(DiskEntry::id),
			DiskRecord.CODEC.fieldOf("record").forGetter(DiskEntry::record)
		).apply(instance, DiskEntry::new));
	}

	private record NetworkEntry(UUID id, List<UUID> disks) {
		static final Codec<NetworkEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			UUIDUtil.CODEC.fieldOf("id").forGetter(NetworkEntry::id),
			UUIDUtil.CODEC.listOf().optionalFieldOf("disks", List.of()).forGetter(NetworkEntry::disks)
		).apply(instance, NetworkEntry::new));
	}

	private record StoreData(List<DiskEntry> disks, List<NetworkEntry> networks) {
		static final Codec<StoreData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			DiskEntry.CODEC.listOf().optionalFieldOf("disks", List.of()).forGetter(StoreData::disks),
			NetworkEntry.CODEC.listOf().optionalFieldOf("networks", List.of()).forGetter(StoreData::networks)
		).apply(instance, StoreData::new));
	}

	public static final Codec<DiskStore> CODEC = StoreData.CODEC.xmap(DiskStore::new, DiskStore::toData);

	public static final SavedDataType<DiskStore> TYPE = new SavedDataType<>(
		DekubsStorage.id("disks"),
		DiskStore::new,
		CODEC,
		DataFixTypes.SAVED_DATA_STOPWATCHES
	);

	private final LinkedHashMap<UUID, DiskRecord> records = new LinkedHashMap<>();
	private final LinkedHashMap<UUID, LinkedHashSet<UUID>> installedByNetwork = new LinkedHashMap<>();
	private final HashMap<UUID, UUID> networkByDisk = new HashMap<>();

	public DiskStore() {
	}

	private DiskStore(StoreData data) {
		for (DiskEntry entry : data.disks()) {
			if (entry == null || entry.id() == null || entry.record() == null) {
				continue;
			}
			this.records.putIfAbsent(entry.id(), entry.record());
		}
		for (NetworkEntry entry : data.networks()) {
			if (entry == null || entry.id() == null) {
				continue;
			}
			for (UUID diskId : entry.disks()) {
				if (diskId == null || !this.records.containsKey(diskId)) {
					continue;
				}
				if (this.networkByDisk.containsKey(diskId)) {
					continue;
				}
				this.networkByDisk.put(diskId, entry.id());
				this.installedByNetwork.computeIfAbsent(entry.id(), key -> new LinkedHashSet<>()).add(diskId);
			}
		}
	}

	private StoreData toData() {
		List<DiskEntry> diskEntries = new ArrayList<>(this.records.size());
		for (Map.Entry<UUID, DiskRecord> entry : this.records.entrySet()) {
			diskEntries.add(new DiskEntry(entry.getKey(), entry.getValue()));
		}
		List<NetworkEntry> networkEntries = new ArrayList<>(this.installedByNetwork.size());
		for (Map.Entry<UUID, LinkedHashSet<UUID>> entry : this.installedByNetwork.entrySet()) {
			if (entry.getValue().isEmpty()) {
				continue;
			}
			networkEntries.add(new NetworkEntry(entry.getKey(), List.copyOf(entry.getValue())));
		}
		return new StoreData(diskEntries, networkEntries);
	}

	public static DiskStore get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	public static DiskStore get(ServerLevel level) {
		return get(level.getServer());
	}

	public @Nullable DiskRecord getRecord(UUID diskId) {
		return this.records.get(diskId);
	}

	public @Nullable UUID getInstalledNetwork(UUID diskId) {
		return this.networkByDisk.get(diskId);
	}

	public boolean isInstalled(UUID diskId) {
		return this.networkByDisk.containsKey(diskId);
	}

	public Set<UUID> getInstalledDisks(UUID networkId) {
		Set<UUID> disks = this.installedByNetwork.get(networkId);
		return disks == null ? Set.of() : Collections.unmodifiableSet(new LinkedHashSet<>(disks));
	}

	public int recordCount() {
		return this.records.size();
	}

	public int networkCount() {
		return this.installedByNetwork.size();
	}

	public SortedMap<UUID, DiskRecord> getUninstalledRecords() {
		TreeMap<UUID, DiskRecord> result = new TreeMap<>();
		for (Map.Entry<UUID, DiskRecord> entry : this.records.entrySet()) {
			if (!this.networkByDisk.containsKey(entry.getKey())) {
				result.put(entry.getKey(), entry.getValue());
			}
		}
		return Collections.unmodifiableSortedMap(result);
	}

	public boolean deleteUninstalledRecord(UUID diskId) {
		if (diskId == null || this.networkByDisk.containsKey(diskId)) {
			return false;
		}
		boolean removed = this.records.remove(diskId) != null;
		if (removed) {
			this.setDirty();
		}
		return removed;
	}

	public boolean raiseCapacityForCraft(UUID diskId, int capacity) {
		if (diskId == null || capacity <= 0) {
			return false;
		}
		DiskRecord record = this.records.get(diskId);
		if (record == null || record.capacity() >= capacity) {
			return false;
		}
		this.records.put(diskId, record.withCapacity(capacity));
		this.setDirty();
		return true;
	}

	public InstallResult installDisk(UUID networkId, ItemStack diskStack) {
		if (networkId == null || !DiskTiers.isDiskItem(diskStack)) {
			return InstallResult.INVALID_DISK;
		}
		DiskTier tier = DiskTiers.forItem(diskStack);
		if (tier == null) {
			return InstallResult.INVALID_DISK;
		}
		UUID diskId = diskStack.get(ModComponents.DISK_ID);
		if (diskId == null) {
			diskId = UUID.randomUUID();
			diskStack.set(ModComponents.DISK_ID, diskId);
		}
		if (this.networkByDisk.containsKey(diskId)) {
			return InstallResult.ALREADY_INSTALLED;
		}
		this.records.computeIfAbsent(diskId, id -> new DiskRecord(tier.capacity()));
		this.networkByDisk.put(diskId, networkId);
		this.installedByNetwork.computeIfAbsent(networkId, id -> new LinkedHashSet<>()).add(diskId);
		this.refreshSummary(diskStack);
		this.setDirty();
		return InstallResult.SUCCESS;
	}

	public void removeDisk(UUID networkId, UUID diskId) {
		if (networkId == null || diskId == null) {
			return;
		}
		UUID mappedNetwork = this.networkByDisk.get(diskId);
		if (mappedNetwork == null || !mappedNetwork.equals(networkId)) {
			return;
		}
		this.networkByDisk.remove(diskId);
		LinkedHashSet<UUID> disks = this.installedByNetwork.get(networkId);
		if (disks != null) {
			disks.remove(diskId);
			if (disks.isEmpty()) {
				this.installedByNetwork.remove(networkId);
			}
		}
		DiskRecord record = this.records.get(diskId);
		if (record != null && record.isEmpty()) {
			this.records.remove(diskId);
		}
		this.setDirty();
	}

	public void removeNetwork(UUID networkId) {
		if (networkId == null) {
			return;
		}
		LinkedHashSet<UUID> disks = this.installedByNetwork.remove(networkId);
		if (disks == null || disks.isEmpty()) {
			return;
		}
		for (UUID diskId : disks) {
			if (networkId.equals(this.networkByDisk.get(diskId))) {
				this.networkByDisk.remove(diskId);
			}
			DiskRecord record = this.records.get(diskId);
			if (record != null && record.isEmpty()) {
				this.records.remove(diskId);
			}
		}
		this.setDirty();
	}

	public void refreshSummary(ItemStack diskStack) {
		DiskTier tier = DiskTiers.forItem(diskStack);
		if (tier == null) {
			return;
		}
		UUID diskId = diskStack.get(ModComponents.DISK_ID);
		DiskRecord record = diskId == null ? null : this.records.get(diskId);
		int capacity = record == null ? tier.capacity() : record.capacity();
		int stored = record == null ? 0 : record.storedCount();
		diskStack.set(ModComponents.DISK_SUMMARY, new DiskSummary(capacity, stored));
	}

	public int deposit(UUID networkId, List<ItemStack> installedDisks, ItemStack keyStack, int amount) {
		if (networkId == null || installedDisks == null || keyStack.isEmpty() || amount <= 0) {
			return 0;
		}
		int remaining = amount;
		int accepted = 0;
		for (ItemStack diskStack : installedDisks) {
			if (remaining <= 0) {
				break;
			}
			DiskRecord record = this.recordForDisk(networkId, diskStack);
			if (record == null) {
				continue;
			}
			int fit = Math.min(remaining, record.remainingCapacity());
			if (fit <= 0) {
				continue;
			}
			int added = record.deposit(keyStack, fit);
			if (added > 0) {
				accepted += added;
				remaining -= added;
				this.refreshSummary(diskStack);
			}
		}
		if (accepted > 0) {
			this.setDirty();
		}
		return accepted;
	}

	public int take(UUID networkId, List<ItemStack> installedDisks, ItemStack keyStack, int amount) {
		if (networkId == null || installedDisks == null || keyStack.isEmpty() || amount <= 0) {
			return 0;
		}
		int remaining = amount;
		int taken = 0;
		for (ItemStack diskStack : installedDisks) {
			if (remaining <= 0) {
				break;
			}
			DiskRecord record = this.recordForDisk(networkId, diskStack);
			if (record == null) {
				continue;
			}
			int removed = record.take(keyStack, remaining);
			if (removed > 0) {
				taken += removed;
				remaining -= removed;
				this.refreshSummary(diskStack);
			}
		}
		if (taken > 0) {
			this.setDirty();
		}
		return taken;
	}

	public List<AggregatedEntry> aggregate(UUID networkId, List<ItemStack> installedDisks) {
		if (networkId == null || installedDisks == null) {
			return List.of();
		}
		LinkedHashMap<ItemKey, Long> totals = new LinkedHashMap<>();
		for (ItemStack diskStack : installedDisks) {
			DiskRecord record = this.recordForDisk(networkId, diskStack);
			if (record == null) {
				continue;
			}
			for (StoredItem item : record.items()) {
				ItemKey key = ItemKey.of(item.key());
				totals.merge(key, (long) item.count(), Long::sum);
			}
		}
		List<AggregatedEntry> result = new ArrayList<>(totals.size());
		for (Map.Entry<ItemKey, Long> entry : totals.entrySet()) {
			result.add(new AggregatedEntry(entry.getKey().stack(), entry.getValue()));
		}
		return result;
	}

	public NetworkSummary summary(UUID networkId, List<ItemStack> installedDisks) {
		if (networkId == null || installedDisks == null) {
			return new NetworkSummary(0, 0);
		}
		long capacity = 0;
		long stored = 0;
		for (ItemStack diskStack : installedDisks) {
			DiskRecord record = this.recordForDisk(networkId, diskStack);
			if (record == null) {
				continue;
			}
			capacity += record.capacity();
			stored += record.storedCount();
		}
		return new NetworkSummary(capacity, stored);
	}

	private @Nullable DiskRecord recordForDisk(UUID networkId, ItemStack diskStack) {
		if (!DiskTiers.isDiskItem(diskStack)) {
			return null;
		}
		UUID diskId = diskStack.get(ModComponents.DISK_ID);
		if (diskId == null) {
			return null;
		}
		if (!networkId.equals(this.networkByDisk.get(diskId))) {
			return null;
		}
		return this.records.get(diskId);
	}
}
