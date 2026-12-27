package com.dekubs.dekubsstorage.menu;

import com.dekubs.dekubsstorage.block.StorageHubBlockEntity;
import com.dekubs.dekubsstorage.network.ActionResultPayload;
import com.dekubs.dekubsstorage.network.DepositCarriedPayload;
import com.dekubs.dekubsstorage.network.InstallHeldDiskPayload;
import com.dekubs.dekubsstorage.network.RemoveDiskPayload;
import com.dekubs.dekubsstorage.network.StorageError;
import com.dekubs.dekubsstorage.network.StorageHubLimits;
import com.dekubs.dekubsstorage.network.StorageHubStatePayload;
import com.dekubs.dekubsstorage.network.StorageSort;
import com.dekubs.dekubsstorage.network.StorageStateRequestPayload;
import com.dekubs.dekubsstorage.network.TakeItemPayload;
import com.dekubs.dekubsstorage.network.TakeMode;
import com.dekubs.dekubsstorage.registry.ModComponents;
import com.dekubs.dekubsstorage.registry.ModMenus;
import com.dekubs.dekubsstorage.storage.AggregatedEntry;
import com.dekubs.dekubsstorage.storage.DiskRecord;
import com.dekubs.dekubsstorage.storage.DiskStore;
import com.dekubs.dekubsstorage.storage.DiskSummary;
import com.dekubs.dekubsstorage.storage.DiskTier;
import com.dekubs.dekubsstorage.storage.DiskTiers;
import com.dekubs.dekubsstorage.storage.ItemKey;
import com.dekubs.dekubsstorage.storage.NetworkSummary;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.anti_ad.mc.ipn.api.IPNIgnore;
import org.jspecify.annotations.Nullable;

@IPNIgnore
public class StorageHubMenu extends AbstractContainerMenu {
	public static final int PLAYER_SLOTS = 36;
	public static final int INVENTORY_LEFT = 16;
	public static final int INVENTORY_TOP = 274;

	private final @Nullable StorageHubBlockEntity hub;
	private final BlockPos pos;
	private final UUID networkId;

	private int lastStateRequestId;
	private String currentQuery = "";
	private int currentGridPage = StorageHubLimits.DEFAULT_GRID_PAGE;
	private int currentDiskPage = StorageHubLimits.DEFAULT_DISK_PAGE;
	private StorageSort currentSort = StorageHubLimits.DEFAULT_SORT;

	public StorageHubMenu(int containerId, Inventory inventory, StorageHubBlockEntity hub) {
		super(ModMenus.STORAGE_HUB, containerId);
		this.hub = hub;
		this.pos = hub.getBlockPos();
		this.networkId = hub.ensureNetworkId();
		this.addStandardInventorySlots(inventory, INVENTORY_LEFT, INVENTORY_TOP);
	}

	public StorageHubMenu(int containerId, Inventory inventory, StorageHubOpenData data) {
		super(ModMenus.STORAGE_HUB, containerId);
		this.hub = null;
		this.pos = data.pos();
		this.networkId = data.networkId();
		this.addStandardInventorySlots(inventory, INVENTORY_LEFT, INVENTORY_TOP);
	}

	public UUID networkId() {
		return this.networkId;
	}

	public BlockPos pos() {
		return this.pos;
	}

	public String currentQuery() {
		return this.currentQuery;
	}

	public int currentGridPage() {
		return this.currentGridPage;
	}

	public int currentDiskPage() {
		return this.currentDiskPage;
	}

	public StorageSort currentSort() {
		return this.currentSort;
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
		if (!this.hub.isOwnedBy(player.getUUID())) {
			return false;
		}
		return Container.stillValidBlockEntity(this.hub, player);
	}

	@Override
	public void removed(Player player) {
		super.removed(player);
	}

