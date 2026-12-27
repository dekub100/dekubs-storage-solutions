package com.dekubs.dekubsstorage.menu;

import com.dekubs.dekubsstorage.block.StorageHubBlockEntity;
import com.dekubs.dekubsstorage.network.ActionResultPayload;
import com.dekubs.dekubsstorage.network.DepositCarriedPayload;
import com.dekubs.dekubsstorage.network.FillRecipePayload;
import com.dekubs.dekubsstorage.network.InstallDiskPayload;
import com.dekubs.dekubsstorage.network.RemoveDiskPayload;
import com.dekubs.dekubsstorage.network.StorageError;
import com.dekubs.dekubsstorage.network.StorageHubLimits;
import com.dekubs.dekubsstorage.network.StorageHubStatePayload;
import com.dekubs.dekubsstorage.network.StorageSort;
import com.dekubs.dekubsstorage.network.StorageStateRequestPayload;
import com.dekubs.dekubsstorage.network.StorageViewerPagePayload;
import com.dekubs.dekubsstorage.network.StorageViewerRequestPayload;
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
import java.util.Map;
import java.util.Optional;
import java.util.SortedMap;
import java.util.UUID;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.StackedItemContents;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.inventory.RecipeBookMenu;
import net.minecraft.world.inventory.RecipeBookType;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import org.anti_ad.mc.ipn.api.IPNIgnore;
import org.jspecify.annotations.Nullable;

@IPNIgnore
public class StorageHubMenu extends AbstractCraftingMenu {
	public static final int RESULT_SLOT = 0;
	public static final int CRAFT_SLOT_START = 1;
	public static final int CRAFT_SLOT_COUNT = 9;
	public static final int CRAFT_SLOT_END = CRAFT_SLOT_START + CRAFT_SLOT_COUNT;
	public static final int PLAYER_SLOTS = 36;
	public static final int PLAYER_SLOT_START = CRAFT_SLOT_END;
	public static final int PLAYER_SLOT_END = PLAYER_SLOT_START + PLAYER_SLOTS;
	public static final int INVENTORY_LEFT = 196;
	public static final int INVENTORY_TOP = 274;
	public static final int CRAFT_GRID_LEFT = 16;
	public static final int CRAFT_GRID_TOP = 234;
	public static final int CRAFT_RESULT_LEFT = 96;
	public static final int CRAFT_RESULT_TOP = 252;
	private static final int MAX_VIEWER_PAGE = 4096;

	private final @Nullable StorageHubBlockEntity hub;
	private final BlockPos pos;
	private final UUID networkId;
	private final Inventory inventory;
	private List<StorageHubStatePayload.GridEntry> clientViewerEntries = List.of();
	private boolean suppressResultUpdate;

	private int lastStateRequestId;
	private String currentQuery = "";
	private int currentGridPage = StorageHubLimits.DEFAULT_GRID_PAGE;
	private int currentDiskPage = StorageHubLimits.DEFAULT_DISK_PAGE;
	private StorageSort currentSort = StorageHubLimits.DEFAULT_SORT;

	public StorageHubMenu(int containerId, Inventory inventory, StorageHubBlockEntity hub) {
		super(ModMenus.STORAGE_HUB, containerId, 3, 3);
		this.hub = hub;
		this.pos = hub.getBlockPos();
		this.networkId = hub.ensureNetworkId();
		this.inventory = inventory;
		this.addCraftingGridSlots(inventory);
	}

	public StorageHubMenu(int containerId, Inventory inventory, StorageHubOpenData data) {
		super(ModMenus.STORAGE_HUB, containerId, 3, 3);
		this.hub = null;
		this.pos = data.pos();
		this.networkId = data.networkId();
		this.inventory = inventory;
		this.addCraftingGridSlots(inventory);
	}

	private void addCraftingGridSlots(Inventory inventory) {
		this.addSlot(new CraftingResultSlot(inventory.player, CRAFT_RESULT_LEFT, CRAFT_RESULT_TOP));
		this.addCraftingGridSlots(CRAFT_GRID_LEFT, CRAFT_GRID_TOP);
		this.addStandardInventorySlots(inventory, INVENTORY_LEFT, INVENTORY_TOP);
	}

