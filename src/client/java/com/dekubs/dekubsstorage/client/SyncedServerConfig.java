package com.dekubs.dekubsstorage.client;

import com.dekubs.dekubsstorage.config.ServerConfig;
import com.dekubs.dekubsstorage.network.ServerConfigPayload;

public final class SyncedServerConfig {
	private static volatile int maxSharedPlayers = ServerConfig.DEFAULT_SHARED_PLAYERS;
	private static volatile boolean liveRefreshEnabled = ServerConfig.DEFAULT_LIVE_REFRESH_ENABLED;
	private static volatile int liveRefreshIntervalTicks = ServerConfig.DEFAULT_LIVE_REFRESH_INTERVAL_TICKS;
	private static volatile boolean canEditServerConfig;

	private SyncedServerConfig() {
	}

	public static synchronized void apply(ServerConfigPayload payload) {
		maxSharedPlayers = ServerConfig.clampSharedPlayers(payload.maxSharedPlayers());
		liveRefreshEnabled = payload.liveRefreshEnabled();
		liveRefreshIntervalTicks = ServerConfig.clampLiveRefreshIntervalTicks(payload.liveRefreshIntervalTicks());
		canEditServerConfig = payload.canEditServerConfig();
	}

	public static synchronized void reset() {
		maxSharedPlayers = ServerConfig.DEFAULT_SHARED_PLAYERS;
		liveRefreshEnabled = ServerConfig.DEFAULT_LIVE_REFRESH_ENABLED;
		liveRefreshIntervalTicks = ServerConfig.DEFAULT_LIVE_REFRESH_INTERVAL_TICKS;
		canEditServerConfig = false;
	}

	public static int maxSharedPlayers() {
		return maxSharedPlayers;
	}

	public static boolean liveRefreshEnabled() {
		return liveRefreshEnabled;
	}

	public static int liveRefreshIntervalTicks() {
		return liveRefreshIntervalTicks;
	}

	public static boolean canEditServerConfig() {
		return canEditServerConfig;
	}
}
