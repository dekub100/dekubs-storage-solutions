package com.dekubs.dekubsstorage.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ServerConfigTest {
	@TempDir
	Path tempDir;

	@Test
	void defaultsApplyWhenFileIsMissing() {
		ServerConfig config = ServerConfig.loadFrom(this.tempDir.resolve("missing.json"));
		assertEquals(ServerConfig.DEFAULT_SHARED_PLAYERS, config.maxSharedPlayers());
		assertTrue(config.liveRefreshEnabled());
		assertEquals(ServerConfig.DEFAULT_LIVE_REFRESH_INTERVAL_TICKS, config.liveRefreshIntervalTicks());
	}

	@Test
	void saveAndReloadRoundTripsServerSettingsOnly() throws IOException {
		Path file = this.tempDir.resolve("nested").resolve("server.json");
		ServerConfig config = ServerConfig.loadFrom(file);
		config.setMaxSharedPlayers(12);
		config.setLiveRefreshEnabled(false);
		config.setLiveRefreshIntervalTicks(20);
		config.save();
		assertTrue(Files.isRegularFile(file));
		String json = Files.readString(file);
		assertTrue(json.contains("\"maxSharedPlayers\""));
		assertTrue(json.contains("\"liveRefreshEnabled\""));
		assertTrue(json.contains("\"liveRefreshIntervalTicks\""));
		assertFalse(json.contains("rememberSortMode"));
		assertFalse(json.contains("lastSortMode"));
		assertFalse(json.contains("soundsEnabled"));

		ServerConfig loaded = ServerConfig.loadFrom(file);
		assertEquals(12, loaded.maxSharedPlayers());
		assertFalse(loaded.liveRefreshEnabled());
		assertEquals(20, loaded.liveRefreshIntervalTicks());
	}

	@Test
	void valuesClampAndBrokenJsonFallsBackToDefaults() throws IOException {
		ServerConfig config = ServerConfig.loadFrom(this.tempDir.resolve("clamp.json"));
		config.setMaxSharedPlayers(0);
		assertEquals(ServerConfig.MIN_SHARED_PLAYERS, config.maxSharedPlayers());
		config.setMaxSharedPlayers(999);
		assertEquals(ServerConfig.MAX_SHARED_PLAYERS, config.maxSharedPlayers());
		config.setLiveRefreshIntervalTicks(0);
		assertEquals(ServerConfig.MIN_LIVE_REFRESH_INTERVAL_TICKS, config.liveRefreshIntervalTicks());
		config.setLiveRefreshIntervalTicks(999);
		assertEquals(ServerConfig.MAX_LIVE_REFRESH_INTERVAL_TICKS, config.liveRefreshIntervalTicks());
		assertEquals(ServerConfig.MAX_SHARED_PLAYERS, ServerConfig.clampSharedPlayers(999));
		assertEquals(ServerConfig.MIN_LIVE_REFRESH_INTERVAL_TICKS, ServerConfig.clampLiveRefreshIntervalTicks(-5));

		Path broken = this.tempDir.resolve("broken.json");
		Files.writeString(broken, "{not json");
		ServerConfig fallback = ServerConfig.loadFrom(broken);
		assertEquals(ServerConfig.DEFAULT_SHARED_PLAYERS, fallback.maxSharedPlayers());
		assertTrue(fallback.liveRefreshEnabled());
		assertEquals(ServerConfig.DEFAULT_LIVE_REFRESH_INTERVAL_TICKS, fallback.liveRefreshIntervalTicks());

		Path outOfRange = this.tempDir.resolve("out_of_range.json");
		Files.writeString(
			outOfRange,
			"{\"maxSharedPlayers\": 999, \"liveRefreshEnabled\": false, \"liveRefreshIntervalTicks\": 0}"
		);
		ServerConfig clamped = ServerConfig.loadFrom(outOfRange);
		assertEquals(ServerConfig.MAX_SHARED_PLAYERS, clamped.maxSharedPlayers());
		assertFalse(clamped.liveRefreshEnabled());
		assertEquals(ServerConfig.MIN_LIVE_REFRESH_INTERVAL_TICKS, clamped.liveRefreshIntervalTicks());
	}
}
