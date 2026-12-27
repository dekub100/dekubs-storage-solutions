package com.dekubs.dekubsstorage.block;

import com.dekubs.dekubsstorage.menu.StorageHubMenu;
import com.dekubs.dekubsstorage.menu.StorageHubOpenData;
import com.dekubs.dekubsstorage.registry.ModBlockEntities;
import com.dekubs.dekubsstorage.registry.ModComponents;
import com.dekubs.dekubsstorage.storage.DiskStore;
import com.dekubs.dekubsstorage.storage.DiskTiers;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.UUID;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

public class StorageHubBlockEntity extends BlockEntity implements ExtendedMenuProvider<StorageHubOpenData> {
	private record InstalledDiskEntry(int slot, ItemStack stack) {
		static final Codec<InstalledDiskEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.intRange(0, Integer.MAX_VALUE).fieldOf("slot").forGetter(InstalledDiskEntry::slot),
			ItemStack.CODEC.fieldOf("disk").forGetter(InstalledDiskEntry::stack)
		).apply(instance, InstalledDiskEntry::new));
	}

	private @Nullable UUID networkId;
	private @Nullable UUID owner;
	private final TreeMap<Integer, ItemStack> installedDisks = new TreeMap<>();

	public StorageHubBlockEntity(BlockPos worldPosition, BlockState blockState) {
		super(ModBlockEntities.STORAGE_HUB, worldPosition, blockState);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		this.networkId = input.read("network_id", UUIDUtil.CODEC).orElse(null);
		this.owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
		this.installedDisks.clear();
		input.listOrEmpty("installed_disk_slots", InstalledDiskEntry.CODEC).forEach(entry -> {
			if (entry == null || entry.slot() < 0 || !DiskTiers.isDiskItem(entry.stack())) {
				return;
			}
			if (this.installedDisks.containsKey(entry.slot())) {
				return;
			}
			UUID diskId = entry.stack().get(ModComponents.DISK_ID);
			if (diskId != null && this.hasInstalledDisk(diskId)) {
				return;
			}
			this.installedDisks.put(entry.slot(), entry.stack().copyWithCount(1));
		});
		if (this.installedDisks.isEmpty()) {
			// Test worlds from Stage 2 used a compact list. Keep them readable as slots 0..n-1.
			int slot = 0;
			for (ItemStack disk : input.listOrEmpty("installed_disks", ItemStack.CODEC)) {
				if (!DiskTiers.isDiskItem(disk)) {
					continue;
				}
				UUID diskId = disk.get(ModComponents.DISK_ID);
				if (diskId != null && this.hasInstalledDisk(diskId)) {
					continue;
				}
				while (this.installedDisks.containsKey(slot)) {
					slot++;
				}
				this.installedDisks.put(slot, disk.copyWithCount(1));
				slot++;
			}
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.storeNullable("network_id", UUIDUtil.CODEC, this.networkId);
		output.storeNullable("owner", UUIDUtil.CODEC, this.owner);
		ValueOutput.TypedOutputList<InstalledDiskEntry> disks = output.list("installed_disk_slots", InstalledDiskEntry.CODEC);
		for (Map.Entry<Integer, ItemStack> entry : this.installedDisks.entrySet()) {
			disks.add(new InstalledDiskEntry(entry.getKey(), entry.getValue()));
		}
	}

	public @Nullable UUID getNetworkId() {
		return this.networkId;
	}

	public @Nullable UUID getOwner() {
		return this.owner;
	}

	public boolean isOwnedBy(UUID playerId) {
		return this.owner != null && this.owner.equals(playerId);
	}

	public void initializeForPlacement(@Nullable UUID ownerId) {
		this.networkId = UUID.randomUUID();
		this.owner = ownerId;
		this.setChanged();
	}

	public UUID ensureNetworkId() {
		if (this.networkId == null) {
			this.networkId = UUID.randomUUID();
			this.setChanged();
		}
		return this.networkId;
	}

	public List<ItemStack> getInstalledDisks() {
		return List.copyOf(this.installedDisks.values());
	}

	public SortedMap<Integer, ItemStack> getInstalledDiskSlots() {
		return Collections.unmodifiableSortedMap(new TreeMap<>(this.installedDisks));
	}

	public @Nullable ItemStack getInstalledDiskAt(int slot) {
		return this.installedDisks.get(slot);
	}

	public int highestInstalledSlot() {
		return this.installedDisks.isEmpty() ? -1 : this.installedDisks.lastKey();
	}

	public int firstFreeSlot() {
		int slot = 0;
		while (this.installedDisks.containsKey(slot)) {
			slot++;
		}
		return slot;
	}

	public boolean installDiskAt(int slot, ItemStack disk) {
		if (slot < 0 || this.installedDisks.containsKey(slot) || !DiskTiers.isDiskItem(disk)) {
			return false;
		}
		this.installedDisks.put(slot, disk.copyWithCount(1));
		this.setChanged();
		return true;
	}

	public @Nullable ItemStack removeInstalledDiskAt(int slot) {
		ItemStack removed = this.installedDisks.remove(slot);
		if (removed != null) {
			this.setChanged();
		}
		return removed;
	}

	public @Nullable ItemStack removeHighestInstalledDisk() {
		return this.installedDisks.isEmpty() ? null : this.removeInstalledDiskAt(this.installedDisks.lastKey());
	}

	public @Nullable ItemStack removeInstalledDisk(UUID diskId) {
		for (Integer slot : new ArrayList<>(this.installedDisks.keySet())) {
			ItemStack disk = this.installedDisks.get(slot);
			if (disk != null && diskId.equals(disk.get(ModComponents.DISK_ID))) {
				return this.removeInstalledDiskAt(slot);
			}
		}
		return null;
	}

	private boolean hasInstalledDisk(UUID diskId) {
		for (ItemStack disk : this.installedDisks.values()) {
			if (diskId.equals(disk.get(ModComponents.DISK_ID))) {
				return true;
			}
		}
		return false;
	}

	@Override
	public Component getDisplayName() {
		return Component.translatable("container.dekubs_storage.storage_hub");
	}

	@Override
	public StorageHubMenu createMenu(int containerId, Inventory inventory, Player player) {
		return new StorageHubMenu(containerId, inventory, this);
	}

	@Override
	public StorageHubOpenData getScreenOpeningData(ServerPlayer player) {
		return new StorageHubOpenData(this.worldPosition, this.ensureNetworkId());
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		if (this.level instanceof ServerLevel serverLevel) {
			DiskStore store = DiskStore.get(serverLevel);
			UUID currentNetwork = this.networkId;
			List<ItemStack> dropped = new ArrayList<>(this.installedDisks.size());
			for (ItemStack disk : this.installedDisks.values()) {
				UUID diskId = disk.get(ModComponents.DISK_ID);
				if (currentNetwork != null && diskId != null) {
					store.removeDisk(currentNetwork, diskId);
				}
				store.refreshSummary(disk);
				dropped.add(disk.copy());
			}
			this.installedDisks.clear();
			if (currentNetwork != null) {
				store.removeNetwork(currentNetwork);
			}
			for (ItemStack disk : dropped) {
				Block.popResource(serverLevel, pos, disk);
			}
		}
		super.preRemoveSideEffects(pos, state);
	}
}
