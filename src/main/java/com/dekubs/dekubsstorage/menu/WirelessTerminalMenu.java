package com.dekubs.dekubsstorage.menu;

import com.dekubs.dekubsstorage.item.WirelessTerminalItem;
import com.dekubs.dekubsstorage.network.StorageError;
import com.dekubs.dekubsstorage.network.StorageHubStatePayload;
import com.dekubs.dekubsstorage.registry.ModMenus;
import com.dekubs.dekubsstorage.storage.DiskStore;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.anti_ad.mc.ipn.api.IPNIgnore;
import org.jspecify.annotations.Nullable;

@IPNIgnore
public class WirelessTerminalMenu extends AbstractStorageMenu {
	private static final int NO_OPEN_SLOT = -1;
	private final int openTerminalSlot;
	private final @Nullable ItemStack openTerminalStack;

	public WirelessTerminalMenu(int containerId, Inventory inventory, UUID networkId) {
		this(containerId, inventory, networkId, NO_OPEN_SLOT);
	}

	public WirelessTerminalMenu(int containerId, Inventory inventory, UUID networkId, int openTerminalSlot) {
		super(ModMenus.WIRELESS_TERMINAL, containerId, inventory, networkId);
		this.openTerminalSlot = openTerminalSlot;
		this.openTerminalStack = openTerminalSlot >= 0 ? inventory.getItem(openTerminalSlot) : null;
	}

	public WirelessTerminalMenu(int containerId, Inventory inventory, WirelessTerminalOpenData data) {
		this(containerId, inventory, data.networkId(), data.terminalSlot());
	}

	public int openTerminalSlot() {
		return this.openTerminalSlot;
	}

	@Override
	public boolean stillValid(Player player) {
		if (player.level().isClientSide()) {
			return true;
		}
		if (!(player.level() instanceof ServerLevel level)) {
			return false;
		}
		DiskStore store = DiskStore.get(level);
		return isValidState(store, this.networkId, player.getUUID(), this.openTerminalSlot, player.getInventory());
	}

	static boolean isValidState(
		DiskStore store,
		UUID networkId,
		UUID playerId,
		int openTerminalSlot,
		Inventory inventory
	) {
		if (WirelessTerminalItem.validateAccess(store, networkId, playerId) != StorageError.NONE) {
			return false;
		}
		if (openTerminalSlot >= 0) {
			ItemStack current = inventory.getItem(openTerminalSlot);
			return WirelessTerminalItem.isBoundTo(current, networkId);
		}
		return WirelessTerminalItem.carriesBoundTerminal(
			inventory.getNonEquipmentItems(),
			inventory.getItem(Inventory.SLOT_OFFHAND),
			networkId
		);
	}

	@Override
	protected int diskPageCount(DiskStore store) {
		return 1;
	}

	@Override
	protected List<StorageHubStatePayload.DiskBayEntry> buildDiskEntries(DiskStore store, int fromSlot, int toSlot) {
		return List.of();
	}

	@Override
	protected StorageError validateDeposit(Player player, ItemStack stack) {
		if (!WirelessTerminalItem.isBoundTo(stack, this.networkId)) {
			return StorageError.NONE;
		}
		return this.isOpenTerminal(stack) ? StorageError.TERMINAL_IN_USE : StorageError.NONE;
	}

	private boolean isOpenTerminal(ItemStack stack) {
		if (this.openTerminalStack == null) {
			return false;
		}
		if (stack == this.openTerminalStack) {
			return true;
		}
		if (this.openTerminalSlot >= 0
			&& this.inventory.getItem(this.openTerminalSlot) == this.openTerminalStack) {
			return false;
		}
		// The open terminal left its slot, so any matching terminal is treated as potentially open.
		return true;
	}
}
