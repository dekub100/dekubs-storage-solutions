package com.dekubs.dekubsstorage.network;

import net.minecraft.world.item.Item;

public final class StorageHubLimits {
	public static final int GRID_COLUMNS = 9;
	public static final int GRID_ROWS = 8;
	public static final int GRID_PAGE_SIZE = GRID_COLUMNS * GRID_ROWS;
	public static final int GRID_CHUNK_SIZE = GRID_COLUMNS * GRID_ROWS;
	public static final int GRID_SCROLL_ROWS = 1;
	public static final int SCROLLBAR_THUMB_HEIGHT = 15;
	public static final int DISK_BAY_COLUMNS = 2;
	public static final int DISK_BAY_ROWS = 9;
	public static final int DISK_BAY_PAGE_SIZE = DISK_BAY_COLUMNS * DISK_BAY_ROWS;
	public static final int MAX_QUERY_LENGTH = 64;
	public static final int DEFAULT_MAX_SHARE_ENTRIES = 64;
	public static final int HARD_MAX_SHARE_ENTRIES = 256;
	public static final int MAX_PLAYER_NAME_LENGTH = 16;
	public static final int MAX_SHARE_NAME_LENGTH = 64;
	public static final int MAX_NETWORK_NAME_LENGTH = 32;
	public static final int MAX_SYNCED_NETWORK_NAMES = 512;
	public static final int PICKER_PAGE_SIZE = 8;
	public static final int MANAGER_PAGE_SIZE = 8;
	public static final int MANAGER_ENDPOINT_PAGE_SIZE = 5;
	public static final int MAX_ROLE_LENGTH = 16;
	public static final int MAX_HUB_DISK_ENTRIES = DISK_BAY_PAGE_SIZE;
	public static final int MAIN_INVENTORY_START = 9;
	public static final int MAIN_INVENTORY_SIZE = 27;
	public static final int MIN_TAKE_AMOUNT = 1;
	public static final int MAX_TAKE_AMOUNT = Item.ABSOLUTE_MAX_STACK_SIZE;
	public static final StorageSort DEFAULT_SORT = StorageSort.NAME_ASC;
	public static final int DEFAULT_GRID_PAGE = 0;
	public static final int DEFAULT_DISK_PAGE = 0;

	private StorageHubLimits() {
	}

	public static int totalDiskPages(int highestOccupiedSlot) {
		if (highestOccupiedSlot < 0) {
			return 1;
		}
		return highestOccupiedSlot / DISK_BAY_PAGE_SIZE + 2;
	}

	public static long allowedDiskSlotCount(int highestOccupiedSlot) {
		return (long) totalDiskPages(highestOccupiedSlot) * DISK_BAY_PAGE_SIZE;
	}

	public static boolean isValidDiskSlot(int slot, int highestOccupiedSlot) {
		return slot >= 0 && (long) slot < allowedDiskSlotCount(highestOccupiedSlot);
	}
}
