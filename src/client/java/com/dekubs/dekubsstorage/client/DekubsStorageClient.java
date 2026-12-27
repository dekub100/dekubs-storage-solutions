package com.dekubs.dekubsstorage.client;

import com.dekubs.dekubsstorage.client.screen.StorageHubScreen;
import com.dekubs.dekubsstorage.network.ActionResultPayload;
import com.dekubs.dekubsstorage.network.StorageHubStatePayload;
import com.dekubs.dekubsstorage.network.StorageViewerPagePayload;
import com.dekubs.dekubsstorage.registry.ModMenus;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.screens.MenuScreens;

public class DekubsStorageClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		MenuScreens.register(ModMenus.STORAGE_HUB, StorageHubScreen::new);
		ClientPlayNetworking.registerGlobalReceiver(StorageHubStatePayload.TYPE, (payload, context) -> {
			if (context.client().gui.screen() instanceof StorageHubScreen screen) {
				screen.acceptState(payload);
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(ActionResultPayload.TYPE, (payload, context) -> {
			if (context.client().gui.screen() instanceof StorageHubScreen screen) {
				screen.acceptActionResult(payload);
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(StorageViewerPagePayload.TYPE, (payload, context) -> {
			if (context.client().gui.screen() instanceof StorageHubScreen screen) {
				screen.acceptViewerPage(payload);
			}
		});
	}
}
