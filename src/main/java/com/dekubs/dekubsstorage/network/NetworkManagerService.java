package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.menu.NetworkManagerMenu;
import com.dekubs.dekubsstorage.advancement.ModCriteria;
import com.dekubs.dekubsstorage.storage.DiskStore;
import com.dekubs.dekubsstorage.storage.NetworkColor;
import com.dekubs.dekubsstorage.storage.NetworkRecord;
import com.dekubs.dekubsstorage.storage.NetworkSummary;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public final class NetworkManagerService {
	private NetworkManagerService() {
	}

	public static ManagerListPayload buildPage(DiskStore store, UUID playerId, int requestedPage) {
		List<NetworkRecord> accessible = store.accessibleNetworks(playerId);
		int totalEntries = accessible.size();
		int totalPages = Math.max(1, (totalEntries + StorageHubLimits.MANAGER_PAGE_SIZE - 1) / StorageHubLimits.MANAGER_PAGE_SIZE);
		int page = Math.max(0, Math.min(requestedPage, totalPages - 1));
		int from = page * StorageHubLimits.MANAGER_PAGE_SIZE;
		int to = Math.min(from + StorageHubLimits.MANAGER_PAGE_SIZE, totalEntries);
		List<ManagerListPayload.ManagerEntry> entries = new ArrayList<>(Math.max(0, to - from));
		for (NetworkRecord network : accessible.subList(from, to)) {
			String name = network.name() == null ? "" : network.name();
			String role = network.isOwnedBy(playerId) ? "owner" : "full";
			NetworkSummary summary = store.summary(network.id());
			entries.add(new ManagerListPayload.ManagerEntry(
				network.id(),
				name,
				network.color(),
				role,
				store.boundHubCount(network.id()),
				store.installedDiskCount(network.id()),
				summary.stored(),
				summary.capacity()
			));
		}
		return new ManagerListPayload(page, totalPages, totalEntries, entries);
	}

	public static void handleList(ServerPlayer player, ManagerListRequestPayload payload) {
		if (!(player.containerMenu instanceof NetworkManagerMenu menu) || !menu.stillValid(player)) {
			return;
		}
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		ManagerListPayload list = buildPage(DiskStore.get(level), player.getUUID(), payload.page());
		menu.setPage(list.page());
		ServerPlayNetworking.send(player, list);
	}

	public static void handleCreate(ServerPlayer player) {
		if (!canUseManager(player)) {
			return;
		}
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		DiskStore store = DiskStore.get(level);
		store.createNetwork(player.getUUID());
		ModCriteria.NETWORK_CONNECT.trigger(player);
		NetworkNameSync.broadcast(level.getServer());
		broadcastRows(level.getServer());
		sendResult(player, StorageError.NONE);
	}

	public static void handleRename(ServerPlayer player, RenameNetworkPayload payload) {
		if (!canUseManager(player)) {
			return;
		}
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		if (payload.networkId() == null) {
			sendResult(player, StorageError.INVALID_REQUEST);
			return;
		}
		DiskStore store = DiskStore.get(level);
		NetworkRecord network = store.getNetwork(payload.networkId());
		if (network == null) {
			sendResult(player, StorageError.DISCONNECTED);
			return;
		}
		if (!network.isOwnedBy(player.getUUID())) {
			sendResult(player, StorageError.NOT_OWNER);
			return;
		}
		String rawName = payload.name() == null ? "" : payload.name().trim();
		if (rawName.length() > NetworkRecord.MAX_NAME_LENGTH) {
			sendResult(player, StorageError.INVALID_NAME);
			return;
		}
		store.renameNetwork(payload.networkId(), rawName);
		NetworkNameSync.broadcast(level.getServer());
		broadcastRows(level.getServer());
		sendResult(player, StorageError.NONE);
	}

	public static void handleColor(ServerPlayer player, ManagerColorPayload payload) {
		if (!canUseManager(player)) {
			return;
		}
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		if (payload.networkId() == null) {
			sendResult(player, StorageError.INVALID_REQUEST);
			return;
		}
		DiskStore store = DiskStore.get(level);
		NetworkRecord network = store.getNetwork(payload.networkId());
		if (network == null) {
			sendResult(player, StorageError.DISCONNECTED);
			return;
		}
		if (!network.isOwnedBy(player.getUUID())) {
			sendResult(player, StorageError.NOT_OWNER);
			return;
		}
		NetworkColor color = payload.color() == null ? NetworkColor.DEFAULT : payload.color();
		store.setNetworkColor(payload.networkId(), color);
		NetworkNameSync.broadcast(level.getServer());
		broadcastRows(level.getServer());
		sendResult(player, StorageError.NONE);
	}

	public static void handleDelete(ServerPlayer player, ManagerDeletePayload payload) {
		if (!canUseManager(player)) {
			return;
		}
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		if (payload.networkId() == null) {
			sendResult(player, StorageError.INVALID_REQUEST);
			return;
		}
		DiskStore store = DiskStore.get(level);
		NetworkRecord network = store.getNetwork(payload.networkId());
		if (network == null) {
			sendResult(player, StorageError.DISCONNECTED);
			return;
		}
		if (!network.isOwnedBy(player.getUUID())) {
			sendResult(player, StorageError.NOT_OWNER);
			return;
		}
		if (store.installedDiskCount(payload.networkId()) > 0) {
			sendResult(player, StorageError.NETWORK_HAS_DISKS);
			return;
		}
		store.removeNetwork(payload.networkId());
		NetworkNameSync.broadcast(level.getServer());
		broadcastRows(level.getServer());
		sendResult(player, StorageError.NONE);
	}

	public static void broadcastRows(MinecraftServer server) {
		if (server == null) {
			return;
		}
		DiskStore store = DiskStore.get(server);
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!(player.containerMenu instanceof NetworkManagerMenu menu) || !menu.stillValid(player)) {
				continue;
			}
			ManagerListPayload list = buildPage(store, player.getUUID(), menu.page());
			menu.setPage(list.page());
			ServerPlayNetworking.send(player, list);
		}
	}

	private static boolean canUseManager(ServerPlayer player) {
		return player.containerMenu instanceof NetworkManagerMenu menu && menu.stillValid(player);
	}

	private static void sendResult(ServerPlayer player, StorageError error) {
		ServerPlayNetworking.send(player, new ManagerResultPayload(error));
	}
}