	@Override
	public Slot getResultSlot() {
		return this.slots.get(RESULT_SLOT);
	}

	@Override
	public List<Slot> getInputGridSlots() {
		return this.slots.subList(CRAFT_SLOT_START, CRAFT_SLOT_END);
	}

	@Override
	public RecipeBookType getRecipeBookType() {
		return RecipeBookType.CRAFTING;
	}

	@Override
	protected Player owner() {
		return this.inventory.player;
	}

	public List<StorageHubStatePayload.GridEntry> clientViewerEntries() {
		return this.clientViewerEntries;
	}

	public void setClientViewerEntries(List<StorageHubStatePayload.GridEntry> entries) {
		this.clientViewerEntries = entries == null ? List.of() : List.copyOf(entries);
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
		if (!player.level().isClientSide()) {
			this.suppressResultUpdate = true;
			this.clearContainer(player, this.craftSlots);
			this.resultSlots.clearContent();
			this.suppressResultUpdate = false;
		}
	}

	@Override
	public void slotsChanged(Container container) {
		if (container != this.craftSlots || this.suppressResultUpdate) {
			return;
		}
		if (this.owner().level() instanceof ServerLevel serverLevel) {
			this.updateCraftResult(serverLevel, null);
		}
	}

	private void updateCraftResult(ServerLevel level, @Nullable RecipeHolder<CraftingRecipe> recipeHint) {
		if (!(this.owner() instanceof ServerPlayer serverPlayer)) {
			return;
		}
		CraftingInput input = this.craftSlots.asCraftInput();
		Optional<RecipeHolder<CraftingRecipe>> maybeRecipe = level.getServer()
			.getRecipeManager()
			.getRecipeFor(RecipeType.CRAFTING, input, level, recipeHint);
		ItemStack result = ItemStack.EMPTY;
		if (maybeRecipe.isPresent()) {
			RecipeHolder<CraftingRecipe> holder = maybeRecipe.get();
			if (this.resultSlots.setRecipeUsed(serverPlayer, holder)) {
				ItemStack assembled = holder.value().assemble(input);
				if (assembled.isItemEnabled(level.enabledFeatures())) {
					result = assembled;
				}
			}
		}
		this.resultSlots.setItem(0, result);
		this.setRemoteSlot(RESULT_SLOT, result);
		serverPlayer.connection.send(new ClientboundContainerSetSlotPacket(
			this.containerId,
			this.incrementStateId(),
			RESULT_SLOT,
			result
		));
	}

	@Override
	public void fillCraftSlotsStackedContents(StackedItemContents stackedContents) {
		super.fillCraftSlotsStackedContents(stackedContents);
		for (StorageHubStatePayload.GridEntry entry : this.clientViewerEntries) {
			if (entry == null || entry.key() == null || entry.key().isEmpty() || entry.count() <= 0) {
				continue;
			}
			ItemStack key = entry.key().copyWithCount(1);
			int maxStack = Math.max(1, key.getMaxStackSize());
			long remaining = Math.min(entry.count(), 9L * maxStack);
			while (remaining > 0L) {
				int part = (int) Math.min(remaining, maxStack);
				stackedContents.accountStack(key.copyWithCount(part));
				remaining -= part;
			}
		}
	}

	@Override
	public RecipeBookMenu.PostPlaceAction handlePlacement(
		boolean useMaxItems,
		boolean allowDroppingItemsToClear,
		RecipeHolder<?> recipe,
		ServerLevel level,
		Inventory inventory
	) {
		if (this.hub == null || !(this.owner() instanceof ServerPlayer serverPlayer) || !this.stillValid(serverPlayer)) {
			return RecipeBookMenu.PostPlaceAction.NOTHING;
		}
		StorageError result = this.fillCraftingGrid(serverPlayer, level, recipe, useMaxItems);
		if (result == StorageError.NONE) {
			return RecipeBookMenu.PostPlaceAction.NOTHING;
		}
		if (result == StorageError.MISSING_INGREDIENTS) {
			return RecipeBookMenu.PostPlaceAction.PLACE_GHOST_RECIPE;
		}
		return RecipeBookMenu.PostPlaceAction.NOTHING;
	}