	public void handleStateRequest(ServerPlayer player, StorageStateRequestPayload payload) {
		if (!this.networkId.equals(payload.networkId()) || !this.stillValid(player) || this.hub == null) {
			return;
		}
		if (!isValidQuery(payload.query())) {
			this.sendActionResult(player, false, StorageError.INVALID_REQUEST);
			return;
		}
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		this.lastStateRequestId = payload.requestId();
		this.currentQuery = payload.query() == null ? "" : payload.query();
		this.currentSort = payload.sort() == null ? StorageHubLimits.DEFAULT_SORT : payload.sort();
		this.currentGridPage = payload.gridPage();
		this.currentDiskPage = payload.diskPage();
		DiskStore store = DiskStore.get(level);
		ServerPlayNetworking.send(player, this.buildState(store, this.hub.getInstalledDisks()));
	}

	public void handleTakeItem(ServerPlayer player, TakeItemPayload payload) {
		if (!this.networkId.equals(payload.networkId()) || !this.stillValid(player) || this.hub == null) {
			return;
		}
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		ItemStack requestKey = payload.key();
		if (requestKey == null || requestKey.isEmpty() || !isValidTakeAmount(payload.amount())) {
			this.sendActionResult(player, false, StorageError.INVALID_REQUEST);
			this.pushState(player);
			return;
		}
		ItemKey requestItemKey;
		try {
			requestItemKey = ItemKey.of(normalizeKey(requestKey));
		} catch (IllegalArgumentException exception) {
			this.sendActionResult(player, false, StorageError.INVALID_REQUEST);
			this.pushState(player);
			return;
		}
		DiskStore store = DiskStore.get(level);
		AggregatedEntry match = null;
		for (AggregatedEntry entry : store.aggregate(this.networkId, this.hub.getInstalledDisks())) {
			if (requestItemKey.equals(ItemKey.of(entry.key()))) {
				match = entry;
				break;
			}
		}
		if (match == null) {
			this.sendActionResult(player, false, StorageError.UNKNOWN_ITEM);
			this.pushState(player);
			return;
		}
		ItemStack serverKey = match.key().copyWithCount(1);
		TakeMode mode = payload.mode() == null ? TakeMode.CURSOR : payload.mode();
		if (mode == TakeMode.CURSOR) {
			int capacity = cursorTakeCapacity(this.getCarried(), serverKey);
			if (capacity <= 0) {
				this.sendActionResult(player, false, StorageError.INVALID_REQUEST);
				return;
			}
			int effectiveAmount = clampTakeAmount(payload.amount(), capacity, match.count());
			int taken = effectiveAmount <= 0
				? 0
				: store.take(this.networkId, this.hub.getInstalledDisks(), serverKey, effectiveAmount);
			if (taken <= 0) {
				this.sendActionResult(player, false, StorageError.UNKNOWN_ITEM);
				this.pushState(player);
				return;
			}
			this.hub.setChanged();
			ItemStack carried = this.getCarried();
			if (carried.isEmpty()) {
				this.setCarried(serverKey.copyWithCount(taken));
			} else {
				carried.grow(taken);
				this.setCarried(carried);
			}
			this.sendActionResult(player, true, StorageError.NONE);
			this.pushState(player);
			return;
		}
		int effectiveAmount = clampTakeAmount(payload.amount(), serverKey.getMaxStackSize(), match.count());
		int taken = effectiveAmount <= 0
			? 0
			: store.take(this.networkId, this.hub.getInstalledDisks(), serverKey, effectiveAmount);
		if (taken <= 0) {
			this.sendActionResult(player, false, StorageError.UNKNOWN_ITEM);
			this.pushState(player);
			return;
		}
		this.hub.setChanged();
		player.getInventory().placeItemBackInInventory(serverKey.copyWithCount(taken), true, Prediction.SERVER_ONLY);
		this.sendActionResult(player, true, StorageError.NONE);
		this.pushState(player);
	}

	public void handleDepositCarried(ServerPlayer player, DepositCarriedPayload payload) {
		if (!this.networkId.equals(payload.networkId()) || !this.stillValid(player) || this.hub == null) {
			return;
		}
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		if (!isValidTakeAmount(payload.amount())) {
			this.sendActionResult(player, false, StorageError.INVALID_REQUEST);
			return;
		}
		ItemStack carried = this.getCarried();
		if (carried.isEmpty()) {
			this.sendActionResult(player, false, StorageError.INVALID_REQUEST);
			return;
		}
		int requested = Math.min(payload.amount(), carried.getCount());
		DiskStore store = DiskStore.get(level);
		int accepted = store.deposit(this.networkId, this.hub.getInstalledDisks(), carried, requested);
		if (accepted <= 0) {
			this.sendActionResult(player, false, StorageError.NO_SPACE);
			return;
		}
		carried.shrink(accepted);
		this.setCarried(carried.isEmpty() ? ItemStack.EMPTY : carried);
		this.hub.setChanged();
		this.sendActionResult(player, true, StorageError.NONE);
		this.pushState(player);
	}

