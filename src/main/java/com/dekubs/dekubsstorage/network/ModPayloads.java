package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.item.NetworkBinding;
import com.dekubs.dekubsstorage.item.WirelessTerminalItem;
import com.dekubs.dekubsstorage.menu.AbstractStorageMenu;
import com.dekubs.dekubsstorage.menu.NetworkManagerMenu;
import com.dekubs.dekubsstorage.menu.StorageHubMenu;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

public final class ModPayloads {
	private static boolean registered;

	private ModPayloads() {
	}

	public static void register() {
		if (registered) {
			return;
		}
		registered = true;
		PayloadTypeRegistry<RegistryFriendlyByteBuf> serverbound = PayloadTypeRegistry.serverboundPlay();
		serverbound.register(StorageStateRequestPayload.TYPE, StorageStateRequestPayload.STREAM_CODEC);
		serverbound.register(StorageGridChunkRequestPayload.TYPE, StorageGridChunkRequestPayload.STREAM_CODEC);
		serverbound.register(TakeItemPayload.TYPE, TakeItemPayload.STREAM_CODEC);
		serverbound.register(DepositCarriedPayload.TYPE, DepositCarriedPayload.STREAM_CODEC);
		serverbound.register(DepositInventoryPayload.TYPE, DepositInventoryPayload.STREAM_CODEC);
		serverbound.register(InstallDiskPayload.TYPE, InstallDiskPayload.STREAM_CODEC);
		serverbound.register(RemoveDiskPayload.TYPE, RemoveDiskPayload.STREAM_CODEC);
		serverbound.register(FillRecipePayload.TYPE, FillRecipePayload.STREAM_CODEC);
		serverbound.register(StorageViewerRequestPayload.TYPE, StorageViewerRequestPayload.STREAM_CODEC);
		serverbound.register(ShareListRequestPayload.TYPE, ShareListRequestPayload.STREAM_CODEC);
		serverbound.register(ShareAddPayload.TYPE, ShareAddPayload.STREAM_CODEC);
		serverbound.register(ShareRemovePayload.TYPE, ShareRemovePayload.STREAM_CODEC);
		serverbound.register(RenameNetworkPayload.TYPE, RenameNetworkPayload.STREAM_CODEC);
		serverbound.register(OpenTerminalPayload.TYPE, OpenTerminalPayload.STREAM_CODEC);
		serverbound.register(NetworkPickerListRequestPayload.TYPE, NetworkPickerListRequestPayload.STREAM_CODEC);
		serverbound.register(PickerSelectPayload.TYPE, PickerSelectPayload.STREAM_CODEC);
		serverbound.register(PickerCreatePayload.TYPE, PickerCreatePayload.STREAM_CODEC);
		serverbound.register(PickerDisconnectPayload.TYPE, PickerDisconnectPayload.STREAM_CODEC);
		serverbound.register(ManagerListRequestPayload.TYPE, ManagerListRequestPayload.STREAM_CODEC);
		serverbound.register(ManagerEndpointsRequestPayload.TYPE, ManagerEndpointsRequestPayload.STREAM_CODEC);
		serverbound.register(ManagerCreatePayload.TYPE, ManagerCreatePayload.STREAM_CODEC);
		serverbound.register(ManagerColorPayload.TYPE, ManagerColorPayload.STREAM_CODEC);
		serverbound.register(ManagerDeletePayload.TYPE, ManagerDeletePayload.STREAM_CODEC);
		serverbound.register(SetAccessPointFilterPayload.TYPE, SetAccessPointFilterPayload.STREAM_CODEC);
		serverbound.register(ServerConfigRequestPayload.TYPE, ServerConfigRequestPayload.STREAM_CODEC);
		serverbound.register(ServerConfigUpdatePayload.TYPE, ServerConfigUpdatePayload.STREAM_CODEC);

		PayloadTypeRegistry<RegistryFriendlyByteBuf> clientbound = PayloadTypeRegistry.clientboundPlay();
		clientbound.register(StorageHubStatePayload.TYPE, StorageHubStatePayload.STREAM_CODEC);
		clientbound.register(StorageGridChunkPayload.TYPE, StorageGridChunkPayload.STREAM_CODEC);
		clientbound.register(ActionResultPayload.TYPE, ActionResultPayload.STREAM_CODEC);
		clientbound.register(StorageViewerPagePayload.TYPE, StorageViewerPagePayload.STREAM_CODEC);
		clientbound.register(ShareListPayload.TYPE, ShareListPayload.STREAM_CODEC);
		clientbound.register(NetworkNamesPayload.TYPE, NetworkNamesPayload.STREAM_CODEC);
		clientbound.register(OpenNetworkPickerPayload.TYPE, OpenNetworkPickerPayload.STREAM_CODEC);
		clientbound.register(NetworkPickerListPayload.TYPE, NetworkPickerListPayload.STREAM_CODEC);
		clientbound.register(PickerResultPayload.TYPE, PickerResultPayload.STREAM_CODEC);
		clientbound.register(ManagerListPayload.TYPE, ManagerListPayload.STREAM_CODEC);
		clientbound.register(ManagerEndpointsPayload.TYPE, ManagerEndpointsPayload.STREAM_CODEC);
		clientbound.register(ManagerResultPayload.TYPE, ManagerResultPayload.STREAM_CODEC);
		clientbound.register(AccessPointFilterPayload.TYPE, AccessPointFilterPayload.STREAM_CODEC);
		clientbound.register(PlaySoundCuePayload.TYPE, PlaySoundCuePayload.STREAM_CODEC);
		clientbound.register(ServerConfigPayload.TYPE, ServerConfigPayload.STREAM_CODEC);

		ServerPlayNetworking.registerGlobalReceiver(StorageStateRequestPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!(player.containerMenu instanceof AbstractStorageMenu menu)
				|| !menu.isValidStateRequest(payload)
				|| !menu.stillValid(player)) {
				return;
			}
			menu.handleStateRequest(player, payload);
		});
		ServerPlayNetworking.registerGlobalReceiver(StorageGridChunkRequestPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!(player.containerMenu instanceof AbstractStorageMenu menu)
				|| !menu.matchesNetwork(payload.networkId())
				|| !menu.stillValid(player)) {
				return;
			}
			menu.handleGridChunkRequest(player, payload);
		});
		ServerPlayNetworking.registerGlobalReceiver(TakeItemPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!(player.containerMenu instanceof AbstractStorageMenu menu)
				|| !menu.matchesNetwork(payload.networkId())
				|| !menu.stillValid(player)) {
				return;
			}
			menu.handleTakeItem(player, payload);
		});
		ServerPlayNetworking.registerGlobalReceiver(DepositCarriedPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!(player.containerMenu instanceof AbstractStorageMenu menu)
				|| !menu.matchesNetwork(payload.networkId())
				|| !menu.stillValid(player)) {
				return;
			}
			menu.handleDepositCarried(player, payload);
		});
		ServerPlayNetworking.registerGlobalReceiver(DepositInventoryPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!(player.containerMenu instanceof AbstractStorageMenu menu)
				|| !menu.matchesNetwork(payload.networkId())
				|| !menu.stillValid(player)) {
				return;
			}
			menu.handleDepositInventory(player, payload);
		});
		ServerPlayNetworking.registerGlobalReceiver(InstallDiskPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!(player.containerMenu instanceof StorageHubMenu menu)
				|| menu.hubId() == null
				|| payload.hubId() == null
				|| !menu.hubId().equals(payload.hubId())
				|| !menu.stillValid(player)) {
				return;
			}
			menu.handleInstallDisk(player, payload);
		});
		ServerPlayNetworking.registerGlobalReceiver(RemoveDiskPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!(player.containerMenu instanceof StorageHubMenu menu)
				|| menu.hubId() == null
				|| payload.hubId() == null
				|| !menu.hubId().equals(payload.hubId())
				|| !menu.stillValid(player)) {
				return;
			}
			menu.handleRemoveDisk(player, payload);
		});
		ServerPlayNetworking.registerGlobalReceiver(FillRecipePayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!(player.containerMenu instanceof AbstractStorageMenu menu)
				|| !java.util.Objects.equals(menu.networkId(), payload.networkId())
				|| !menu.stillValid(player)) {
				return;
			}
			menu.handleFillRecipe(player, payload);
		});
		ServerPlayNetworking.registerGlobalReceiver(StorageViewerRequestPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!(player.containerMenu instanceof AbstractStorageMenu menu)
				|| !menu.matchesNetwork(payload.networkId())
				|| !menu.stillValid(player)) {
				return;
			}
			menu.handleViewerRequest(player, payload);
		});
		ServerPlayNetworking.registerGlobalReceiver(ShareListRequestPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!canHandleShareRequest(player, payload.networkId())) {
				return;
			}
			if (player.containerMenu instanceof AbstractStorageMenu menu) {
				menu.handleShareListRequest(player);
			} else {
				ShareService.handleList(player, payload.networkId());
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(ShareAddPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!canHandleShareRequest(player, payload.networkId())) {
				return;
			}
			if (player.containerMenu instanceof AbstractStorageMenu menu) {
				menu.handleShareAdd(player, payload);
			} else {
				ShareService.handleAdd(player, payload);
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(ShareRemovePayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!canHandleShareRequest(player, payload.networkId())) {
				return;
			}
			if (player.containerMenu instanceof AbstractStorageMenu menu) {
				menu.handleShareRemove(player, payload);
			} else {
				ShareService.handleRemove(player, payload);
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(RenameNetworkPayload.TYPE, (payload, context) ->
			NetworkManagerService.handleRename(context.player(), payload)
		);
		ServerPlayNetworking.registerGlobalReceiver(OpenTerminalPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			StorageError result = WirelessTerminalItem.openTerminalFromInventory(player);
			if (result != StorageError.NONE) {
				NetworkBinding.deny(player, result);
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(NetworkPickerListRequestPayload.TYPE, (payload, context) ->
			NetworkPickerService.handleList(context.player(), payload)
		);
		ServerPlayNetworking.registerGlobalReceiver(PickerSelectPayload.TYPE, (payload, context) ->
			NetworkPickerService.handleSelect(context.player(), payload)
		);
		ServerPlayNetworking.registerGlobalReceiver(PickerCreatePayload.TYPE, (payload, context) ->
			NetworkPickerService.handleCreate(context.player(), payload)
		);
		ServerPlayNetworking.registerGlobalReceiver(PickerDisconnectPayload.TYPE, (payload, context) ->
			NetworkPickerService.handleDisconnect(context.player(), payload)
		);
		ServerPlayNetworking.registerGlobalReceiver(ManagerListRequestPayload.TYPE, (payload, context) ->
			NetworkManagerService.handleList(context.player(), payload)
		);
		ServerPlayNetworking.registerGlobalReceiver(ManagerEndpointsRequestPayload.TYPE, (payload, context) ->
			NetworkManagerService.handleEndpoints(context.player(), payload)
		);
		ServerPlayNetworking.registerGlobalReceiver(ManagerCreatePayload.TYPE, (payload, context) ->
			NetworkManagerService.handleCreate(context.player())
		);
		ServerPlayNetworking.registerGlobalReceiver(ManagerColorPayload.TYPE, (payload, context) ->
			NetworkManagerService.handleColor(context.player(), payload)
		);
		ServerPlayNetworking.registerGlobalReceiver(ManagerDeletePayload.TYPE, (payload, context) ->
			NetworkManagerService.handleDelete(context.player(), payload)
		);
		ServerPlayNetworking.registerGlobalReceiver(SetAccessPointFilterPayload.TYPE, (payload, context) ->
			AccessPointFilterService.handleSet(context.player(), payload)
		);
		ServerPlayNetworking.registerGlobalReceiver(ServerConfigRequestPayload.TYPE, (payload, context) ->
			ServerConfigSync.handleRequest(context.player())
		);
		ServerPlayNetworking.registerGlobalReceiver(ServerConfigUpdatePayload.TYPE, (payload, context) ->
			ServerConfigSync.handleUpdate(context.player(), payload)
		);
	}
	private static boolean canHandleShareRequest(ServerPlayer player, java.util.UUID networkId) {
		if (player.containerMenu instanceof AbstractStorageMenu menu) {
			return menu.matchesNetwork(networkId) && menu.stillValid(player);
		}
		if (player.containerMenu instanceof NetworkManagerMenu menu) {
			return menu.stillValid(player);
		}
		return false;
	}

}
