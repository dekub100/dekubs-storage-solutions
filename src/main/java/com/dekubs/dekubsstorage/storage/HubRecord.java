package com.dekubs.dekubsstorage.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

public final class HubRecord {
	public static final Codec<HubRecord> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		UUIDUtil.CODEC.fieldOf("id").forGetter(HubRecord::id),
		UUIDUtil.CODEC.optionalFieldOf("bound_network").forGetter(record -> Optional.ofNullable(record.boundNetwork)),
		EndpointLocation.CODEC.optionalFieldOf("location").forGetter(record -> Optional.ofNullable(record.location)),
		InstalledDisk.CODEC.listOf().optionalFieldOf("disks", List.<InstalledDisk>of()).forGetter(HubRecord::diskEntries)
	).apply(instance, HubRecord::fromCodec));

	private final UUID id;
	private @Nullable UUID boundNetwork;
	private @Nullable EndpointLocation location;
	private final TreeMap<Integer, ItemStack> disks = new TreeMap<>();

	public HubRecord(UUID id, @Nullable UUID boundNetwork) {
		this(id, boundNetwork, null);
	}

	public HubRecord(UUID id, @Nullable UUID boundNetwork, @Nullable EndpointLocation location) {
		this.id = Objects.requireNonNull(id, "Hub id must not be null");
		this.boundNetwork = boundNetwork;
		this.location = location;
	}

	private HubRecord(
		UUID id,
		@Nullable UUID boundNetwork,
		@Nullable EndpointLocation location,
		List<InstalledDisk> disks
	) {
		this(id, boundNetwork, location);
		if (disks == null) {
			return;
		}
		for (InstalledDisk entry : disks) {
			if (entry == null || entry.disk() == null || entry.disk().isEmpty()) {
				continue;
			}
			if (entry.slot() < 0 || this.disks.containsKey(entry.slot())) {
				continue;
			}
			ItemStack disk = entry.disk().copyWithCount(1);
			if (!DiskTiers.isDiskItem(disk)) {
				continue;
			}
			this.disks.put(entry.slot(), disk);
		}
	}

	private static HubRecord fromCodec(
		UUID id,
		Optional<UUID> boundNetwork,
		Optional<EndpointLocation> location,
		List<InstalledDisk> disks
	) {
		return new HubRecord(id, boundNetwork.orElse(null), location.orElse(null), disks);
	}

	public UUID id() {
		return this.id;
	}

	public @Nullable UUID boundNetwork() {
		return this.boundNetwork;
	}

	public @Nullable EndpointLocation location() {
		return this.location;
	}

	void setBoundNetwork(@Nullable UUID networkId) {
		this.boundNetwork = networkId;
	}

	void setLocation(@Nullable EndpointLocation location) {
		this.location = location;
	}

	public int diskCount() {
		return this.disks.size();
	}

	public List<InstalledDisk> diskEntries() {
		if (this.disks.isEmpty()) {
			return List.of();
		}
		List<InstalledDisk> entries = new ArrayList<>(this.disks.size());
		for (var entry : this.disks.entrySet()) {
			entries.add(new InstalledDisk(entry.getKey(), entry.getValue().copyWithCount(1)));
		}
		return List.copyOf(entries);
	}

	public List<ItemStack> installedDisks() {
		if (this.disks.isEmpty()) {
			return List.of();
		}
		List<ItemStack> result = new ArrayList<>(this.disks.size());
		for (ItemStack disk : this.disks.values()) {
			result.add(disk.copyWithCount(1));
		}
		return List.copyOf(result);
	}

	public SortedMap<Integer, ItemStack> installedDiskSlots() {
		if (this.disks.isEmpty()) {
			return Collections.emptySortedMap();
		}
		TreeMap<Integer, ItemStack> result = new TreeMap<>();
		for (var entry : this.disks.entrySet()) {
			result.put(entry.getKey(), entry.getValue().copyWithCount(1));
		}
		return Collections.unmodifiableSortedMap(result);
	}

	TreeMap<Integer, ItemStack> mutableDisks() {
		return this.disks;
	}

	void putDisk(int slot, ItemStack disk) {
		this.disks.put(slot, disk.copyWithCount(1));
	}

	@Nullable ItemStack removeDiskAt(int slot) {
		return this.disks.remove(slot);
	}
}
