package com.dekubs.dekubsstorage.menu;

import com.dekubs.dekubsstorage.block.StorageHubBlockEntity;
import com.dekubs.dekubsstorage.item.NetworkBinding;
import com.dekubs.dekubsstorage.network.InstallDiskPayload;
import com.dekubs.dekubsstorage.network.RemoveDiskPayload;
import com.dekubs.dekubsstorage.network.StorageError;
import com.dekubs.dekubsstorage.network.StorageHubLimits;
import com.dekubs.dekubsstorage.network.StorageHubStatePayload;
import com.dekubs.dekubsstorage.network.TakeMode;
import com.dekubs.dekubsstorage.registry.ModComponents;
import com.dekubs.dekubsstorage.registry.ModMenus;
import com.dekubs.dekubsstorage.storage.DiskRecord;
import com.dekubs.dekubsstorage.storage.DiskStore;
import com.dekubs.dekubsstorage.storage.DiskSummary;
import com.dekubs.dekubsstorage.storage.DiskTier;
import com.dekubs.dekubsstorage.storage.DiskTiers;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.anti_ad.mc.ipn.api.IPNIgnore;
import org.jspecify.annotations.Nullable;

@IPNIgnore
public class StorageHubMenu extends AbstractStorageMenu {
	private final @Nullable StorageHubBlockEntity hub;
	private final BlockPos pos;

	public StorageHubMenu(int containerId, Inventory inventory, StorageHubBlockEntity hub) {
		super(ModMenus.STORAGE_HUB, containerId, inventory, hub.ensureNetworkId());
		this.hub = hub;
		this.pos = hub.getBlockPos();
	}

	public StorageHubMenu(int containerId, Inventory inventory, StorageHubOpenData data) {
		super(ModMenus.STORAGE_HUB, containerId, inventory, data.networkId());
		this.hub = null;
		this.pos = data.pos();
	}

	public BlockPos pos() {
		return this.pos;
	}

	@Override
	public boolean stillValid(Player player) {
		if (this.hub == null) {
			if (player.level().getBlockEntity(this.pos) instanceof StorageHubBlockEntity clientHub) {
				return Container.stillValidBlockEntity(clientHub, player);
			}
			return false;
		}
		if (this.hub.getLevel() == null || this.hub.getLevel() != player.level()) {
			return false;
		}
		if (player.level().getBlockEntity(this.pos) != this.hub) {
			return false;
		}
		UUID hubNetwork = this.hub.getNetworkId();
		if (hubNetwork == null || !hubNetwork.equals(this.networkId)) {
			return false;
		}
		if (!(player.level() instanceof ServerLevel serverLevel)) {
			return false;
		}
		if (NetworkBinding.validateAccess(DiskStore.get(serverLevel), this.networkId, player.getUUID()) != StorageError.NONE) {
			return false;
		}
		return Container.stillValidBlockEntity(this.hub, player);
	}

	public void handleInstallDisk(ServerPlayer player, InstallDiskPayload payload) {
		if (!this.networkId.equals(payload.networkId()) || !this.stillValid(player) || this.hub == null) {
			return;
		}
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		DiskStore store = DiskStore.get(level);
		int slot = payload.slot();
		if (!StorageHubLimits.isValidDiskSlot(slot, store.highestInstalledSlot(this.networkId))) {
			this.sendActionResult(player, false, StorageError.INVALID_REQUEST);
			this.pushState(player);
			return;
		}
		ItemStack carried = this.getCarried();
		if (!DiskTiers.isDiskItem(carried)) {
			this.sendActionResult(player, false, StorageError.INVALID_DISK);
			return;
		}
		ItemStack diskCopy = carried.copyWithCount(1);
		if (store.installedDiskAt(this.networkId, slot) == null) {
			DiskStore.InstallResult result = store.installDisk(this.networkId, slot, diskCopy);
			if (result != DiskStore.InstallResult.SUCCESS) {
				this.sendActionResult(player, false, mapInstallError(result));
				return;
			}
			this.setCarried(ItemStack.EMPTY);
		} else {
			DiskStore.SwapResult swap = store.swapDisk(this.networkId, slot, diskCopy);
			if (!swap.isSuccess()) {
				this.sendActionResult(player, false, mapInstallError(swap.result()));
				return;
			}
			ItemStack removed = swap.removedDisk();
			this.setCarried(removed == null ? ItemStack.EMPTY : removed.copyWithCount(1));
		}
		this.sendActionResult(player, true, StorageError.NONE);
		this.pushState(player);
	}

