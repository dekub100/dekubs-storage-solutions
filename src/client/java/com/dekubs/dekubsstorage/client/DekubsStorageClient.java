package com.dekubs.dekubsstorage.client;

import com.dekubs.dekubsstorage.client.screen.AbstractStorageScreen;
import com.dekubs.dekubsstorage.client.screen.ShareManagementScreen;
import com.dekubs.dekubsstorage.client.screen.StorageHubScreen;
import com.dekubs.dekubsstorage.client.screen.WirelessAccessPointScreen;
import com.dekubs.dekubsstorage.client.screen.WirelessTerminalScreen;
import com.dekubs.dekubsstorage.item.WirelessAccessPointItem;
import com.dekubs.dekubsstorage.item.WirelessTerminalItem;
import com.dekubs.dekubsstorage.network.ActionResultPayload;
import com.dekubs.dekubsstorage.network.NetworkNamesPayload;
import com.dekubs.dekubsstorage.network.ShareListPayload;
import com.dekubs.dekubsstorage.network.StorageHubStatePayload;
import com.dekubs.dekubsstorage.network.StorageViewerPagePayload;
import com.dekubs.dekubsstorage.registry.ModComponents;
import com.dekubs.dekubsstorage.registry.ModMenus;
import java.util.UUID;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public class DekubsStorageClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		MenuScreens.register(ModMenus.STORAGE_HUB, StorageHubScreen::new);
		MenuScreens.register(ModMenus.WIRELESS_TERMINAL, WirelessTerminalScreen::new);
		MenuScreens.register(ModMenus.WIRELESS_ACCESS_POINT, WirelessAccessPointScreen::new);
		ClientPlayNetworking.registerGlobalReceiver(StorageHubStatePayload.TYPE, (payload, context) -> {
			if (context.client().gui.screen() instanceof AbstractStorageScreen<?> screen) {
				screen.acceptState(payload);
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(ActionResultPayload.TYPE, (payload, context) -> {
			if (context.client().gui.screen() instanceof AbstractStorageScreen<?> screen) {
				screen.acceptActionResult(payload);
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(StorageViewerPagePayload.TYPE, (payload, context) -> {
			if (context.client().gui.screen() instanceof AbstractStorageScreen<?> screen) {
				screen.acceptViewerPage(payload);
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(ShareListPayload.TYPE, (payload, context) -> {
			if (context.client().gui.screen() instanceof ShareManagementScreen screen) {
				screen.acceptShareList(payload);
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(NetworkNamesPayload.TYPE, (payload, context) -> {
			NetworkNameCache.replace(payload);
		});
		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
			String keyPrefix;
			if (stack.getItem() instanceof WirelessTerminalItem) {
				keyPrefix = "tooltip.dekubs_storage.wireless_terminal";
			} else if (stack.getItem() instanceof WirelessAccessPointItem) {
				keyPrefix = "tooltip.dekubs_storage.wireless_access_point";
			} else {
				return;
			}
			UUID boundNetwork = stack.get(ModComponents.BOUND_NETWORK);
			if (boundNetwork == null) {
				lines.add(Component.translatable(keyPrefix + ".unconnected").withStyle(ChatFormatting.GRAY));
				lines.add(Component.translatable(keyPrefix + ".hint").withStyle(ChatFormatting.DARK_GRAY));
				return;
			}
			String cachedName = stack.get(ModComponents.BOUND_NETWORK_NAME);
			Component networkName = NetworkNameCache.displayName(boundNetwork, cachedName);
			lines.add(Component.translatable(keyPrefix + ".connected", networkName).withStyle(ChatFormatting.GRAY));
		});
	}
}