	public void handleFillRecipe(ServerPlayer player, FillRecipePayload payload) {
		if (!this.networkId.equals(payload.networkId()) || !this.stillValid(player) || this.hub == null) {
			return;
		}
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		Identifier recipeId = payload.recipeId();
		if (recipeId == null) {
			this.sendActionResult(player, false, StorageError.INVALID_REQUEST);
			return;
		}
		StorageError result = this.fillCraftingGrid(player, level, recipeId, payload.maxCraft());
		this.sendActionResult(player, result == StorageError.NONE, result);
		if (result != StorageError.NONE) {
			this.pushState(player);
		}
	}

	private StorageError fillCraftingGrid(ServerPlayer player, ServerLevel level, Identifier recipeId, boolean maxCraft) {
		if (recipeId == null) {
			return StorageError.INVALID_REQUEST;
		}
		ResourceKey<Recipe<?>> key = ResourceKey.create(Registries.RECIPE, recipeId);
		Optional<RecipeHolder<?>> maybeRecipe = level.getServer().getRecipeManager().byKey(key);
		if (maybeRecipe.isEmpty()) {
			return StorageError.RECIPE_NOT_FOUND;
		}
		return this.fillCraftingGrid(player, level, maybeRecipe.get(), maxCraft);
	}

	private StorageError fillCraftingGrid(ServerPlayer player, ServerLevel level, RecipeHolder<?> holder, boolean maxCraft) {
		if (this.hub == null || holder == null || !(holder.value() instanceof CraftingRecipe)) {
			return StorageError.RECIPE_NOT_FOUND;
		}
		Recipe<?> recipe = holder.value();
		PlacementInfo placement = recipe.placementInfo();
		if (recipe.isSpecial() || placement.isImpossibleToPlace()) {
			return StorageError.RECIPE_NOT_FOUND;
		}
		DiskStore store = DiskStore.get(level);
		List<AggregatedEntry> aggregate = store.aggregate(this.networkId, this.hub.getInstalledDisks());
		List<ItemStack> playerItems = player.getInventory().getNonEquipmentItems();
		CraftingFillPlanner.Plan plan = CraftingFillPlanner.plan(recipe, aggregate, playerItems, maxCraft);
		if (plan == null) {
			return StorageError.MISSING_INGREDIENTS;
		}
		this.suppressResultUpdate = true;
		try {
			List<ItemStack> pulled = new ArrayList<>(plan.pulls().size());
			for (CraftingFillPlanner.SourcePull pull : plan.pulls()) {
				if (pull.fromNetwork()) {
					int taken = store.take(this.networkId, this.hub.getInstalledDisks(), pull.stack(), pull.amount());
					if (taken != pull.amount()) {
						if (taken > 0) {
							pulled.add(pull.stack().copyWithCount(taken));
						}
						return this.restorePulledItems(player, pulled);
					}
					pulled.add(pull.stack().copyWithCount(pull.amount()));
				} else {
					ItemStack removed = player.getInventory().removeItem(pull.inventorySlot(), pull.amount());
					if (removed.getCount() != pull.amount()) {
						if (!removed.isEmpty()) {
							pulled.add(removed);
						}
						return this.restorePulledItems(player, pulled);
					}
					pulled.add(removed);
				}
			}
			List<ItemStack> oldGrid = new ArrayList<>(CraftingFillPlanner.GRID_WIDTH * CraftingFillPlanner.GRID_HEIGHT);
			for (int index = 0; index < CraftingFillPlanner.GRID_WIDTH * CraftingFillPlanner.GRID_HEIGHT; index++) {
				oldGrid.add(this.craftSlots.removeItemNoUpdate(index));
			}
			ItemStack[] newGrid = new ItemStack[CraftingFillPlanner.GRID_WIDTH * CraftingFillPlanner.GRID_HEIGHT];
			for (int index = 0; index < newGrid.length; index++) {
				newGrid[index] = ItemStack.EMPTY;
			}
			for (int index = 0; index < plan.gridStacks().size() && index < newGrid.length; index++) {
				ItemStack stack = plan.gridStacks().get(index);
				if (stack != null && !stack.isEmpty()) {
					newGrid[index] = stack.copy();
				}
			}
			for (ItemStack old : oldGrid) {
				if (!old.isEmpty()) {
					this.distributeCraftingRemainder(player, old);
				}
			}
			for (int index = 0; index < newGrid.length; index++) {
				this.craftSlots.setItem(index, newGrid[index]);
			}
			this.hub.setChanged();
			return StorageError.NONE;
		} finally {
			this.suppressResultUpdate = false;
			RecipeHolder<CraftingRecipe> hint = null;
			if (holder.value() instanceof CraftingRecipe craftingRecipe) {
				@SuppressWarnings("unchecked")
				RecipeHolder<CraftingRecipe> typed = (RecipeHolder<CraftingRecipe>) (RecipeHolder<?>) holder;
				hint = typed;
			}
			if (hint != null) {
				this.updateCraftResult(level, hint);
			} else {
				this.updateCraftResult(level, null);
			}
			this.broadcastChanges();
			this.pushState(player);
		}
	}