	public void handleInstallHeldDisk(ServerPlayer player, InstallHeldDiskPayload payload) {
		if (!this.networkId.equals(payload.networkId()) || !this.stillValid(player) || this.hub == null) {
			return;
		}
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		ItemStack carried = this.getCarried();
		if (!DiskTiers.isDiskItem(carried)) {
			this.sendActionResult(player, false, StorageError.INVALID_DISK);
			return;
		}
		ItemStack diskCopy = carried.copyWithCount(1);
		DiskStore store = DiskStore.get(level);
		DiskStore.InstallResult result = store.installDisk(this.networkId, diskCopy);
		if (result != DiskStore.InstallResult.SUCCESS) {
			this.sendActionResult(player, false, mapInstallError(result));
			return;
		}
		this.hub.addInstalledDisk(diskCopy);
		this.setCarried(ItemStack.EMPTY);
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
		UUID diskId = payload.diskId();
		if (diskId == null || !hasInstalledDisk(this.hub.getInstalledDisks(), diskId)) {
			this.sendActionResult(player, false, StorageError.DISK_NOT_FOUND);
			this.pushState(player);
			return;
		}
		ItemStack removed = this.hub.removeInstalledDisk(diskId);
		if (removed == null) {
			this.sendActionResult(player, false, StorageError.DISK_NOT_FOUND);
			this.pushState(player);
			return;
		}
		DiskStore store = DiskStore.get(level);
		store.removeDisk(this.networkId, diskId);
		store.refreshSummary(removed);
		player.getInventory().placeItemBackInInventory(removed, true, Prediction.SERVER_ONLY);
		this.sendActionResult(player, true, StorageError.NONE);
		this.pushState(player);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int slotIndex) {
		if (player.level().isClientSide()) {
			return ItemStack.EMPTY;
		}
		if (!(player instanceof ServerPlayer serverPlayer) || !(player.level() instanceof ServerLevel level)) {
			return ItemStack.EMPTY;
		}
		if (slotIndex < 0 || slotIndex >= this.slots.size() || slotIndex >= PLAYER_SLOTS) {
			return ItemStack.EMPTY;
		}
		Slot slot = this.slots.get(slotIndex);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		if (this.hub == null || !this.hub.isOwnedBy(player.getUUID()) || !this.stillValid(player)) {
			return ItemStack.EMPTY;
		}
		StorageHubBlockEntity hub = this.hub;
		ItemStack slotStack = slot.getItem();
		DiskStore store = DiskStore.get(level);
		if (isInvalidDiskCount(slotStack)) {
			this.sendActionResult(serverPlayer, false, StorageError.INVALID_DISK);
			return ItemStack.EMPTY;
		}
		if (DiskTiers.isDiskItem(slotStack)) {
			ItemStack diskCopy = slotStack.copyWithCount(1);
			DiskStore.InstallResult result = store.installDisk(this.networkId, diskCopy);
			if (result == DiskStore.InstallResult.SUCCESS) {
				slot.remove(1);
				slot.setChanged();
				hub.addInstalledDisk(diskCopy);
				this.pushState(serverPlayer);
			} else {
				this.sendActionResult(serverPlayer, false, mapInstallError(result));
			}
			return ItemStack.EMPTY;
		}
		int accepted = store.deposit(this.networkId, hub.getInstalledDisks(), slotStack, slotStack.getCount());
		if (accepted > 0) {
			slot.remove(accepted);
			if (slot.getItem().isEmpty()) {
				slot.set(ItemStack.EMPTY);
			} else {
				slot.setChanged();
			}
			hub.setChanged();
			this.pushState(serverPlayer);
		} else {
			this.sendActionResult(serverPlayer, false, StorageError.NO_SPACE);
		}
		return ItemStack.EMPTY;
	}

