package com.dekubs.dekubsstorage.client;

import com.dekubs.dekubsstorage.DekubsStorage;
import com.dekubs.dekubsstorage.client.screen.AbstractStorageScreen;
import com.dekubs.dekubsstorage.client.screen.ConfigScreen;
import com.dekubs.dekubsstorage.client.screen.NetworkEndpointsScreen;
import com.dekubs.dekubsstorage.client.screen.NetworkManagerScreen;
import com.dekubs.dekubsstorage.client.sound.SoundCuePlayer;
import com.dekubs.dekubsstorage.client.screen.NetworkPickerScreen;
import com.dekubs.dekubsstorage.client.screen.ShareManagementScreen;
import com.dekubs.dekubsstorage.client.screen.StorageHubScreen;
import com.dekubs.dekubsstorage.client.screen.WirelessAccessPointScreen;
import com.dekubs.dekubsstorage.client.screen.WirelessTerminalScreen;
import com.dekubs.dekubsstorage.item.WirelessTerminalItem;
import com.dekubs.dekubsstorage.network.AccessPointFilterPayload;
import com.dekubs.dekubsstorage.network.ActionResultPayload;
import com.dekubs.dekubsstorage.network.ManagerEndpointsPayload;
import com.dekubs.dekubsstorage.network.ManagerListPayload;
import com.dekubs.dekubsstorage.network.ManagerResultPayload;
import com.dekubs.dekubsstorage.network.NetworkNamesPayload;
import com.dekubs.dekubsstorage.network.NetworkPickerListPayload;
import com.dekubs.dekubsstorage.network.OpenNetworkPickerPayload;
import com.dekubs.dekubsstorage.network.OpenTerminalPayload;
import com.dekubs.dekubsstorage.network.PickerResultPayload;
import com.dekubs.dekubsstorage.network.PlaySoundCuePayload;
import com.dekubs.dekubsstorage.network.ServerConfigPayload;
import com.dekubs.dekubsstorage.network.ShareListPayload;
import com.dekubs.dekubsstorage.network.StorageGridChunkPayload;
import com.dekubs.dekubsstorage.network.StorageHubStatePayload;
import com.dekubs.dekubsstorage.network.StorageViewerPagePayload;
import com.dekubs.dekubsstorage.registry.ModComponents;
import com.dekubs.dekubsstorage.registry.ModMenus;
import com.dekubs.dekubsstorage.storage.NetworkColor;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.UUID;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingContext;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public class DekubsStorageClient implements ClientModInitializer {
	private static KeyMapping openTerminalKey;

	@Override
	public void onInitializeClient() {
		MenuScreens.register(ModMenus.STORAGE_HUB, StorageHubScreen::new);
		MenuScreens.register(ModMenus.WIRELESS_TERMINAL, WirelessTerminalScreen::new);
		MenuScreens.register(ModMenus.WIRELESS_ACCESS_POINT, WirelessAccessPointScreen::new);
		MenuScreens.register(ModMenus.NETWORK_MANAGER, NetworkManagerScreen::new);
		KeyMapping.Category keyCategory = KeyMapping.Category.register(DekubsStorage.id("main"));
		openTerminalKey = KeyMappingHelper.registerKeyMapping(
			new KeyMapping(
				"key.dekubs_storage.open_terminal",
				InputConstants.Type.KEYBOARD,
				InputConstants.KEY_V,
				keyCategory
			),
			KeyMappingContext.IN_GAME
		);
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (openTerminalKey.consumeClick()) {
				if (client.player == null) {
					continue;
				}
				if (WirelessTerminalItem.findBoundTerminalSlot(client.player.getInventory()) != Inventory.NOT_FOUND_INDEX) {
					ClientPlayNetworking.send(OpenTerminalPayload.INSTANCE);
				}
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(StorageHubStatePayload.TYPE, (payload, context) -> {
			if (context.client().gui.screen() instanceof AbstractStorageScreen<?> screen) {
				screen.acceptState(payload);
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(StorageGridChunkPayload.TYPE, (payload, context) -> {
			if (context.client().gui.screen() instanceof AbstractStorageScreen<?> screen) {
				screen.acceptGridChunk(payload);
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
			if (context.client().gui.screen() instanceof NetworkPickerScreen screen) {
				screen.requestRefresh();
			}
			if (context.client().gui.screen() instanceof NetworkManagerScreen screen) {
				screen.requestRefresh();
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(NetworkPickerListPayload.TYPE, (payload, context) -> {
			if (context.client().gui.screen() instanceof NetworkPickerScreen screen) {
				screen.acceptList(payload);
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(PickerResultPayload.TYPE, (payload, context) -> {
			if (context.client().gui.screen() instanceof NetworkPickerScreen screen) {
				screen.acceptResult(payload);
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(ManagerListPayload.TYPE, (payload, context) -> {
			if (context.client().gui.screen() instanceof NetworkManagerScreen screen) {
				screen.acceptList(payload);
			} else if (context.client().gui.screen() instanceof NetworkEndpointsScreen screen) {
				screen.requestRefresh();
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(ManagerEndpointsPayload.TYPE, (payload, context) -> {
			if (context.client().gui.screen() instanceof NetworkEndpointsScreen screen) {
				screen.acceptEndpoints(payload);
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(ManagerResultPayload.TYPE, (payload, context) -> {
			if (context.client().gui.screen() instanceof NetworkManagerScreen screen) {
				screen.acceptResult(payload);
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(AccessPointFilterPayload.TYPE, (payload, context) -> {
			if (context.client().gui.screen() instanceof WirelessAccessPointScreen screen) {
				screen.acceptFilter(payload);
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(PlaySoundCuePayload.TYPE, (payload, context) ->
			SoundCuePlayer.play(context.client(), payload.cue())
		);
		ClientPlayNetworking.registerGlobalReceiver(ServerConfigPayload.TYPE, (payload, context) -> {
			SyncedServerConfig.apply(payload);
			if (context.client().gui.screen() instanceof ConfigScreen screen) {
				screen.acceptServerConfig();
			}
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> SyncedServerConfig.reset());
		ClientPlayNetworking.registerGlobalReceiver(OpenNetworkPickerPayload.TYPE, (payload, context) -> {
			context.client().setScreenAndShow(new NetworkPickerScreen(
				payload.target(),
				payload.pos(),
				payload.slot(),
				payload.boundNetwork(),
				payload.boundName(),
				null
			));
		});
		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
			if (!(stack.getItem() instanceof WirelessTerminalItem)) {
				return;
			}
			UUID boundNetwork = stack.get(ModComponents.BOUND_NETWORK);
			if (boundNetwork == null) {
				lines.add(Component.translatable("tooltip.dekubs_storage.wireless_terminal.unconnected").withStyle(ChatFormatting.GRAY));
				lines.add(Component.translatable("tooltip.dekubs_storage.wireless_terminal.hint").withStyle(ChatFormatting.DARK_GRAY));
				return;
			}
			String cachedName = stack.get(ModComponents.BOUND_NETWORK_NAME);
			NetworkColor cachedColor = stack.get(ModComponents.BOUND_NETWORK_COLOR);
			NetworkColor color = NetworkNameCache.color(boundNetwork, cachedColor);
			Component networkName = NetworkNameCache.displayName(boundNetwork, cachedName);
			lines.add(Component.empty()
				.append(NetworkNameCache.swatch(color))
				.append(" ")
				.append(Component.translatable("tooltip.dekubs_storage.wireless_terminal.connected", networkName))
				.withStyle(ChatFormatting.GRAY));
		});
	}
}