	public void handleViewerRequest(ServerPlayer player, StorageViewerRequestPayload payload) {
		if (!this.networkId.equals(payload.networkId()) || !this.stillValid(player) || this.hub == null) {
			return;
		}
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		int page = payload.page();
		if (page < 0 || page > MAX_VIEWER_PAGE) {
			this.sendActionResult(player, false, StorageError.INVALID_REQUEST);
			return;
		}
		DiskStore store = DiskStore.get(level);
		List<AggregatedEntry> sorted = filterAndSort(
			store.aggregate(this.networkId, this.hub.getInstalledDisks()),
			"",
			StorageSort.NAME_ASC
		);
		int totalEntries = sorted.size();
		int totalPages = totalPages(totalEntries, StorageHubLimits.GRID_PAGE_SIZE);
		if (page >= totalPages) {
			return;
		}
		int from = page * StorageHubLimits.GRID_PAGE_SIZE;
		int to = Math.min(from + StorageHubLimits.GRID_PAGE_SIZE, totalEntries);
		List<StorageHubStatePayload.GridEntry> entries = new ArrayList<>(to - from);
		for (AggregatedEntry entry : sorted.subList(from, to)) {
			entries.add(new StorageHubStatePayload.GridEntry(entry.key().copyWithCount(1), entry.count()));
		}
		NetworkSummary summary = store.summary(this.networkId, this.hub.getInstalledDisks());
		ServerPlayNetworking.send(player, new StorageViewerPagePayload(
			this.networkId,
			payload.requestId(),
			page,
			totalPages,
			totalEntries,
			summary.stored(),
			summary.capacity(),
			entries
		));
	}

	private StorageError restorePulledItems(Player player, List<ItemStack> pulled) {
		for (ItemStack stack : pulled) {
			if (stack != null && !stack.isEmpty()) {
				this.distributeCraftingRemainder(player, stack);
			}
		}
		return StorageError.INVALID_REQUEST;
	}