	public void handleRemoveDisk(ServerPlayer player, RemoveDiskPayload payload) {
		if (!this.networkId.equals(payload.networkId()) || !this.stillValid(player) || this.hub == null) {
			return;
		}
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		if (!this.getCarried().isEmpty()) {
			this.sendActionResult(player, false, StorageError.INVALID_REQUEST);
			return;
		}
		TakeMode mode = payload.mode() == null ? TakeMode.CURSOR : payload.mode();
		if (mode == TakeMode.QUICK_MOVE && player.getInventory().getFreeSlot() == -1) {
			this.sendActionResult(player, false, StorageError.INVENTORY_FULL);
			return;
		}
		UUID diskId = payload.diskId();
		DiskStore store = DiskStore.get(level);
		ItemStack removed = diskId == null ? null : store.removeDisk(this.networkId, diskId);
		if (removed == null) {
			this.sendActionResult(player, false, StorageError.DISK_NOT_FOUND);
			this.pushState(player);
			return;
		}
		if (mode == TakeMode.QUICK_MOVE) {
			player.getInventory().placeItemBackInInventory(removed, true, Prediction.SERVER_ONLY);
		} else {
			this.setCarried(removed.copyWithCount(1));
		}
		this.sendActionResult(player, true, StorageError.NONE);
		this.pushState(player);
	}

	@Override
	protected boolean handlesQuickMoveAsDisk(ItemStack stack) {
		return isInvalidDiskCount(stack) || DiskTiers.isDiskItem(stack);
	}

	@Override
	protected void quickMoveDiskIntoStorage(ServerPlayer player, Slot slot, ItemStack slotStack, DiskStore store) {
		if (isInvalidDiskCount(slotStack)) {
			this.sendActionResult(player, false, StorageError.INVALID_DISK);
			return;
		}
		int targetSlot = store.firstFreeSlot(this.networkId);
		if (!StorageHubLimits.isValidDiskSlot(targetSlot, store.highestInstalledSlot(this.networkId))) {
			this.sendActionResult(player, false, StorageError.INVALID_REQUEST);
			return;
		}
		ItemStack diskCopy = slotStack.copyWithCount(1);
		DiskStore.InstallResult result = store.installDisk(this.networkId, targetSlot, diskCopy);
		if (result == DiskStore.InstallResult.SUCCESS) {
			slot.remove(1);
			slot.setChanged();
			this.pushState(player);
		} else {
			this.sendActionResult(player, false, mapInstallError(result));
		}
	}

	@Override
	protected boolean canDepositFromCraftSlot(ServerPlayer player, ItemStack stack) {
		if (isInvalidDiskCount(stack)) {
			this.sendActionResult(player, false, StorageError.INVALID_DISK);
			return false;
		}
		return true;
	}

	@Override
	protected int diskPageCount(DiskStore store) {
		return StorageHubLimits.totalDiskPages(store.highestInstalledSlot(this.networkId));
	}

	@Override
	protected List<StorageHubStatePayload.DiskBayEntry> buildDiskEntries(DiskStore store, int fromSlot, int toSlot) {
		SortedMap<Integer, ItemStack> installedSlots = store.installedDiskSlots(this.networkId);
		List<StorageHubStatePayload.DiskBayEntry> diskEntries = new ArrayList<>(StorageHubLimits.DISK_BAY_PAGE_SIZE);
		for (Map.Entry<Integer, ItemStack> slotEntry : installedSlots.entrySet()) {
			int slot = slotEntry.getKey();
			if (slot < fromSlot || slot >= toSlot) {
				continue;
			}
			ItemStack disk = slotEntry.getValue();
			UUID diskId = disk.get(ModComponents.DISK_ID);
			if (diskId == null) {
				continue;
			}
			DiskRecord record = store.getRecord(diskId);
			DiskTier tier = DiskTiers.forItem(disk);
			int capacity = record != null ? record.capacity() : (tier != null ? tier.capacity() : 0);
			int stored = record != null ? record.storedCount() : 0;
			ItemStack diskCopy = disk.copyWithCount(1);
			diskCopy.set(ModComponents.DISK_SUMMARY, new DiskSummary(capacity, stored));
			diskEntries.add(new StorageHubStatePayload.DiskBayEntry(slot, diskId, diskCopy, stored, capacity));
		}
		return diskEntries;
	}

	static boolean isInvalidDiskCount(ItemStack stack) {
		return stack != null
			&& !stack.isEmpty()
			&& DiskTiers.forItem(stack) != null
			&& !DiskTiers.isDiskItem(stack);
	}

	static StorageError mapInstallError(DiskStore.InstallResult result) {
		return switch (result) {
			case SUCCESS -> StorageError.NONE;
			case INVALID_DISK -> StorageError.INVALID_DISK;
			case ALREADY_INSTALLED -> StorageError.ALREADY_INSTALLED;
			case SLOT_OCCUPIED, SLOT_EMPTY, INVALID_SLOT, NETWORK_MISSING -> StorageError.INVALID_REQUEST;
		};
	}
}
