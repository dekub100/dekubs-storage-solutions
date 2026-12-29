package com.dekubs.dekubsstorage.registry;

import com.dekubs.dekubsstorage.DekubsStorage;
import com.dekubs.dekubsstorage.menu.NetworkManagerMenu;
import com.dekubs.dekubsstorage.menu.StorageHubMenu;
import com.dekubs.dekubsstorage.menu.StorageHubOpenData;
import com.dekubs.dekubsstorage.menu.WirelessAccessPointMenu;
import com.dekubs.dekubsstorage.menu.WirelessAccessPointOpenData;
import com.dekubs.dekubsstorage.menu.WirelessTerminalMenu;
import com.dekubs.dekubsstorage.menu.WirelessTerminalOpenData;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;

public final class ModMenus {
	public static ExtendedMenuType<StorageHubMenu, StorageHubOpenData> STORAGE_HUB;
	public static ExtendedMenuType<WirelessTerminalMenu, WirelessTerminalOpenData> WIRELESS_TERMINAL;
	public static ExtendedMenuType<WirelessAccessPointMenu, WirelessAccessPointOpenData> WIRELESS_ACCESS_POINT;
	public static MenuType<NetworkManagerMenu> NETWORK_MANAGER;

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
		WIRELESS_TERMINAL = Registry.register(
			BuiltInRegistries.MENU,
			DekubsStorage.id("wireless_terminal"),
			new ExtendedMenuType<>(
				(containerId, inventory, data) -> new WirelessTerminalMenu(containerId, inventory, data),
				WirelessTerminalOpenData.STREAM_CODEC
			)
		);
		WIRELESS_ACCESS_POINT = Registry.register(
			BuiltInRegistries.MENU,
			DekubsStorage.id("wireless_access_point"),
			new ExtendedMenuType<>(
				(containerId, inventory, data) -> new WirelessAccessPointMenu(containerId, inventory, data),
				WirelessAccessPointOpenData.STREAM_CODEC
			)
		);
		NETWORK_MANAGER = Registry.register(
			BuiltInRegistries.MENU,
			DekubsStorage.id("network_manager"),
			new MenuType<>(NetworkManagerMenu::new, FeatureFlags.VANILLA_SET)
		);
	}
}
