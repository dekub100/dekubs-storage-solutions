package com.dekubs.dekubsstorage.client.compat;

import com.dekubs.dekubsstorage.menu.AbstractStorageMenu;
import com.dekubs.dekubsstorage.network.StorageHubStatePayload;
import java.util.List;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class ViewerCrafting {
	private ViewerCrafting() {
	}

	public static List<StorageHubStatePayload.GridEntry> storedEntries(AbstractStorageMenu menu) {
		if (menu == null) {
			return List.of();
		}
		return menu.clientViewerEntries();
	}

	public static boolean hasAvailable(AbstractStorageMenu menu, ItemStack wanted) {
		if (menu == null || wanted == null || wanted.isEmpty()) {
			return false;
		}
		for (int index = AbstractStorageMenu.PLAYER_SLOT_START;
			index < AbstractStorageMenu.PLAYER_SLOT_END && index < menu.slots.size();
			index++) {
			ItemStack stack = menu.slots.get(index).getItem();
			if (!stack.isEmpty() && Inventory.isUsableForCrafting(stack) && ItemStack.isSameItem(stack, wanted)) {
				return true;
			}
		}
		ItemStack carried = menu.getCarried();
		if (!carried.isEmpty() && Inventory.isUsableForCrafting(carried) && ItemStack.isSameItem(carried, wanted)) {
			return true;
		}
		for (Slot slot : menu.getInputGridSlots()) {
			ItemStack stack = slot.getItem();
			if (!stack.isEmpty() && Inventory.isUsableForCrafting(stack) && ItemStack.isSameItem(stack, wanted)) {
				return true;
			}
		}
		for (StorageHubStatePayload.GridEntry entry : storedEntries(menu)) {
			if (entry == null || entry.key() == null || entry.key().isEmpty() || entry.count() <= 0) {
				continue;
			}
			if (Inventory.isUsableForCrafting(entry.key()) && ItemStack.isSameItem(entry.key(), wanted)) {
				return true;
			}
		}
		return false;
	}
}
