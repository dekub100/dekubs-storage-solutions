package com.dekubs.dekubsstorage.menu;

import com.dekubs.dekubsstorage.advancement.ModCriteria;
import com.dekubs.dekubsstorage.block.StorageHubBlockEntity;
import com.dekubs.dekubsstorage.network.InstallDiskPayload;
import com.dekubs.dekubsstorage.network.NetworkManagerService;
import com.dekubs.dekubsstorage.network.RemoveDiskPayload;
import com.dekubs.dekubsstorage.network.StorageError;
import com.dekubs.dekubsstorage.network.StorageHubLimits;
import com.dekubs.dekubsstorage.network.StorageHubStatePayload;
import com.dekubs.dekubsstorage.network.StorageStateRequestPayload;
import com.dekubs.dekubsstorage.network.TakeMode;
import com.dekubs.dekubsstorage.registry.ModComponents;
import com.dekubs.dekubsstorage.registry.ModMenus;
import com.dekubs.dekubsstorage.storage.DiskRecord;
import com.dekubs.dekubsstorage.storage.DiskStore;
import com.dekubs.dekubsstorage.storage.DiskSummary;
import com.dekubs.dekubsstorage.storage.DiskTier;
import com.dekubs.dekubsstorage.storage.DiskTiers;
import com.dekubs.dekubsstorage.storage.HubRecord;
import com.dekubs.dekubsstorage.storage.NetworkRecord;
import com.dekubs.dekubsstorage.sound.SoundCue;
import com.dekubs.dekubsstorage.sound.SoundFeedback;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
import net.minecraft.world.level.block.entity.BlockEntity;
import org.anti_ad.mc.ipn.api.IPNIgnore;
import org.jspecify.annotations.Nullable;

@IPNIgnore
public class StorageHubMenu extends AbstractStorageMenu {
	private final @Nullable StorageHubBlockEntity hub;
	private final BlockPos pos;
	private final UUID hubId;
	private final boolean initialUnbound;
	private final @Nullable String initialNetworkName;
	private final List<StorageHubStatePayload.DiskBayEntry> initialDiskEntries;

	public StorageHubMenu(int containerId, Inventory inventory, StorageHubBlockEntity hub) {
		this(containerId, inventory, hub, resolveHubId(hub), resolveBoundNetwork(hub));
	}

	private StorageHubMenu(
		int containerId,
		Inventory inventory,
		StorageHubBlockEntity hub,
		UUID hubId,
		@Nullable UUID networkId
	) {
		super(ModMenus.STORAGE_HUB, containerId, inventory, networkId);
		this.hub = hub;
		this.pos = hub.getBlockPos();
		this.hubId = hubId;
		this.initialUnbound = networkId == null;
		this.initialNetworkName = networkName(hub, networkId);
		this.initialDiskEntries = initialDiskEntries(hub, hubId);
	}

	public StorageHubMenu(int containerId, Inventory inventory, StorageHubOpenData data) {
		super(ModMenus.STORAGE_HUB, containerId, inventory, data.networkId());
		this.hub = null;
		this.pos = data.pos();
		this.hubId = data.hubId();
		this.initialUnbound = data.unbound();
		this.initialNetworkName = data.networkName();
		this.initialDiskEntries = data.diskEntries() == null ? List.of() : List.copyOf(data.diskEntries());
	}

	private static UUID resolveHubId(StorageHubBlockEntity hub) {
		if (hub.getLevel() instanceof ServerLevel serverLevel) {
			return hub.ensureHubRecord(DiskStore.get(serverLevel));
		}
		return hub.ensureHubId();
	}

	private static @Nullable UUID resolveBoundNetwork(StorageHubBlockEntity hub) {
		if (!(hub.getLevel() instanceof ServerLevel serverLevel)) {
			return null;
		}
		UUID hubId = hub.ensureHubRecord(DiskStore.get(serverLevel));
		HubRecord record = DiskStore.get(serverLevel).ensureHub(hubId);
		UUID networkId = record.boundNetwork();
		if (networkId != null && DiskStore.get(serverLevel).getNetwork(networkId) == null) {
			DiskStore.get(serverLevel).unbindHub(hubId);
			return null;
		}
		return networkId;
	}