	private boolean distributeCraftingRemainder(Player player, ItemStack remainder) {
		if (remainder == null || remainder.isEmpty()) {
			return false;
		}
		boolean networkChanged = false;
		if (this.hub != null && !this.hub.getInstalledDisks().isEmpty() && player.level() instanceof ServerLevel level) {
			DiskStore store = DiskStore.get(level);
			int accepted = store.deposit(this.networkId, this.hub.getInstalledDisks(), remainder, remainder.getCount());
			if (accepted > 0) {
				remainder.shrink(accepted);
				this.hub.setChanged();
				networkChanged = true;
			}
		}
		if (!remainder.isEmpty()) {
			if (!player.getInventory().add(remainder)) {
				player.drop(remainder, false, Prediction.PREDICTED);
			}
		}
		return networkChanged;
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
		ServerPlayNetworking.send(player, this.buildState(store, this.hub));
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
		int requested = clampTakeAmount(payload.amount(), serverKey.getMaxStackSize(), match.count());
		int effectiveAmount = Math.min(requested, inventoryCapacityFor(player.getInventory(), serverKey));
		if (effectiveAmount <= 0) {
			this.sendActionResult(player, false, StorageError.INVENTORY_FULL);
			return;
		}
		int taken = store.take(this.networkId, this.hub.getInstalledDisks(), serverKey, effectiveAmount);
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
		if (this.hub.getInstalledDisks().isEmpty()) {
			this.sendActionResult(player, false, StorageError.NO_DISKS);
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

	public void handleInstallDisk(ServerPlayer player, InstallDiskPayload payload) {
		if (!this.networkId.equals(payload.networkId()) || !this.stillValid(player) || this.hub == null) {
			return;
		}
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		int slot = payload.slot();
		if (!StorageHubLimits.isValidDiskSlot(slot, this.hub.highestInstalledSlot())) {
			this.sendActionResult(player, false, StorageError.INVALID_REQUEST);
			this.pushState(player);
			return;
		}
		ItemStack carried = this.getCarried();
		if (!DiskTiers.isDiskItem(carried)) {
			this.sendActionResult(player, false, StorageError.INVALID_DISK);
			return;
		}
		DiskStore store = DiskStore.get(level);
		ItemStack existing = this.hub.getInstalledDiskAt(slot);
		ItemStack diskCopy = carried.copyWithCount(1);
		DiskStore.InstallResult result = store.installDisk(this.networkId, diskCopy);
		if (result != DiskStore.InstallResult.SUCCESS) {
			this.sendActionResult(player, false, mapInstallError(result));
			return;
		}
		if (existing != null) {
			ItemStack removed = this.hub.removeInstalledDiskAt(slot);
			if (removed == null) {
				UUID newDiskId = diskCopy.get(ModComponents.DISK_ID);
				if (newDiskId != null) {
					store.removeDisk(this.networkId, newDiskId);
				}
				this.sendActionResult(player, false, StorageError.INVALID_REQUEST);
				this.pushState(player);
				return;
			}
			UUID removedId = removed.get(ModComponents.DISK_ID);
			if (removedId != null) {
				store.removeDisk(this.networkId, removedId);
			}
			store.refreshSummary(removed);
			this.hub.installDiskAt(slot, diskCopy);
			this.setCarried(removed.copyWithCount(1));
		} else {
			this.hub.installDiskAt(slot, diskCopy);
			this.setCarried(ItemStack.EMPTY);
		}
		this.hub.setChanged();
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
		if (mode == TakeMode.QUICK_MOVE) {
			player.getInventory().placeItemBackInInventory(removed, true, Prediction.SERVER_ONLY);
		} else {
			this.setCarried(removed.copyWithCount(1));
		}
		this.hub.setChanged();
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
		if (slotIndex < 0 || slotIndex >= this.slots.size() || slotIndex >= PLAYER_SLOT_END) {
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
		if (slotIndex == RESULT_SLOT) {
			return this.quickMoveResultSlot(serverPlayer, slot);
		}
		if (slotIndex >= CRAFT_SLOT_START && slotIndex < CRAFT_SLOT_END) {
			this.quickMoveCraftSlot(serverPlayer, slot, hub, level);
			return ItemStack.EMPTY;
		}
		ItemStack slotStack = slot.getItem();
		DiskStore store = DiskStore.get(level);
		if (isInvalidDiskCount(slotStack)) {
			this.sendActionResult(serverPlayer, false, StorageError.INVALID_DISK);
			return ItemStack.EMPTY;
		}
		if (DiskTiers.isDiskItem(slotStack)) {
			int targetSlot = hub.firstFreeSlot();
			if (!StorageHubLimits.isValidDiskSlot(targetSlot, hub.highestInstalledSlot())) {
				this.sendActionResult(serverPlayer, false, StorageError.INVALID_REQUEST);
				return ItemStack.EMPTY;
			}
			ItemStack diskCopy = slotStack.copyWithCount(1);
			DiskStore.InstallResult result = store.installDisk(this.networkId, diskCopy);
			if (result == DiskStore.InstallResult.SUCCESS) {
				if (hub.installDiskAt(targetSlot, diskCopy)) {
					slot.remove(1);
					slot.setChanged();
					this.pushState(serverPlayer);
				} else {
					UUID diskId = diskCopy.get(ModComponents.DISK_ID);
					if (diskId != null) {
						store.removeDisk(this.networkId, diskId);
					}
					this.sendActionResult(serverPlayer, false, StorageError.INVALID_REQUEST);
				}
			} else {
				this.sendActionResult(serverPlayer, false, mapInstallError(result));
			}
			return ItemStack.EMPTY;
		}
		if (hub.getInstalledDisks().isEmpty()) {
			this.sendActionResult(serverPlayer, false, StorageError.NO_DISKS);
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

	private ItemStack quickMoveResultSlot(ServerPlayer player, Slot slot) {
		ItemStack stack = slot.getItem();
		ItemStack clicked = stack.copy();
		if (!this.moveItemStackTo(stack, PLAYER_SLOT_START, PLAYER_SLOT_END, true)) {
			return ItemStack.EMPTY;
		}
		slot.onQuickCraft(stack, clicked);
		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY, clicked);
		} else {
			slot.setChanged();
		}
		if (stack.getCount() == clicked.getCount()) {
			return ItemStack.EMPTY;
		}
		slot.onTake(player, stack);
		return clicked;
	}

	private void quickMoveCraftSlot(ServerPlayer player, Slot slot, StorageHubBlockEntity hub, ServerLevel level) {
		ItemStack slotStack = slot.getItem();
		if (slotStack.isEmpty()) {
			return;
		}
		if (isInvalidDiskCount(slotStack)) {
			this.sendActionResult(player, false, StorageError.INVALID_DISK);
			return;
		}
		DiskStore store = DiskStore.get(level);
		boolean movedAny = false;
		if (!hub.getInstalledDisks().isEmpty()) {
			int accepted = store.deposit(this.networkId, hub.getInstalledDisks(), slotStack, slotStack.getCount());
			if (accepted > 0) {
				slot.remove(accepted);
				hub.setChanged();
				movedAny = true;
			}
		}
		ItemStack remaining = slot.getItem();
		if (!remaining.isEmpty()) {
			ItemStack original = remaining.copy();
			if (this.moveItemStackTo(remaining, PLAYER_SLOT_START, PLAYER_SLOT_END, false)) {
				movedAny = true;
			}
			if (remaining.isEmpty()) {
				slot.setByPlayer(ItemStack.EMPTY, original);
			} else {
				slot.setChanged();
			}
		}
		if (movedAny) {
			this.pushState(player);
		}
	}

	@Override
	public boolean canTakeItemForPickAll(ItemStack carried, Slot target) {
		return target.container != this.resultSlots && super.canTakeItemForPickAll(carried, target);
	}

	private final class CraftingResultSlot extends ResultSlot {
		private CraftingResultSlot(Player player, int x, int y) {
			super(player, StorageHubMenu.this.craftSlots, StorageHubMenu.this.resultSlots, 0, x, y);
		}

		@Override
		public void onTake(Player player, ItemStack carried) {
			this.checkTakeAchievements(carried);
			StorageHubMenu menu = StorageHubMenu.this;
			CraftingInput.Positioned positioned = menu.craftSlots.asPositionedCraftInput();
			CraftingInput input = positioned.input();
			NonNullList<ItemStack> remaining = this.remainingItems(input, player.level());
			boolean networkChanged = false;
			for (int y = 0; y < input.height(); y++) {
				for (int x = 0; x < input.width(); x++) {
					int slot = x + positioned.left() + (y + positioned.top()) * menu.craftSlots.getWidth();
					ItemStack itemStack = menu.craftSlots.getItem(slot);
					ItemStack replacement = remaining.get(x + y * input.width());
					if (!itemStack.isEmpty()) {
						menu.craftSlots.removeItem(slot, 1);
					}
					if (!replacement.isEmpty()) {
						networkChanged |= menu.distributeCraftingRemainder(player, replacement);
					}
				}
			}
			if (networkChanged && menu.hub != null) {
				menu.hub.setChanged();
			}
			if (player instanceof ServerPlayer serverPlayer) {
				menu.pushState(serverPlayer);
			}
		}

		private NonNullList<ItemStack> remainingItems(CraftingInput input, Level level) {
			if (level instanceof ServerLevel serverLevel) {
				return serverLevel.recipeAccess()
					.getRecipeFor(RecipeType.CRAFTING, input, serverLevel)
					.map(holder -> holder.value().getRemainingItems(input))
					.orElseGet(() -> copyAllInputItems(input));
			}
			return CraftingRecipe.defaultCraftingReminder(input);
		}

		private static NonNullList<ItemStack> copyAllInputItems(CraftingInput input) {
			NonNullList<ItemStack> result = NonNullList.withSize(input.size(), ItemStack.EMPTY);
			for (int slot = 0; slot < result.size(); slot++) {
				result.set(slot, input.getItem(slot));
			}
			return result;
		}
	}

	private void pushState(ServerPlayer player) {
		if (this.hub == null || !(player.level() instanceof ServerLevel level)) {
			return;
		}
		ServerPlayNetworking.send(player, this.buildState(DiskStore.get(level), this.hub));
	}

	private StorageHubStatePayload buildState(DiskStore store, StorageHubBlockEntity hub) {
		List<ItemStack> installedDisks = hub.getInstalledDisks();
		List<AggregatedEntry> filtered = filterAndSort(
			store.aggregate(this.networkId, installedDisks),
			this.currentQuery,
			this.currentSort
		);
		NetworkSummary summary = store.summary(this.networkId, installedDisks);
		int totalEntries = filtered.size();
		int diskPages = StorageHubLimits.totalDiskPages(hub.highestInstalledSlot());
		this.currentGridPage = clampPage(this.currentGridPage, totalEntries, StorageHubLimits.GRID_PAGE_SIZE);
		this.currentDiskPage = Math.max(0, Math.min(this.currentDiskPage, diskPages - 1));

		int entryFrom = Math.min(this.currentGridPage * StorageHubLimits.GRID_PAGE_SIZE, totalEntries);
		int entryTo = Math.min(entryFrom + StorageHubLimits.GRID_PAGE_SIZE, totalEntries);
		List<StorageHubStatePayload.GridEntry> gridEntries = new ArrayList<>(entryTo - entryFrom);
		for (AggregatedEntry entry : filtered.subList(entryFrom, entryTo)) {
			gridEntries.add(new StorageHubStatePayload.GridEntry(entry.key().copyWithCount(1), entry.count()));
		}

		int diskFromSlot = this.currentDiskPage * StorageHubLimits.DISK_BAY_PAGE_SIZE;
		int diskToSlot = diskFromSlot + StorageHubLimits.DISK_BAY_PAGE_SIZE;
		SortedMap<Integer, ItemStack> installedSlots = hub.getInstalledDiskSlots();
		List<StorageHubStatePayload.DiskBayEntry> diskEntries = new ArrayList<>(StorageHubLimits.DISK_BAY_PAGE_SIZE);
		for (Map.Entry<Integer, ItemStack> slotEntry : installedSlots.entrySet()) {
			int slot = slotEntry.getKey();
			if (slot < diskFromSlot || slot >= diskToSlot) {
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

		return new StorageHubStatePayload(
			this.networkId,
			this.lastStateRequestId,
			this.currentQuery,
			this.currentSort,
			this.currentGridPage,
			this.currentDiskPage,
			diskPages,
			totalEntries,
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

	static int inventoryCapacityFor(Inventory inventory, ItemStack stack) {
		return inventoryCapacityFor(stack, inventory.getNonEquipmentItems(), inventory.getItem(Inventory.SLOT_OFFHAND));
	}

	static int inventoryCapacityFor(ItemStack stack, List<ItemStack> mainItems, @Nullable ItemStack offhand) {
		if (stack == null || stack.isEmpty() || mainItems == null) {
			return 0;
		}
		int maxStackSize = stack.getMaxStackSize();
		boolean stackable = stack.isStackable();
		int capacity = 0;
		for (ItemStack slotStack : mainItems) {
			if (slotStack == null || slotStack.isEmpty()) {
				capacity += maxStackSize;
			} else if (stackable && ItemStack.isSameItemSameComponents(slotStack, stack)) {
				capacity += Math.max(0, maxStackSize - slotStack.getCount());
			}
		}
		if (stackable && offhand != null && !offhand.isEmpty() && ItemStack.isSameItemSameComponents(offhand, stack)) {
			capacity += Math.max(0, maxStackSize - offhand.getCount());
		}
		return capacity;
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
