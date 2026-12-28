package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.item.NetworkBinding;
import com.dekubs.dekubsstorage.item.WirelessTerminalItem;
import com.dekubs.dekubsstorage.menu.AbstractStorageMenu;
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

		PayloadTypeRegistry<RegistryFriendlyByteBuf> clientbound = PayloadTypeRegistry.clientboundPlay();
		clientbound.register(StorageHubStatePayload.TYPE, StorageHubStatePayload.STREAM_CODEC);
		clientbound.register(ActionResultPayload.TYPE, ActionResultPayload.STREAM_CODEC);
		clientbound.register(StorageViewerPagePayload.TYPE, StorageViewerPagePayload.STREAM_CODEC);
		clientbound.register(ShareListPayload.TYPE, ShareListPayload.STREAM_CODEC);
		clientbound.register(NetworkNamesPayload.TYPE, NetworkNamesPayload.STREAM_CODEC);

		ServerPlayNetworking.registerGlobalReceiver(StorageStateRequestPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!(player.containerMenu instanceof AbstractStorageMenu menu)
				|| payload.networkId() == null
				|| !menu.networkId().equals(payload.networkId())
				|| !menu.stillValid(player)) {
				return;
			}
			menu.handleStateRequest(player, payload);
		});
		ServerPlayNetworking.registerGlobalReceiver(TakeItemPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!(player.containerMenu instanceof AbstractStorageMenu menu)
				|| payload.networkId() == null
				|| !menu.networkId().equals(payload.networkId())
				|| !menu.stillValid(player)) {
				return;
			}
			menu.handleTakeItem(player, payload);
		});
		ServerPlayNetworking.registerGlobalReceiver(DepositCarriedPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!(player.containerMenu instanceof AbstractStorageMenu menu)
				|| payload.networkId() == null
				|| !menu.networkId().equals(payload.networkId())
				|| !menu.stillValid(player)) {
				return;
			}
			menu.handleDepositCarried(player, payload);
		});
		ServerPlayNetworking.registerGlobalReceiver(DepositInventoryPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!(player.containerMenu instanceof AbstractStorageMenu menu)
				|| payload.networkId() == null
				|| !menu.networkId().equals(payload.networkId())
				|| !menu.stillValid(player)) {
				return;
			}
			menu.handleDepositInventory(player, payload);
		});
		ServerPlayNetworking.registerGlobalReceiver(InstallDiskPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!(player.containerMenu instanceof StorageHubMenu menu)
				|| payload.networkId() == null
				|| !menu.networkId().equals(payload.networkId())
				|| !menu.stillValid(player)) {
				return;
			}
			menu.handleInstallDisk(player, payload);
		});
		ServerPlayNetworking.registerGlobalReceiver(RemoveDiskPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!(player.containerMenu instanceof StorageHubMenu menu)
				|| payload.networkId() == null
				|| !menu.networkId().equals(payload.networkId())
				|| !menu.stillValid(player)) {
				return;
			}
			menu.handleRemoveDisk(player, payload);
		});
		ServerPlayNetworking.registerGlobalReceiver(FillRecipePayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!(player.containerMenu instanceof AbstractStorageMenu menu)
				|| payload.networkId() == null
				|| !menu.networkId().equals(payload.networkId())
				|| !menu.stillValid(player)) {
				return;
			}
			menu.handleFillRecipe(player, payload);
		});
		ServerPlayNetworking.registerGlobalReceiver(StorageViewerRequestPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!(player.containerMenu instanceof AbstractStorageMenu menu)
				|| payload.networkId() == null
				|| !menu.networkId().equals(payload.networkId())
				|| !menu.stillValid(player)) {
				return;
			}
			menu.handleViewerRequest(player, payload);
		});
		ServerPlayNetworking.registerGlobalReceiver(ShareListRequestPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!(player.containerMenu instanceof AbstractStorageMenu menu)
				|| payload.networkId() == null
				|| !menu.networkId().equals(payload.networkId())
				|| !menu.stillValid(player)) {
				return;
			}
			menu.handleShareListRequest(player);
		});
		ServerPlayNetworking.registerGlobalReceiver(ShareAddPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!(player.containerMenu instanceof AbstractStorageMenu menu)
				|| payload.networkId() == null
				|| !menu.networkId().equals(payload.networkId())
				|| !menu.stillValid(player)) {
				return;
			}
			menu.handleShareAdd(player, payload);
		});
		ServerPlayNetworking.registerGlobalReceiver(ShareRemovePayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!(player.containerMenu instanceof AbstractStorageMenu menu)
				|| payload.networkId() == null
				|| !menu.networkId().equals(payload.networkId())
				|| !menu.stillValid(player)) {
				return;
			}
			menu.handleShareRemove(player, payload);
		});
		ServerPlayNetworking.registerGlobalReceiver(RenameNetworkPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!(player.containerMenu instanceof AbstractStorageMenu menu)
				|| payload.networkId() == null
				|| !menu.networkId().equals(payload.networkId())
				|| !menu.stillValid(player)) {
				return;
			}
			menu.handleRenameNetwork(player, payload);
		});
		ServerPlayNetworking.registerGlobalReceiver(OpenTerminalPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			StorageError result = WirelessTerminalItem.openTerminalFromInventory(player);
			if (result != StorageError.NONE) {
				NetworkBinding.deny(player, result);
			}
		});
	}
}