	private static @Nullable String networkName(StorageHubBlockEntity hub, @Nullable UUID networkId) {
		if (networkId == null || !(hub.getLevel() instanceof ServerLevel serverLevel)) {
			return null;
		}
		NetworkRecord network = DiskStore.get(serverLevel).getNetwork(networkId);
		return network == null ? null : network.name();
	}

	private static List<StorageHubStatePayload.DiskBayEntry> initialDiskEntries(StorageHubBlockEntity hub, UUID hubId) {
		if (!(hub.getLevel() instanceof ServerLevel serverLevel)) {
			return List.of();
		}
		DiskStore store = DiskStore.get(serverLevel);
		store.ensureHub(hubId);
		return buildDiskEntries(store, hubId, 0, StorageHubLimits.DISK_BAY_PAGE_SIZE);
	}

	public BlockPos pos() {
		return this.pos;
	}

	@Override
	public UUID hubId() {
		return this.hubId;
	}

	@Override
	protected UUID actionHubId() {
		return this.hubId;
	}

	@Override
	protected UUID stateHubId() {
		return this.hubId;
	}

	public boolean initialUnbound() {
		return this.initialUnbound;
	}

	public @Nullable String initialNetworkName() {
		return this.initialNetworkName;
	}

	public List<StorageHubStatePayload.DiskBayEntry> initialDiskEntries() {
		return this.initialDiskEntries;
	}

	@Override
	public boolean stillValid(Player player) {
		if (player.level().isClientSide()) {
			return true;
		}
		if (!(player.level() instanceof ServerLevel level)) {
			return false;
		}
		BlockEntity blockEntity = level.getBlockEntity(this.pos);
		if (!(blockEntity instanceof StorageHubBlockEntity be)) {
			return false;
		}
		if (this.hub != null && blockEntity != this.hub) {
			return false;
		}
		if (!Container.stillValidBlockEntity(be, player)) {
			return false;
		}
		DiskStore store = DiskStore.get(level);
		UUID currentHubId = be.ensureHubRecord(store);
		if (!currentHubId.equals(this.hubId)) {
			return false;
		}
		store.ensureHub(currentHubId);
		return isValidState(store, this.hubId, this.networkId, player.getUUID());
	}

	static boolean isValidState(DiskStore store, UUID hubId, @Nullable UUID menuNetworkId, UUID playerId) {
		HubRecord hubRecord = store.getHub(hubId);
		if (hubRecord == null) {
			return false;
		}
		UUID boundNetwork = hubRecord.boundNetwork();
		if (boundNetwork == null) {
			return menuNetworkId == null;
		}
		if (menuNetworkId == null || !menuNetworkId.equals(boundNetwork)) {
			return false;
		}
		NetworkRecord network = store.getNetwork(boundNetwork);
		return network != null && network.hasFullAccess(playerId);
	}

	static boolean canManageHub(DiskStore store, UUID hubId, UUID playerId) {
		HubRecord hubRecord = store.getHub(hubId);
		if (hubRecord == null) {
			return false;
		}
		UUID boundNetwork = hubRecord.boundNetwork();
		if (boundNetwork == null) {
			return true;
		}
		NetworkRecord network = store.getNetwork(boundNetwork);
		return network != null && network.isOwnedBy(playerId);
	}

	@Override
	protected boolean isValidStateTarget(StorageStateRequestPayload payload) {
		return this.hubId.equals(payload.hubId()) && Objects.equals(this.networkId, payload.networkId());
	}

	@Override
	protected boolean canManageDiskBay(DiskStore store, UUID viewerId) {
		return canManageHub(store, this.hubId, viewerId);
	}

	@Override
	protected boolean canChangeNetwork(DiskStore store, UUID viewerId) {
		return canManageHub(store, this.hubId, viewerId);
	}

