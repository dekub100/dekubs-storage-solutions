package com.dekubs.dekubsstorage.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

public final class NetworkRecord {
	public static final String DEFAULT_NAME_TRANSLATION_KEY = "gui.dekubs_storage.default_network_name";
	public static final int MAX_NAME_LENGTH = 32;

	public static final Codec<NetworkRecord> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		UUIDUtil.CODEC.fieldOf("id").forGetter(NetworkRecord::id),
		UUIDUtil.CODEC.optionalFieldOf("owner").forGetter(record -> Optional.ofNullable(record.owner)),
		Codec.STRING.optionalFieldOf("name").forGetter(record -> Optional.ofNullable(record.name)),
		Codec.unboundedMap(UUIDUtil.STRING_CODEC, NetworkRole.CODEC)
			.optionalFieldOf("access", Map.<UUID, NetworkRole>of())
			.forGetter(NetworkRecord::access),
		InstalledDisk.CODEC.listOf().optionalFieldOf("disks", List.<InstalledDisk>of()).forGetter(NetworkRecord::diskEntries)
	).apply(instance, NetworkRecord::fromCodec));

	private final UUID id;
	private final @Nullable UUID owner;
	private @Nullable String name;
	private final LinkedHashMap<UUID, NetworkRole> access = new LinkedHashMap<>();
	private final TreeMap<Integer, ItemStack> disks = new TreeMap<>();

	public NetworkRecord(UUID id, @Nullable UUID owner) {
		this.id = Objects.requireNonNull(id, "Network id must not be null");
		this.owner = owner;
		this.name = null;
	}

	NetworkRecord(UUID id, @Nullable UUID owner, @Nullable String name, Map<UUID, NetworkRole> access) {
		this.id = Objects.requireNonNull(id, "Network id must not be null");
		this.owner = owner;
		this.name = name;
		if (access != null) {
			for (Map.Entry<UUID, NetworkRole> entry : access.entrySet()) {
				this.putAccess(entry.getKey(), entry.getValue());
			}
		}
	}

	private static NetworkRecord fromCodec(
		UUID id,
		Optional<UUID> owner,
		Optional<String> name,
		Map<UUID, NetworkRole> access,
		List<InstalledDisk> disks
	) {
		NetworkRecord record = new NetworkRecord(id, owner.orElse(null), name.orElse(null), access);
		if (disks == null) {
			return record;
		}
		for (InstalledDisk entry : disks) {
			if (entry == null || entry.disk() == null || entry.disk().isEmpty()) {
				continue;
			}
			if (entry.slot() < 0 || record.disks.containsKey(entry.slot())) {
				continue;
			}
			ItemStack disk = entry.disk().copyWithCount(1);
			if (!DiskTiers.isDiskItem(disk)) {
				continue;
			}
			record.disks.put(entry.slot(), disk);
		}
		return record;
	}

	private void putAccess(@Nullable UUID playerId, @Nullable NetworkRole role) {
		if (playerId == null || role == null || playerId.equals(this.owner)) {
			return;
		}
		this.access.put(playerId, role);
	}

	public boolean grantAccess(@Nullable UUID playerId, @Nullable NetworkRole role) {
		if (playerId == null || role == null || playerId.equals(this.owner)) {
			return false;
		}
		return this.access.put(playerId, role) != role;
	}

	public boolean revokeAccess(@Nullable UUID playerId) {
		return playerId != null && this.access.remove(playerId) != null;
	}

	public boolean hasFullAccess(@Nullable UUID playerId) {
		if (playerId == null) {
			return false;
		}
		if (this.isOwnedBy(playerId)) {
			return true;
		}
		return this.access.get(playerId) == NetworkRole.FULL;
	}

	public UUID id() {
		return this.id;
	}

	public @Nullable UUID owner() {
		return this.owner;
	}

	public @Nullable String name() {
		return this.name;
	}

	public boolean rename(@Nullable String newName) {
		String normalized = normalizeName(newName);
		if (Objects.equals(this.name, normalized)) {
			return false;
		}
		this.name = normalized;
		return true;
	}

	public static @Nullable String normalizeName(@Nullable String rawName) {
		if (rawName == null) {
			return null;
		}
		String trimmed = rawName.trim();
		return trimmed.isEmpty() ? null : trimmed;
	}

	public boolean isOwnedBy(@Nullable UUID playerId) {
		return playerId != null && playerId.equals(this.owner);
	}

	public Component displayName() {
		return this.name != null ? Component.literal(this.name) : Component.translatable(DEFAULT_NAME_TRANSLATION_KEY);
	}

	public Map<UUID, NetworkRole> access() {
		return Collections.unmodifiableMap(new LinkedHashMap<>(this.access));
	}

	public List<InstalledDisk> diskEntries() {
		if (this.disks.isEmpty()) {
			return List.of();
		}
		List<InstalledDisk> entries = new ArrayList<>(this.disks.size());
		for (Map.Entry<Integer, ItemStack> entry : this.disks.entrySet()) {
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
		for (Map.Entry<Integer, ItemStack> entry : this.disks.entrySet()) {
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
