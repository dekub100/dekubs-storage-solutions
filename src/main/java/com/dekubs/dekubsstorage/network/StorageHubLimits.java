package com.dekubs.dekubsstorage.network;

import net.minecraft.world.item.Item;

public final class StorageHubLimits {
	public static final int GRID_COLUMNS = 9;
	public static final int GRID_ROWS = 8;
	public static final int GRID_PAGE_SIZE = GRID_COLUMNS * GRID_ROWS;
	public static final int DISK_BAY_COLUMNS = 2;
	public static final int DISK_BAY_ROWS = 9;
	public static final int DISK_BAY_PAGE_SIZE = DISK_BAY_COLUMNS * DISK_BAY_ROWS;
	public static final int MAX_QUERY_LENGTH = 64;
	public static final int MIN_TAKE_AMOUNT = 1;
	public static final int MAX_TAKE_AMOUNT = Item.ABSOLUTE_MAX_STACK_SIZE;
	public static final StorageSort DEFAULT_SORT = StorageSort.NAME_ASC;
	public static final int DEFAULT_GRID_PAGE = 0;
	public static final int DEFAULT_DISK_PAGE = 0;

	private StorageHubLimits() {
	}
}