	private void pushState(ServerPlayer player) {
		if (this.hub == null || !(player.level() instanceof ServerLevel level)) {
			return;
		}
		ServerPlayNetworking.send(player, this.buildState(DiskStore.get(level), this.hub.getInstalledDisks()));
	}

	private StorageHubStatePayload buildState(DiskStore store, List<ItemStack> installedDisks) {
		List<AggregatedEntry> filtered = filterAndSort(
			store.aggregate(this.networkId, installedDisks),
			this.currentQuery,
			this.currentSort
		);
		NetworkSummary summary = store.summary(this.networkId, installedDisks);
		int totalEntries = filtered.size();
		int totalDisks = installedDisks.size();
		this.currentGridPage = clampPage(this.currentGridPage, totalEntries, StorageHubLimits.GRID_PAGE_SIZE);
		this.currentDiskPage = clampPage(this.currentDiskPage, totalDisks, StorageHubLimits.DISK_BAY_PAGE_SIZE);

		int entryFrom = Math.min(this.currentGridPage * StorageHubLimits.GRID_PAGE_SIZE, totalEntries);
		int entryTo = Math.min(entryFrom + StorageHubLimits.GRID_PAGE_SIZE, totalEntries);
		List<StorageHubStatePayload.GridEntry> gridEntries = new ArrayList<>(entryTo - entryFrom);
		for (AggregatedEntry entry : filtered.subList(entryFrom, entryTo)) {
			gridEntries.add(new StorageHubStatePayload.GridEntry(entry.key().copyWithCount(1), entry.count()));
		}

		int diskFrom = Math.min(this.currentDiskPage * StorageHubLimits.DISK_BAY_PAGE_SIZE, totalDisks);
		int diskTo = Math.min(diskFrom + StorageHubLimits.DISK_BAY_PAGE_SIZE, totalDisks);
		List<StorageHubStatePayload.DiskBayEntry> diskEntries = new ArrayList<>(diskTo - diskFrom);
		for (ItemStack disk : installedDisks.subList(diskFrom, diskTo)) {
			UUID diskId = disk.get(ModComponents.DISK_ID);
			if (diskId == null) {
				continue;
			}
			DiskRecord record = store.getRecord(diskId);
			DiskTier tier = DiskTiers.forItem(disk);
			int capacity = record != null ? record.capacity() : (tier != null ? tier.capacity() : 0);
			int stored = record != null ? record.storedCount() : 0;
			int types = record != null ? record.typeCount() : 0;
			ItemStack diskCopy = disk.copyWithCount(1);
			diskCopy.set(ModComponents.DISK_SUMMARY, new DiskSummary(capacity, stored, types));
			diskEntries.add(new StorageHubStatePayload.DiskBayEntry(diskId, diskCopy, stored, capacity));
		}

		return new StorageHubStatePayload(
			this.networkId,
			this.lastStateRequestId,
			this.currentQuery,
			this.currentSort,
			this.currentGridPage,
			this.currentDiskPage,
			totalDisks,
			totalEntries,
			summary.types(),
			summary.stored(),
			summary.capacity(),
			gridEntries,
			diskEntries
		);
	}

	private void sendActionResult(ServerPlayer player, boolean success, StorageError error) {
		ServerPlayNetworking.send(player, new ActionResultPayload(this.networkId, success, error));
	}

	private static boolean hasInstalledDisk(List<ItemStack> installedDisks, UUID diskId) {
		for (ItemStack disk : installedDisks) {
			if (diskId.equals(disk.get(ModComponents.DISK_ID))) {
				return true;
			}
		}
		return false;
	}

	static ItemStack normalizeKey(ItemStack key) {
		if (key == null || key.isEmpty()) {
			throw new IllegalArgumentException("Item key must not be empty");
		}
		return key.copyWithCount(1);
	}

	static boolean isValidTakeAmount(int amount) {
		return amount >= StorageHubLimits.MIN_TAKE_AMOUNT && amount <= StorageHubLimits.MAX_TAKE_AMOUNT;
	}

