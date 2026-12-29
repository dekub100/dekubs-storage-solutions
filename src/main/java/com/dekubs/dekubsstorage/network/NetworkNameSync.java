package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.storage.DiskStore;
import com.dekubs.dekubsstorage.storage.NetworkRecord;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public final class NetworkNameSync {
	private NetworkNameSync() {
	}

	public static NetworkNamesPayload build(MinecraftServer server) {
		DiskStore store = DiskStore.get(server);
		List<NetworkNamesPayload.NetworkNameEntry> entries = new ArrayList<>();
		for (var entry : store.getNetworks().entrySet()) {
			if (entries.size() >= StorageHubLimits.MAX_SYNCED_NETWORK_NAMES) {
				break;
			}
			UUID networkId = entry.getKey();
			NetworkRecord network = entry.getValue();
			String customName = network.name() == null ? "" : network.name();
			entries.add(new NetworkNamesPayload.NetworkNameEntry(networkId, customName, network.color()));
		}
		return new NetworkNamesPayload(entries);
	}

	public static void sendTo(ServerPlayer player, MinecraftServer server) {
		ServerPlayNetworking.send(player, build(server));
	}

	public static void broadcast(MinecraftServer server) {
		NetworkNamesPayload payload = build(server);
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			ServerPlayNetworking.send(player, payload);
		}
	}
}
