package com.dekubs.dekubsstorage.registry;

import com.dekubs.dekubsstorage.DekubsStorage;
import com.dekubs.dekubsstorage.menu.StorageHubMenu;
import com.dekubs.dekubsstorage.menu.StorageHubOpenData;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

public final class ModMenus {
	public static ExtendedMenuType<StorageHubMenu, StorageHubOpenData> STORAGE_HUB;

	private static boolean registered;

	private ModMenus() {
	}

	public static void register() {
		if (registered) {
			return;
		}
		registered = true;
		STORAGE_HUB = Registry.register(
			BuiltInRegistries.MENU,
			DekubsStorage.id("storage_hub"),
			new ExtendedMenuType<>(
				(containerId, inventory, data) -> new StorageHubMenu(containerId, inventory, data),
				StorageHubOpenData.STREAM_CODEC
			)
		);
	}
}
