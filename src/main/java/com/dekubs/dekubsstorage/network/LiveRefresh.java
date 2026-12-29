package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.config.ServerConfig;
import com.dekubs.dekubsstorage.menu.AbstractStorageMenu;
import com.dekubs.dekubsstorage.storage.DiskStore;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public final class LiveRefresh {
	private static final Map<UUID, Long> LAST_FLUSH_TICKS = new HashMap<>();

	private LiveRefresh() {
	}

	public static void onServerTick(MinecraftServer server) {
		DiskStore store = DiskStore.get(server);
		Set<UUID> changedNetworks = store.drainChangedNetworks();
		if (changedNetworks.isEmpty()) {
			return;
		}
		ServerConfig config = ServerConfig.get();
		if (!config.liveRefreshEnabled()) {
			return;
		}
		NetworkManagerService.broadcastRows(server);
		long now = server.getTickCount();
		long interval = config.liveRefreshIntervalTicks();
		for (UUID networkId : changedNetworks) {
			if (store.getNetwork(networkId) == null) {
				LAST_FLUSH_TICKS.remove(networkId);
				continue;
			}
			Long lastFlush = LAST_FLUSH_TICKS.get(networkId);
			if (lastFlush != null && now >= lastFlush && now - lastFlush < interval) {
				store.requeueChangedNetwork(networkId);
				continue;
			}
			int delivered = 0;
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				if (!(player.containerMenu instanceof AbstractStorageMenu menu)
					|| !networkId.equals(menu.networkId())
					|| !menu.stillValid(player)) {
					continue;
				}
				menu.pushLiveRefresh(player);
				delivered++;
			}
			if (delivered > 0) {
				LAST_FLUSH_TICKS.put(networkId, now);
			} else {
				LAST_FLUSH_TICKS.remove(networkId);
			}
		}
	}
}
