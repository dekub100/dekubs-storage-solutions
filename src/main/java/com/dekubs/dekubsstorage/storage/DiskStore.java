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
		ALREADY_INSTALLED,
		SLOT_OCCUPIED,
		SLOT_EMPTY,
		INVALID_SLOT,
		NETWORK_MISSING
	}

	public record SwapResult(InstallResult result, @Nullable ItemStack removedDisk) {
		public boolean isSuccess() {
			return this.result == InstallResult.SUCCESS;
		}

		static SwapResult failure(InstallResult result) {
			return new SwapResult(result, null);
		}
	}

	private record DiskEntry(UUID id, DiskRecord record) {
		static final Codec<DiskEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			UUIDUtil.CODEC.fieldOf("id").forGetter(DiskEntry::id),
			DiskRecord.CODEC.fieldOf("record").forGetter(DiskEntry::record)
		).apply(instance, DiskEntry::new));
	}

	private record StoreData(List<DiskEntry> disks, List<NetworkRecord> networks) {
		static final Codec<StoreData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			DiskEntry.CODEC.listOf().optionalFieldOf("disks", List.of()).forGetter(StoreData::disks),
			NetworkRecord.CODEC.listOf().optionalFieldOf("networks", List.of()).forGetter(StoreData::networks)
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
	private final LinkedHashMap<UUID, NetworkRecord> networks = new LinkedHashMap<>();
	private final HashMap<UUID, UUID> networkByDisk = new HashMap<>();
	private final transient LinkedHashSet<UUID> pendingChangedNetworks = new LinkedHashSet<>();

	public DiskStore() {
	}

	private DiskStore(StoreData data) {
		for (DiskEntry entry : data.disks()) {
			if (entry == null || entry.id() == null || entry.record() == null) {
				continue;
			}
			this.records.putIfAbsent(entry.id(), entry.record());
		}
		for (NetworkRecord decoded : data.networks()) {
			if (decoded == null || decoded.id() == null || this.networks.containsKey(decoded.id())) {
				continue;
			}
			NetworkRecord network = new NetworkRecord(decoded.id(), decoded.owner(), decoded.name(), decoded.access());
			for (Map.Entry<Integer, ItemStack> slotEntry : decoded.mutableDisks().entrySet()) {
				int slot = slotEntry.getKey();
				ItemStack stored = slotEntry.getValue();
				if (slot < 0 || stored == null || stored.isEmpty()) {
					continue;
				}
				ItemStack disk = stored.copyWithCount(1);
				DiskTier tier = DiskTiers.forItem(disk);
				if (tier == null) {
					continue;
				}
				UUID diskId = disk.get(ModComponents.DISK_ID);
				if (diskId == null) {
					diskId = UUID.randomUUID();
					disk.set(ModComponents.DISK_ID, diskId);
				}
				if (this.networkByDisk.containsKey(diskId)) {
					continue;
				}
				this.records.computeIfAbsent(diskId, id -> new DiskRecord(tier.capacity()));
				this.networkByDisk.put(diskId, network.id());
				this.refreshSummary(disk);
				network.putDisk(slot, disk);
			}
			this.networks.put(network.id(), network);
		}
	}

	private StoreData toData() {
		List<DiskEntry> diskEntries = new ArrayList<>(this.records.size());
		for (Map.Entry<UUID, DiskRecord> entry : this.records.entrySet()) {
			diskEntries.add(new DiskEntry(entry.getKey(), entry.getValue()));
		}
		return new StoreData(diskEntries, List.copyOf(this.networks.values()));
	}

	public static DiskStore get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	public static DiskStore get(ServerLevel level) {
		return get(level.getServer());
	}

	public @Nullable DiskRecord getRecord(UUID diskId) {
		return diskId == null ? null : this.records.get(diskId);
	}

	public @Nullable UUID getInstalledNetwork(UUID diskId) {
		return diskId == null ? null : this.networkByDisk.get(diskId);
	}

	public boolean isInstalled(UUID diskId) {
		return diskId != null && this.networkByDisk.containsKey(diskId);
	}

	public int recordCount() {
		return this.records.size();
	}

	public int networkCount() {
		return this.networks.size();
	}

	public @Nullable NetworkRecord getNetwork(UUID networkId) {
		return networkId == null ? null : this.networks.get(networkId);
	}

	public SortedMap<UUID, NetworkRecord> getNetworks() {
		return Collections.unmodifiableSortedMap(new TreeMap<>(this.networks));
	}

	public NetworkRecord getOrCreateNetwork(UUID networkId, @Nullable UUID owner) {
		NetworkRecord existing = this.networks.get(networkId);
		if (existing != null) {
			return existing;
		}
		NetworkRecord created = new NetworkRecord(networkId, owner);
		this.networks.put(networkId, created);
		this.setDirty();
		return created;
	}

	public boolean isOwnedBy(UUID networkId, @Nullable UUID playerId) {
		NetworkRecord network = this.getNetwork(networkId);
		return network != null && network.isOwnedBy(playerId);
	}

	public boolean canAccess(UUID networkId, @Nullable UUID playerId) {
		NetworkRecord network = this.getNetwork(networkId);
		return network != null && network.hasFullAccess(playerId);
	}

	private void markNetworkChanged(@Nullable UUID networkId) {
		if (networkId != null) {
			this.pendingChangedNetworks.add(networkId);
		}
	}

	public Set<UUID> drainChangedNetworks() {
		if (this.pendingChangedNetworks.isEmpty()) {
			return Set.of();
		}
		Set<UUID> drained = new LinkedHashSet<>(this.pendingChangedNetworks);
		this.pendingChangedNetworks.clear();
		return drained;
	}

	public void requeueChangedNetwork(@Nullable UUID networkId) {
		this.markNetworkChanged(networkId);
	}

	public boolean renameNetwork(UUID networkId, @Nullable String name) {
		NetworkRecord network = this.getNetwork(networkId);
		if (network == null) {
			return false;
		}
		if (network.rename(name)) {
			this.setDirty();
		}
		return true;
	}

	public boolean grantNetworkAccess(UUID networkId, UUID playerId, NetworkRole role) {
		NetworkRecord network = this.getNetwork(networkId);
		if (network == null || !network.grantAccess(playerId, role)) {
			return false;
		}
		this.setDirty();
		return true;
	}

	public boolean revokeNetworkAccess(UUID networkId, UUID playerId) {
		NetworkRecord network = this.getNetwork(networkId);
		if (network == null || !network.revokeAccess(playerId)) {
			return false;
		}
		this.setDirty();
		return true;
	}

	public List<ItemStack> installedDisks(UUID networkId) {
		NetworkRecord network = this.getNetwork(networkId);
		return network == null ? List.of() : network.installedDisks();
	}

	public SortedMap<Integer, ItemStack> installedDiskSlots(UUID networkId) {
		NetworkRecord network = this.getNetwork(networkId);
		return network == null ? Collections.emptySortedMap() : network.installedDiskSlots();
	}

	public @Nullable ItemStack installedDiskAt(UUID networkId, int slot) {
		NetworkRecord network = this.getNetwork(networkId);
		if (network == null) {
			return null;
		}
		ItemStack disk = network.mutableDisks().get(slot);
		return disk == null ? null : disk.copyWithCount(1);
	}

	public int highestInstalledSlot(UUID networkId) {
		NetworkRecord network = this.getNetwork(networkId);
		if (network == null || network.mutableDisks().isEmpty()) {
			return -1;
		}
		return network.mutableDisks().lastKey();
	}

	public int firstFreeSlot(UUID networkId) {
		NetworkRecord network = this.getNetwork(networkId);
		if (network == null) {
			return 0;
		}
		int slot = 0;
		while (network.mutableDisks().containsKey(slot)) {
			slot++;
		}
		return slot;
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
		this.markNetworkChanged(this.networkByDisk.get(diskId));
		this.setDirty();
		return true;
	}

	public InstallResult installDisk(UUID networkId, int slot, ItemStack diskStack) {
		if (networkId == null) {
			return InstallResult.NETWORK_MISSING;
		}
		NetworkRecord network = this.networks.get(networkId);
		if (network == null) {
			return InstallResult.NETWORK_MISSING;
		}
		if (slot < 0) {
			return InstallResult.INVALID_SLOT;
		}
		if (diskStack == null || !DiskTiers.isDiskItem(diskStack)) {
			return InstallResult.INVALID_DISK;
		}
		DiskTier tier = DiskTiers.forItem(diskStack);
		if (tier == null) {
			return InstallResult.INVALID_DISK;
		}
		if (network.mutableDisks().containsKey(slot)) {
			return InstallResult.SLOT_OCCUPIED;
		}
		UUID diskId = diskStack.get(ModComponents.DISK_ID);
		if (diskId != null && this.networkByDisk.containsKey(diskId)) {
			return InstallResult.ALREADY_INSTALLED;
		}
		if (diskId == null) {
			diskId = UUID.randomUUID();
		}
		this.records.computeIfAbsent(diskId, id -> new DiskRecord(tier.capacity()));
		diskStack.set(ModComponents.DISK_ID, diskId);
		this.refreshSummary(diskStack);
		this.networkByDisk.put(diskId, networkId);
		network.putDisk(slot, diskStack);
		this.markNetworkChanged(networkId);
		this.setDirty();
		return InstallResult.SUCCESS;
	}

	public SwapResult swapDisk(UUID networkId, int slot, ItemStack newDiskStack) {
		if (networkId == null) {
			return SwapResult.failure(InstallResult.NETWORK_MISSING);
		}
		NetworkRecord network = this.networks.get(networkId);
		if (network == null) {
			return SwapResult.failure(InstallResult.NETWORK_MISSING);
		}
		if (slot < 0) {
			return SwapResult.failure(InstallResult.INVALID_SLOT);
		}
		if (!network.mutableDisks().containsKey(slot)) {
			return SwapResult.failure(InstallResult.SLOT_EMPTY);
		}
		if (newDiskStack == null || !DiskTiers.isDiskItem(newDiskStack)) {
			return SwapResult.failure(InstallResult.INVALID_DISK);
		}
		DiskTier tier = DiskTiers.forItem(newDiskStack);
		if (tier == null) {
			return SwapResult.failure(InstallResult.INVALID_DISK);
		}
		UUID newDiskId = newDiskStack.get(ModComponents.DISK_ID);
		if (newDiskId != null && this.networkByDisk.containsKey(newDiskId)) {
			return SwapResult.failure(InstallResult.ALREADY_INSTALLED);
		}

		ItemStack oldStored = network.removeDiskAt(slot);
		ItemStack oldDisk = oldStored == null ? ItemStack.EMPTY : oldStored.copyWithCount(1);
		if (!oldDisk.isEmpty()) {
			UUID oldDiskId = oldDisk.get(ModComponents.DISK_ID);
			if (oldDiskId != null) {
				if (networkId.equals(this.networkByDisk.get(oldDiskId))) {
					this.networkByDisk.remove(oldDiskId);
				}
				DiskRecord oldRecord = this.records.get(oldDiskId);
				if (oldRecord != null && oldRecord.isEmpty()) {
					this.records.remove(oldDiskId);
				}
			}
		}

		if (newDiskId == null) {
			newDiskId = UUID.randomUUID();
		}
		this.records.computeIfAbsent(newDiskId, id -> new DiskRecord(tier.capacity()));
		newDiskStack.set(ModComponents.DISK_ID, newDiskId);
		this.refreshSummary(newDiskStack);
		this.networkByDisk.put(newDiskId, networkId);
		network.putDisk(slot, newDiskStack);
		if (!oldDisk.isEmpty()) {
			this.refreshSummary(oldDisk);
		}
		this.markNetworkChanged(networkId);
		this.setDirty();
		return new SwapResult(InstallResult.SUCCESS, oldDisk.isEmpty() ? null : oldDisk);
	}

	public @Nullable ItemStack removeDisk(UUID networkId, int slot) {
		if (networkId == null || slot < 0) {
			return null;
		}
		NetworkRecord network = this.networks.get(networkId);
		if (network == null) {
			return null;
		}
		return this.removeDiskFromNetwork(network, slot);
	}

	public @Nullable ItemStack removeDisk(UUID networkId, UUID diskId) {
		if (networkId == null || diskId == null) {
			return null;
		}
		NetworkRecord network = this.networks.get(networkId);
		if (network == null) {
			return null;
		}
		Integer foundSlot = null;
		for (Map.Entry<Integer, ItemStack> entry : network.mutableDisks().entrySet()) {
			ItemStack disk = entry.getValue();
			if (disk != null && diskId.equals(disk.get(ModComponents.DISK_ID))) {
				foundSlot = entry.getKey();
				break;
			}
		}
		return foundSlot == null ? null : this.removeDiskFromNetwork(network, foundSlot);
	}

	public @Nullable ItemStack removeHighestDisk(UUID networkId) {
		if (networkId == null) {
			return null;
		}
		NetworkRecord network = this.networks.get(networkId);
		if (network == null || network.mutableDisks().isEmpty()) {
			return null;
		}
		return this.removeDiskFromNetwork(network, network.mutableDisks().lastKey());
	}

	public List<ItemStack> removeNetwork(UUID networkId) {
		if (networkId == null) {
			return List.of();
		}
		NetworkRecord network = this.networks.remove(networkId);
		if (network == null) {
			return List.of();
		}
		this.markNetworkChanged(networkId);
		if (network.mutableDisks().isEmpty()) {
			this.setDirty();
			return List.of();
		}
		List<ItemStack> dropped = new ArrayList<>(network.mutableDisks().size());
		for (ItemStack stored : network.mutableDisks().values()) {
			if (stored == null || stored.isEmpty()) {
				continue;
			}
			ItemStack disk = stored.copyWithCount(1);
			UUID diskId = disk.get(ModComponents.DISK_ID);
			if (diskId != null) {
				if (networkId.equals(this.networkByDisk.get(diskId))) {
					this.networkByDisk.remove(diskId);
				}
				DiskRecord record = this.records.get(diskId);
				if (record != null && record.isEmpty()) {
					this.records.remove(diskId);
				}
			}
			this.refreshSummary(disk);
			dropped.add(disk);
		}
		this.setDirty();
		return List.copyOf(dropped);
	}

	private @Nullable ItemStack removeDiskFromNetwork(NetworkRecord network, int slot) {
		ItemStack stored = network.removeDiskAt(slot);
		if (stored == null) {
			return null;
		}
		ItemStack removed = stored.copyWithCount(1);
		UUID diskId = removed.get(ModComponents.DISK_ID);
		if (diskId != null) {
			if (network.id().equals(this.networkByDisk.get(diskId))) {
				this.networkByDisk.remove(diskId);
			}
			DiskRecord record = this.records.get(diskId);
			if (record != null && record.isEmpty()) {
				this.records.remove(diskId);
			}
		}
		this.refreshSummary(removed);
		this.markNetworkChanged(network.id());
		this.setDirty();
		return removed;
	}

	public void refreshSummary(ItemStack diskStack) {
		if (diskStack == null) {
			return;
		}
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

	public int deposit(UUID networkId, ItemStack keyStack, int amount) {
		if (networkId == null || keyStack == null || keyStack.isEmpty() || amount <= 0) {
			return 0;
		}
		NetworkRecord network = this.networks.get(networkId);
		if (network == null) {
			return 0;
		}
		int remaining = amount;
		int accepted = 0;
		for (ItemStack diskStack : network.mutableDisks().values()) {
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
			this.markNetworkChanged(networkId);
			this.setDirty();
		}
		return accepted;
	}

	public int take(UUID networkId, ItemStack keyStack, int amount) {
		if (networkId == null || keyStack == null || keyStack.isEmpty() || amount <= 0) {
			return 0;
		}
		NetworkRecord network = this.networks.get(networkId);
		if (network == null) {
			return 0;
		}
		int remaining = amount;
		int taken = 0;
		for (ItemStack diskStack : network.mutableDisks().values()) {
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
			this.markNetworkChanged(networkId);
			this.setDirty();
		}
		return taken;
	}

	public List<AggregatedEntry> aggregate(UUID networkId) {
		if (networkId == null) {
			return List.of();
		}
		NetworkRecord network = this.networks.get(networkId);
		if (network == null) {
			return List.of();
		}
		LinkedHashMap<ItemKey, Long> totals = new LinkedHashMap<>();
		for (ItemStack diskStack : network.mutableDisks().values()) {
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

	public NetworkSummary summary(UUID networkId) {
		if (networkId == null) {
			return new NetworkSummary(0, 0);
		}
		NetworkRecord network = this.networks.get(networkId);
		if (network == null) {
			return new NetworkSummary(0, 0);
		}
		long capacity = 0;
		long stored = 0;
		for (ItemStack diskStack : network.mutableDisks().values()) {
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
		if (diskStack == null || !DiskTiers.isDiskItem(diskStack)) {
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