	static int clampTakeAmount(int requestedAmount, int maxStackSize, long storedCount) {
		if (!isValidTakeAmount(requestedAmount)) {
			return 0;
		}
		long limit = Math.max(0L, Math.min((long) maxStackSize, storedCount));
		return (int) Math.min((long) requestedAmount, limit);
	}

	static int cursorTakeCapacity(ItemStack carried, ItemStack serverKey) {
		int maxStackSize = serverKey.getMaxStackSize();
		if (carried == null || carried.isEmpty()) {
			return maxStackSize;
		}
		if (!ItemStack.isSameItemSameComponents(carried, serverKey)) {
			return 0;
		}
		return Math.max(0, maxStackSize - carried.getCount());
	}

	static boolean isValidQuery(String query) {
		return query != null && query.length() <= StorageHubLimits.MAX_QUERY_LENGTH;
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
		};
	}

	static int totalPages(int totalItems, int pageSize) {
		if (pageSize <= 0) {
			return 1;
		}
		long total = Math.max(0L, totalItems);
		long pages = (total + pageSize - 1L) / pageSize;
		return (int) Math.max(1L, pages);
	}

	static int clampPage(int requestedPage, int totalItems, int pageSize) {
		int maxPage = totalPages(totalItems, pageSize) - 1;
		return Math.max(0, Math.min(requestedPage, maxPage));
	}

	static boolean matchesQuery(ItemStack key, String query) {
		String normalized = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
		if (normalized.isEmpty()) {
			return true;
		}
		String id = itemId(key).toLowerCase(Locale.ROOT);
		if (normalized.startsWith("@")) {
			String namespaceQuery = normalized.substring(1);
			if (namespaceQuery.isEmpty()) {
				return false;
			}
			int colon = id.indexOf(':');
			String namespace = colon >= 0 ? id.substring(0, colon) : id;
			return namespace.contains(namespaceQuery);
		}
		String name = key.getHoverName().getString().toLowerCase(Locale.ROOT);
		return name.contains(normalized) || id.contains(normalized);
	}

	public static boolean isSameCursorKey(ItemStack carried, ItemStack entryKey) {
		return carried != null
			&& !carried.isEmpty()
			&& entryKey != null
			&& !entryKey.isEmpty()
			&& ItemStack.isSameItemSameComponents(carried, entryKey);
	}

	static List<AggregatedEntry> filterAndSort(List<AggregatedEntry> entries, String query, StorageSort sort) {
		StorageSort effectiveSort = sort == null ? StorageHubLimits.DEFAULT_SORT : sort;
		Comparator<AggregatedEntry> comparator = comparator(effectiveSort);
		return entries.stream()
			.filter(entry -> matchesQuery(entry.key(), query))
			.sorted(comparator)
			.collect(Collectors.toCollection(ArrayList::new));
	}

	static Comparator<AggregatedEntry> comparator(StorageSort sort) {
		Comparator<AggregatedEntry> byName = Comparator
			.comparing((AggregatedEntry entry) -> entry.key().getHoverName().getString(), String.CASE_INSENSITIVE_ORDER)
			.thenComparing(entry -> itemId(entry.key()))
			.thenComparing(entry -> componentTieBreaker(entry.key()))
			.thenComparing(entry -> entry.count(), Comparator.reverseOrder());
		if (sort == StorageSort.COUNT_DESC) {
			return Comparator
				.comparingLong(AggregatedEntry::count)
				.reversed()
				.thenComparing(entry -> entry.key().getHoverName().getString(), String.CASE_INSENSITIVE_ORDER)
				.thenComparing(entry -> itemId(entry.key()))
				.thenComparing(entry -> componentTieBreaker(entry.key()));
		}
		return byName;
	}

	private static String itemId(ItemStack key) {
		Identifier id = BuiltInRegistries.ITEM.getKey(key.getItem());
		return id == null ? "" : id.toString();
	}

	private static String componentTieBreaker(ItemStack key) {
		return key.getComponents().stream()
			.map(Object::toString)
			.sorted()
			.collect(Collectors.joining(","));
	}
}
