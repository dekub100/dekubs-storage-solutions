package com.dekubs.dekubsstorage.storage;

import com.dekubs.dekubsstorage.DekubsStorage;
import com.dekubs.dekubsstorage.registry.ModComponents;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.TreeSet;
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
		HUB_MISSING,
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

	private record StoreData(
		List<DiskEntry> disks,
		List<NetworkRecord> networks,
		List<HubRecord> hubs,
		List<AccessPointRecord> accessPoints
	) {
		static final Codec<StoreData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			DiskEntry.CODEC.listOf().optionalFieldOf("disks", List.of()).forGetter(StoreData::disks),
			NetworkRecord.CODEC.listOf().optionalFieldOf("networks", List.of()).forGetter(StoreData::networks),
			HubRecord.CODEC.listOf().optionalFieldOf("hubs", List.of()).forGetter(StoreData::hubs),
			AccessPointRecord.CODEC.listOf()
				.optionalFieldOf("access_points", List.of())
				.forGetter(StoreData::accessPoints)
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
	private final LinkedHashMap<UUID, HubRecord> hubs = new LinkedHashMap<>();
	private final LinkedHashMap<EndpointLocation, AccessPointRecord> accessPoints = new LinkedHashMap<>();
	private final HashMap<UUID, UUID> diskToHub = new HashMap<>();
	private final TreeMap<UUID, TreeSet<UUID>> networkToHubs = new TreeMap<>();
	private final transient LinkedHashSet<UUID> pendingChangedNetworks = new LinkedHashSet<>();
	private final transient HashMap<UUID, Long> networkContentVersions = new HashMap<>();
	private final transient HashMap<UUID, List<AggregatedEntry>> aggregateCache = new HashMap<>();
	private transient long dataVersion;
	private transient long nextNetworkContentVersion;

	@Override
	public void setDirty(boolean dirty) {
		if (dirty) {
			this.dataVersion++;
		}
		super.setDirty(dirty);
	}

	public long version() {
		return this.dataVersion;
	}

	public long networkContentVersion(@Nullable UUID networkId) {
		if (networkId == null) {
			return 0L;
		}
		Long version = this.networkContentVersions.get(networkId);
		return version == null ? 0L : version;
	}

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
			this.networks.put(decoded.id(), new NetworkRecord(decoded.id(), decoded.owner()));
			if (decoded.name() != null) {
				this.networks.get(decoded.id()).rename(decoded.name());
			}
			this.networks.get(decoded.id()).setColor(decoded.color());
			for (Map.Entry<UUID, NetworkRole> accessEntry : decoded.access().entrySet()) {
				this.networks.get(decoded.id()).grantAccess(accessEntry.getKey(), accessEntry.getValue());
			}
		}
		for (HubRecord decoded : data.hubs()) {
			if (decoded == null || decoded.id() == null || this.hubs.containsKey(decoded.id())) {
				continue;
			}
			UUID boundNetwork = decoded.boundNetwork();
			if (boundNetwork != null && !this.networks.containsKey(boundNetwork)) {
				boundNetwork = null;
			}
			HubRecord hub = new HubRecord(decoded.id(), boundNetwork, decoded.location());
			for (var entry : decoded.diskEntries()) {
				int slot = entry.slot();
				ItemStack stored = entry.disk();
				if (slot < 0 || stored == null || stored.isEmpty()) {
					continue;
				}
				ItemStack disk = stored.copyWithCount(1);
				DiskTier tier = DiskTiers.forItem(disk);
				if (tier == null || hub.mutableDisks().containsKey(slot)) {
					continue;
				}
				UUID diskId = disk.get(ModComponents.DISK_ID);
				if (diskId == null) {
					diskId = UUID.randomUUID();
					disk.set(ModComponents.DISK_ID, diskId);
				}
				if (this.diskToHub.containsKey(diskId)) {
					continue;
				}
				this.records.computeIfAbsent(diskId, id -> new DiskRecord(tier.capacity()));
				this.refreshSummary(disk);
				hub.putDisk(slot, disk);
				this.diskToHub.put(diskId, hub.id());
			}
			this.hubs.put(hub.id(), hub);
		}
		for (AccessPointRecord decoded : data.accessPoints()) {
			if (decoded == null || decoded.location() == null || decoded.boundNetwork() == null) {
				continue;
			}
			if (!this.networks.containsKey(decoded.boundNetwork())) {
				continue;
			}
			this.accessPoints.putIfAbsent(decoded.location(), decoded);
		}
		this.rebuildIndices();
	}

	private void rebuildIndices() {
		this.diskToHub.clear();
		this.networkToHubs.clear();
		for (HubRecord hub : this.hubs.values()) {
			if (hub.boundNetwork() != null && this.networks.containsKey(hub.boundNetwork())) {
				this.networkToHubs.computeIfAbsent(hub.boundNetwork(), id -> new TreeSet<>()).add(hub.id());
			}
			for (ItemStack disk : hub.mutableDisks().values()) {
				UUID diskId = disk.get(ModComponents.DISK_ID);
				if (diskId != null) {
					this.diskToHub.put(diskId, hub.id());
				}
			}
		}
	}

	private StoreData toData() {
		List<DiskEntry> diskEntries = new ArrayList<>(this.records.size());
		for (Map.Entry<UUID, DiskRecord> entry : this.records.entrySet()) {
			diskEntries.add(new DiskEntry(entry.getKey(), entry.getValue()));
		}
		return new StoreData(
			diskEntries,
			List.copyOf(this.networks.values()),
			List.copyOf(this.hubs.values()),
			List.copyOf(this.accessPoints.values())
		);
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

	public @Nullable UUID getInstalledHub(UUID diskId) {
		return diskId == null ? null : this.diskToHub.get(diskId);
	}

	public @Nullable UUID getInstalledNetwork(UUID diskId) {
		UUID hubId = this.getInstalledHub(diskId);
		if (hubId == null) {
			return null;
		}
		HubRecord hub = this.hubs.get(hubId);
		return hub == null ? null : hub.boundNetwork();
	}

	public boolean isInstalled(UUID diskId) {
		return diskId != null && this.diskToHub.containsKey(diskId);
	}

	public int recordCount() {
		return this.records.size();
	}

	public int networkCount() {
		return this.networks.size();
	}

	public int hubCount() {
		return this.hubs.size();
	}

	public @Nullable NetworkRecord getNetwork(UUID networkId) {
		return networkId == null ? null : this.networks.get(networkId);
	}

	public SortedMap<UUID, NetworkRecord> getNetworks() {
		return Collections.unmodifiableSortedMap(new TreeMap<>(this.networks));
	}

	public @Nullable HubRecord getHub(UUID hubId) {
		return hubId == null ? null : this.hubs.get(hubId);
	}

	public SortedMap<UUID, HubRecord> getHubs() {
		return Collections.unmodifiableSortedMap(new TreeMap<>(this.hubs));
	}

	public List<NetworkRecord> accessibleNetworks(@Nullable UUID playerId) {
		if (playerId == null) {
			return List.of();
		}
		return this.networks.values().stream()
			.filter(network -> network.hasFullAccess(playerId))
			.sorted(Comparator
				.comparing((NetworkRecord network) -> network.displayName().getString(), String.CASE_INSENSITIVE_ORDER)
				.thenComparing(network -> network.id().toString()))
			.toList();
	}

	public HubRecord ensureHub(UUID hubId) {
		if (hubId == null) {
			throw new IllegalArgumentException("Hub id must not be null");
		}
		HubRecord existing = this.hubs.get(hubId);
		if (existing != null) {
			return existing;
		}
		HubRecord created = new HubRecord(hubId, null);
		this.hubs.put(hubId, created);
		this.setDirty();
		return created;
	}

	public boolean updateHubLocation(UUID hubId, @Nullable EndpointLocation location) {
		HubRecord hub = this.getHub(hubId);
		if (hub == null || location == null || location.equals(hub.location())) {
			return false;
		}
		hub.setLocation(location);
		this.setDirty();
		return true;
	}

	public boolean setAccessPointBinding(EndpointLocation location, UUID networkId) {
		if (location == null || networkId == null || !this.networks.containsKey(networkId)) {
			return false;
		}
		AccessPointRecord existing = this.accessPoints.get(location);
		if (existing != null && networkId.equals(existing.boundNetwork())) {
			return false;
		}
		this.accessPoints.put(location, new AccessPointRecord(location, networkId));
		this.setDirty();
		return true;
	}

	public boolean removeAccessPoint(EndpointLocation location) {
		if (location == null) {
			return false;
		}
		AccessPointRecord removed = this.accessPoints.remove(location);
		if (removed == null) {
			return false;
		}
		this.setDirty();
		return true;
	}

	public List<AccessPointRecord> accessPointsForNetwork(UUID networkId) {
		if (networkId == null || !this.networks.containsKey(networkId)) {
			return List.of();
		}
		List<AccessPointRecord> result = new ArrayList<>();
		for (AccessPointRecord record : this.accessPoints.values()) {
			if (networkId.equals(record.boundNetwork())) {
				result.add(record);
			}
		}
		return List.copyOf(result);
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

	public NetworkRecord createNetwork(UUID owner) {
		if (owner == null) {
			throw new IllegalArgumentException("A network must have an owner");
		}
		UUID networkId = UUID.randomUUID();
		NetworkRecord created = new NetworkRecord(networkId, owner);
		this.networks.put(networkId, created);
		this.setDirty();
		return created;
	}

	public boolean bindHub(UUID hubId, UUID networkId) {
		if (hubId == null || networkId == null || !this.networks.containsKey(networkId)) {
			return false;
		}
		HubRecord hub = this.ensureHub(hubId);
		UUID previous = hub.boundNetwork();
		if (networkId.equals(previous)) {
			return true;
		}
		if (previous != null) {
			this.removeHubFromNetworkIndex(previous, hubId);
		}
		hub.setBoundNetwork(networkId);
		this.networkToHubs.computeIfAbsent(networkId, id -> new TreeSet<>()).add(hubId);
		this.markNetworkContentChanged(previous);
		this.markNetworkContentChanged(networkId);
		this.setDirty();
		return true;
	}

	public boolean unbindHub(UUID hubId) {
		HubRecord hub = this.getHub(hubId);
		if (hub == null || hub.boundNetwork() == null) {
			return false;
		}
		UUID previous = hub.boundNetwork();
		this.removeHubFromNetworkIndex(previous, hubId);
		hub.setBoundNetwork(null);
		this.markNetworkContentChanged(previous);
		this.setDirty();
		return true;
	}

	public int boundHubCount(UUID networkId) {
		Set<UUID> bound = this.networkToHubs.get(networkId);
		return bound == null ? 0 : bound.size();
	}

	public List<UUID> boundHubIds(UUID networkId) {
		if (networkId == null) {
			return List.of();
		}
		Set<UUID> bound = this.networkToHubs.get(networkId);
		if (bound == null || bound.isEmpty()) {
			return List.of();
		}
		return List.copyOf(bound);
	}

	private void removeHubFromNetworkIndex(UUID networkId, UUID hubId) {
		TreeSet<UUID> bound = this.networkToHubs.get(networkId);
		if (bound != null) {
			bound.remove(hubId);
			if (bound.isEmpty()) {
				this.networkToHubs.remove(networkId);
			}
		}
	}

	public List<ItemStack> removeHub(UUID hubId) {
		HubRecord hub = hubId == null ? null : this.hubs.remove(hubId);
		if (hub == null) {
			return List.of();
		}
		UUID oldNetwork = hub.boundNetwork();
		if (oldNetwork != null) {
			this.removeHubFromNetworkIndex(oldNetwork, hubId);
			this.markNetworkContentChanged(oldNetwork);
		}
		List<ItemStack> dropped = new ArrayList<>(hub.mutableDisks().size());
		for (ItemStack stored : hub.mutableDisks().values()) {
			if (stored == null || stored.isEmpty()) {
				continue;
			}
			ItemStack disk = stored.copyWithCount(1);
			UUID diskId = disk.get(ModComponents.DISK_ID);
			if (diskId != null) {
				if (hubId.equals(this.diskToHub.get(diskId))) {
					this.diskToHub.remove(diskId);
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

	private void markNetworkContentChanged(@Nullable UUID networkId) {
		if (networkId == null) {
			return;
		}
		this.markNetworkChanged(networkId);
		this.aggregateCache.remove(networkId);
		this.networkContentVersions.put(networkId, ++this.nextNetworkContentVersion);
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

	public boolean setNetworkColor(UUID networkId, NetworkColor color) {
		NetworkRecord network = this.getNetwork(networkId);
		if (network == null) {
			return false;
		}
		if (network.setColor(color)) {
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

	public int installedDiskCount(UUID networkId) {
		if (networkId == null || !this.networks.containsKey(networkId)) {
			return 0;
		}
		int count = 0;
		for (UUID hubId : this.boundHubIds(networkId)) {
			HubRecord hub = this.hubs.get(hubId);
			if (hub == null || !networkId.equals(hub.boundNetwork())) {
				continue;
			}
			for (ItemStack disk : hub.mutableDisks().values()) {
				if (disk != null && !disk.isEmpty()) {
					count++;
				}
			}
		}
		return count;
	}

	public List<ItemStack> installedDisks(UUID networkId) {
		if (networkId == null || !this.networks.containsKey(networkId)) {
			return List.of();
		}
		List<ItemStack> result = new ArrayList<>();
		for (UUID hubId : this.boundHubIds(networkId)) {
			HubRecord hub = this.hubs.get(hubId);
			if (hub == null || !networkId.equals(hub.boundNetwork())) {
				continue;
			}
			for (ItemStack disk : hub.mutableDisks().values()) {
				if (disk != null && !disk.isEmpty()) {
					result.add(disk.copyWithCount(1));
				}
			}
		}
		return List.copyOf(result);
	}

	public List<ItemStack> hubInstalledDisks(UUID hubId) {
		HubRecord hub = this.getHub(hubId);
		return hub == null ? List.of() : hub.installedDisks();
	}

	public SortedMap<Integer, ItemStack> installedDiskSlots(UUID hubId) {
		HubRecord hub = this.getHub(hubId);
		return hub == null ? Collections.emptySortedMap() : hub.installedDiskSlots();
	}

	public @Nullable ItemStack installedDiskAt(UUID hubId, int slot) {
		HubRecord hub = this.getHub(hubId);
		if (hub == null) {
			return null;
		}
		ItemStack disk = hub.mutableDisks().get(slot);
		return disk == null ? null : disk.copyWithCount(1);
	}

	public int highestInstalledSlot(UUID hubId) {
		HubRecord hub = this.getHub(hubId);
		if (hub == null || hub.mutableDisks().isEmpty()) {
			return -1;
		}
		return hub.mutableDisks().lastKey();
	}

	public int firstFreeSlot(UUID hubId) {
		HubRecord hub = this.getHub(hubId);
		if (hub == null) {
			return 0;
		}
		int slot = 0;
		while (hub.mutableDisks().containsKey(slot)) {
			slot++;
		}
		return slot;
	}

	public SortedMap<UUID, DiskRecord> getUninstalledRecords() {
		TreeMap<UUID, DiskRecord> result = new TreeMap<>();
		for (Map.Entry<UUID, DiskRecord> entry : this.records.entrySet()) {
			if (!this.diskToHub.containsKey(entry.getKey())) {
				result.put(entry.getKey(), entry.getValue());
			}
		}
		return Collections.unmodifiableSortedMap(result);
	}

	public boolean deleteUninstalledRecord(UUID diskId) {
		if (diskId == null || this.diskToHub.containsKey(diskId)) {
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
		UUID hubId = this.diskToHub.get(diskId);
		HubRecord hub = hubId == null ? null : this.hubs.get(hubId);
		this.markNetworkContentChanged(hub == null ? null : hub.boundNetwork());
		this.setDirty();
		return true;
	}

	public InstallResult installDisk(UUID hubId, int slot, ItemStack diskStack) {
		if (hubId == null) {
			return InstallResult.HUB_MISSING;
		}
		HubRecord hub = this.hubs.get(hubId);
		if (hub == null) {
			return InstallResult.HUB_MISSING;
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
		if (hub.mutableDisks().containsKey(slot)) {
			return InstallResult.SLOT_OCCUPIED;
		}
		UUID diskId = diskStack.get(ModComponents.DISK_ID);
		if (diskId != null && this.diskToHub.containsKey(diskId)) {
			return InstallResult.ALREADY_INSTALLED;
		}
		if (diskId == null) {
			diskId = UUID.randomUUID();
		}
		this.records.computeIfAbsent(diskId, id -> new DiskRecord(tier.capacity()));
		diskStack.set(ModComponents.DISK_ID, diskId);
		this.refreshSummary(diskStack);
		this.diskToHub.put(diskId, hubId);
		hub.putDisk(slot, diskStack);
		this.markNetworkContentChanged(hub.boundNetwork());
		this.setDirty();
		return InstallResult.SUCCESS;
	}

	public SwapResult swapDisk(UUID hubId, int slot, ItemStack newDiskStack) {
		if (hubId == null) {
			return SwapResult.failure(InstallResult.HUB_MISSING);
		}
		HubRecord hub = this.hubs.get(hubId);
		if (hub == null) {
			return SwapResult.failure(InstallResult.HUB_MISSING);
		}
		if (slot < 0) {
			return SwapResult.failure(InstallResult.INVALID_SLOT);
		}
		if (!hub.mutableDisks().containsKey(slot)) {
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
		if (newDiskId != null && this.diskToHub.containsKey(newDiskId)) {
			return SwapResult.failure(InstallResult.ALREADY_INSTALLED);
		}

		ItemStack oldStored = hub.removeDiskAt(slot);
		ItemStack oldDisk = oldStored == null ? ItemStack.EMPTY : oldStored.copyWithCount(1);
		if (!oldDisk.isEmpty()) {
			UUID oldDiskId = oldDisk.get(ModComponents.DISK_ID);
			if (oldDiskId != null) {
				if (hubId.equals(this.diskToHub.get(oldDiskId))) {
					this.diskToHub.remove(oldDiskId);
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
		this.diskToHub.put(newDiskId, hubId);
		hub.putDisk(slot, newDiskStack);
		if (!oldDisk.isEmpty()) {
			this.refreshSummary(oldDisk);
		}
		this.markNetworkContentChanged(hub.boundNetwork());
		this.setDirty();
		return new SwapResult(InstallResult.SUCCESS, oldDisk.isEmpty() ? null : oldDisk);
	}

	public @Nullable ItemStack removeDisk(UUID hubId, int slot) {
		if (hubId == null || slot < 0) {
			return null;
		}
		HubRecord hub = this.hubs.get(hubId);
		if (hub == null) {
			return null;
		}
		return this.removeDiskFromHub(hub, slot);
	}

	public @Nullable ItemStack removeDisk(UUID hubId, UUID diskId) {
		if (hubId == null || diskId == null) {
			return null;
		}
		HubRecord hub = this.hubs.get(hubId);
		if (hub == null) {
			return null;
		}
		Integer foundSlot = null;
		for (Map.Entry<Integer, ItemStack> entry : hub.mutableDisks().entrySet()) {
			ItemStack disk = entry.getValue();
			if (disk != null && diskId.equals(disk.get(ModComponents.DISK_ID))) {
				foundSlot = entry.getKey();
				break;
			}
		}
		return foundSlot == null ? null : this.removeDiskFromHub(hub, foundSlot);
	}

	public @Nullable ItemStack removeHighestDisk(UUID hubId) {
		if (hubId == null) {
			return null;
		}
		HubRecord hub = this.hubs.get(hubId);
		if (hub == null || hub.mutableDisks().isEmpty()) {
			return null;
		}
		return this.removeDiskFromHub(hub, hub.mutableDisks().lastKey());
	}

	public List<UUID> removeNetwork(UUID networkId) {
		if (networkId == null) {
			return List.of();
		}
		NetworkRecord network = this.networks.remove(networkId);
		if (network == null) {
			return List.of();
		}
		this.markNetworkContentChanged(networkId);
		TreeSet<UUID> bound = this.networkToHubs.remove(networkId);
		List<UUID> unbound = new ArrayList<>();
		if (bound != null) {
			for (UUID hubId : bound) {
				HubRecord hub = this.hubs.get(hubId);
				if (hub != null && networkId.equals(hub.boundNetwork())) {
					hub.setBoundNetwork(null);
					unbound.add(hubId);
				}
			}
		}
		for (HubRecord hub : this.hubs.values()) {
			if (networkId.equals(hub.boundNetwork())) {
				hub.setBoundNetwork(null);
				unbound.add(hub.id());
			}
		}
		this.accessPoints.values().removeIf(record -> networkId.equals(record.boundNetwork()));
		Collections.sort(unbound);
		this.setDirty();
		return List.copyOf(unbound);
	}

	private @Nullable ItemStack removeDiskFromHub(HubRecord hub, int slot) {
		ItemStack stored = hub.removeDiskAt(slot);
		if (stored == null) {
			return null;
		}
		ItemStack removed = stored.copyWithCount(1);
		UUID diskId = removed.get(ModComponents.DISK_ID);
		if (diskId != null) {
			if (hub.id().equals(this.diskToHub.get(diskId))) {
				this.diskToHub.remove(diskId);
			}
			DiskRecord record = this.records.get(diskId);
			if (record != null && record.isEmpty()) {
				this.records.remove(diskId);
			}
		}
		this.refreshSummary(removed);
		this.markNetworkContentChanged(hub.boundNetwork());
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
		if (!this.networks.containsKey(networkId)) {
			return 0;
		}
		ItemKey key = ItemKey.of(keyStack);
		int remaining = amount;
		int accepted = 0;
		for (UUID hubId : this.boundHubIds(networkId)) {
			if (remaining <= 0) {
				break;
			}
			HubRecord hub = this.hubs.get(hubId);
			if (hub == null || !networkId.equals(hub.boundNetwork())) {
				continue;
			}
			for (ItemStack diskStack : hub.mutableDisks().values()) {
				if (remaining <= 0) {
					break;
				}
				DiskRecord record = this.recordForHubDisk(hub, diskStack);
				if (record == null) {
					continue;
				}
				int fit = Math.min(remaining, record.remainingCapacity());
				if (fit <= 0) {
					continue;
				}
				int added = record.deposit(key, fit);
				if (added > 0) {
					accepted += added;
					remaining -= added;
					this.refreshSummary(diskStack);
				}
			}
		}
		if (accepted > 0) {
			this.markNetworkContentChanged(networkId);
			this.setDirty();
		}
		return accepted;
	}

	public int take(UUID networkId, ItemStack keyStack, int amount) {
		if (networkId == null || keyStack == null || keyStack.isEmpty() || amount <= 0) {
			return 0;
		}
		if (!this.networks.containsKey(networkId)) {
			return 0;
		}
		ItemKey key = ItemKey.of(keyStack);
		int remaining = amount;
		int taken = 0;
		for (UUID hubId : this.boundHubIds(networkId)) {
			if (remaining <= 0) {
				break;
			}
			HubRecord hub = this.hubs.get(hubId);
			if (hub == null || !networkId.equals(hub.boundNetwork())) {
				continue;
			}
			for (ItemStack diskStack : hub.mutableDisks().values()) {
				if (remaining <= 0) {
					break;
				}
				DiskRecord record = this.recordForHubDisk(hub, diskStack);
				if (record == null) {
					continue;
				}
				int removed = record.take(key, remaining);
				if (removed > 0) {
					taken += removed;
					remaining -= removed;
					this.refreshSummary(diskStack);
				}
			}
		}
		if (taken > 0) {
			this.markNetworkContentChanged(networkId);
			this.setDirty();
		}
		return taken;
	}

	public List<AggregatedEntry> aggregate(UUID networkId) {
		if (networkId == null || !this.networks.containsKey(networkId)) {
			return List.of();
		}
		List<AggregatedEntry> cached = this.aggregateCache.get(networkId);
		if (cached != null) {
			return cached;
		}
		LinkedHashMap<ItemKey, Long> totals = new LinkedHashMap<>();
		for (UUID hubId : this.boundHubIds(networkId)) {
			HubRecord hub = this.hubs.get(hubId);
			if (hub == null || !networkId.equals(hub.boundNetwork())) {
				continue;
			}
			for (ItemStack diskStack : hub.mutableDisks().values()) {
				DiskRecord record = this.recordForHubDisk(hub, diskStack);
				if (record == null) {
					continue;
				}
				for (Map.Entry<ItemKey, Integer> item : record.itemCounts().entrySet()) {
					totals.merge(item.getKey(), (long) item.getValue(), Long::sum);
				}
			}
		}
		List<AggregatedEntry> result = new ArrayList<>(totals.size());
		for (Map.Entry<ItemKey, Long> entry : totals.entrySet()) {
			result.add(new AggregatedEntry(entry.getKey().stack(), entry.getValue()));
		}
		List<AggregatedEntry> immutable = List.copyOf(result);
		this.aggregateCache.put(networkId, immutable);
		return immutable;
	}

	public NetworkSummary summary(UUID networkId) {
		if (networkId == null || !this.networks.containsKey(networkId)) {
			return new NetworkSummary(0, 0);
		}
		long capacity = 0;
		long stored = 0;
		for (UUID hubId : this.boundHubIds(networkId)) {
			HubRecord hub = this.hubs.get(hubId);
			if (hub == null || !networkId.equals(hub.boundNetwork())) {
				continue;
			}
			for (ItemStack diskStack : hub.mutableDisks().values()) {
				DiskRecord record = this.recordForHubDisk(hub, diskStack);
				if (record == null) {
					continue;
				}
				capacity += record.capacity();
				stored += record.storedCount();
			}
		}
		return new NetworkSummary(capacity, stored);
	}

	public long countInNetwork(UUID networkId, ItemStack keyStack) {
		if (networkId == null || keyStack == null || keyStack.isEmpty()) {
			return 0L;
		}
		if (!this.networks.containsKey(networkId)) {
			return 0L;
		}
		ItemKey key = ItemKey.of(keyStack);
		long total = 0L;
		for (UUID hubId : this.boundHubIds(networkId)) {
			HubRecord hub = this.hubs.get(hubId);
			if (hub == null || !networkId.equals(hub.boundNetwork())) {
				continue;
			}
			for (ItemStack diskStack : hub.mutableDisks().values()) {
				DiskRecord record = this.recordForHubDisk(hub, diskStack);
				if (record == null) {
					continue;
				}
				total += record.countOf(key);
			}
		}
		return total;
	}

	private @Nullable DiskRecord recordForHubDisk(HubRecord hub, ItemStack diskStack) {
		if (diskStack == null || !DiskTiers.isDiskItem(diskStack)) {
			return null;
		}
		UUID diskId = diskStack.get(ModComponents.DISK_ID);
		if (diskId == null || !hub.id().equals(this.diskToHub.get(diskId))) {
			return null;
		}
		return this.records.get(diskId);
	}
}
