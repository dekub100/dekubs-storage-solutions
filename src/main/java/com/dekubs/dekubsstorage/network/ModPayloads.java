package com.dekubs.dekubsstorage.network;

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
		serverbound.register(InstallHeldDiskPayload.TYPE, InstallHeldDiskPayload.STREAM_CODEC);
		serverbound.register(RemoveDiskPayload.TYPE, RemoveDiskPayload.STREAM_CODEC);

		PayloadTypeRegistry<RegistryFriendlyByteBuf> clientbound = PayloadTypeRegistry.clientboundPlay();
		clientbound.register(StorageHubStatePayload.TYPE, StorageHubStatePayload.STREAM_CODEC);
		clientbound.register(ActionResultPayload.TYPE, ActionResultPayload.STREAM_CODEC);

		ServerPlayNetworking.registerGlobalReceiver(StorageStateRequestPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!(player.containerMenu instanceof StorageHubMenu menu)
				|| payload.networkId() == null
				|| !menu.networkId().equals(payload.networkId())
				|| !menu.stillValid(player)) {
				return;
			}
			menu.handleStateRequest(player, payload);
		});
		ServerPlayNetworking.registerGlobalReceiver(TakeItemPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!(player.containerMenu instanceof StorageHubMenu menu)
				|| payload.networkId() == null
				|| !menu.networkId().equals(payload.networkId())
				|| !menu.stillValid(player)) {
				return;
			}
			menu.handleTakeItem(player, payload);
		});
		ServerPlayNetworking.registerGlobalReceiver(DepositCarriedPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!(player.containerMenu instanceof StorageHubMenu menu)
				|| payload.networkId() == null
				|| !menu.networkId().equals(payload.networkId())
				|| !menu.stillValid(player)) {
				return;
			}
			menu.handleDepositCarried(player, payload);
		});
		ServerPlayNetworking.registerGlobalReceiver(InstallHeldDiskPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!(player.containerMenu instanceof StorageHubMenu menu)
				|| payload.networkId() == null
				|| !menu.networkId().equals(payload.networkId())
				|| !menu.stillValid(player)) {
				return;
			}
			menu.handleInstallHeldDisk(player, payload);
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
	}
}