	public void handleInstallDisk(ServerPlayer player, InstallDiskPayload payload) {
		if (!this.hubId.equals(payload.hubId()) || !this.stillValid(player)) {
			return;
		}
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		DiskStore store = DiskStore.get(level);
		store.ensureHub(this.hubId);
		if (!canManageHub(store, this.hubId, player.getUUID())) {
			this.sendActionResult(player, false, StorageError.NOT_OWNER);
			return;
		}
		int slot = payload.slot();
		if (!StorageHubLimits.isValidDiskSlot(slot, store.highestInstalledSlot(this.hubId))) {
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
		if (store.installedDiskAt(this.hubId, slot) == null) {
			DiskStore.InstallResult result = store.installDisk(this.hubId, slot, diskCopy);
			if (result != DiskStore.InstallResult.SUCCESS) {
				this.sendActionResult(player, false, mapInstallError(result));
				return;
			}
			this.setCarried(ItemStack.EMPTY);
		} else {
			DiskStore.SwapResult swap = store.swapDisk(this.hubId, slot, diskCopy);
			if (!swap.isSuccess()) {
				this.sendActionResult(player, false, mapInstallError(swap.result()));
				return;
			}
			ItemStack removed = swap.removedDisk();
			this.setCarried(removed == null ? ItemStack.EMPTY : removed.copyWithCount(1));
		}
		ModCriteria.DISK_INSTALL.trigger(player);
		SoundFeedback.play(player, SoundCue.DISK_INSTALL);
		NetworkManagerService.broadcastRows(level.getServer());
		this.sendActionResult(player, true, StorageError.NONE);
		this.pushState(player);
	}

	public void handleRemoveDisk(ServerPlayer player, RemoveDiskPayload payload) {
		if (!this.hubId.equals(payload.hubId()) || !this.stillValid(player)) {
			return;
		}
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		DiskStore store = DiskStore.get(level);
		store.ensureHub(this.hubId);
		if (!canManageHub(store, this.hubId, player.getUUID())) {
			this.sendActionResult(player, false, StorageError.NOT_OWNER);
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
		ItemStack removed = diskId == null ? null : store.removeDisk(this.hubId, diskId);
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
		SoundFeedback.play(player, SoundCue.DISK_REMOVE);
		NetworkManagerService.broadcastRows(level.getServer());
		this.sendActionResult(player, true, StorageError.NONE);
		this.pushState(player);
	}

	@Override
	protected boolean handlesQuickMoveAsDisk(ItemStack stack) {
		return isInvalidDiskCount(stack) || DiskTiers.isDiskItem(stack);
	}

	@Override
	protected void quickMoveDiskIntoStorage(ServerPlayer player, Slot slot, ItemStack slotStack, DiskStore store) {
		store.ensureHub(this.hubId);
		if (!canManageHub(store, this.hubId, player.getUUID())) {
			this.sendActionResult(player, false, StorageError.NOT_OWNER);
			return;
		}
		if (isInvalidDiskCount(slotStack)) {
			this.sendActionResult(player, false, StorageError.INVALID_DISK);
			return;
		}
		int targetSlot = store.firstFreeSlot(this.hubId);
		if (!StorageHubLimits.isValidDiskSlot(targetSlot, store.highestInstalledSlot(this.hubId))) {
			this.sendActionResult(player, false, StorageError.INVALID_REQUEST);
			return;
		}
		ItemStack diskCopy = slotStack.copyWithCount(1);
		DiskStore.InstallResult result = store.installDisk(this.hubId, targetSlot, diskCopy);
		if (result == DiskStore.InstallResult.SUCCESS) {
			slot.remove(1);
			slot.setChanged();
			ModCriteria.DISK_INSTALL.trigger(player);
			SoundFeedback.play(player, SoundCue.DISK_INSTALL);
			NetworkManagerService.broadcastRows(player.level().getServer());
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
		return StorageHubLimits.totalDiskPages(store.highestInstalledSlot(this.hubId));
	}

	@Override
	protected List<StorageHubStatePayload.DiskBayEntry> buildDiskEntries(DiskStore store, int fromSlot, int toSlot) {
		return buildDiskEntries(store, this.hubId, fromSlot, toSlot);
	}

	public static List<StorageHubStatePayload.DiskBayEntry> buildDiskEntries(
		DiskStore store,
		UUID hubId,
		int fromSlot,
		int toSlot
	) {
		SortedMap<Integer, ItemStack> installedSlots = store.installedDiskSlots(hubId);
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
			case SLOT_OCCUPIED, SLOT_EMPTY, INVALID_SLOT, HUB_MISSING, NETWORK_MISSING -> StorageError.INVALID_REQUEST;
		};
	}
}
