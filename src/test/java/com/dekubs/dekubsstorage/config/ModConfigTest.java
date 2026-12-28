package com.dekubs.dekubsstorage.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dekubs.dekubsstorage.network.StorageSort;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ModConfigTest {
	@TempDir
	Path tempDir;

	@Test
	void defaultsApplyWhenFileIsMissing() {
		ModConfig config = ModConfig.loadFrom(this.tempDir.resolve("missing.json"));
		assertEquals(ModConfig.DEFAULT_SHARED_PLAYERS, config.maxSharedPlayers());
		assertTrue(config.liveRefreshEnabled());
		assertEquals(ModConfig.DEFAULT_LIVE_REFRESH_INTERVAL_TICKS, config.liveRefreshIntervalTicks());
		assertTrue(config.rememberSortMode());
		assertEquals(StorageSort.NAME_ASC, config.lastSortMode());
	}

	@Test
	void saveAndReloadRoundTripsValues() {
		Path file = this.tempDir.resolve("nested").resolve("config.json");
		ModConfig config = ModConfig.loadFrom(file);
		config.setMaxSharedPlayers(12);
		config.setLiveRefreshEnabled(false);
		config.setLiveRefreshIntervalTicks(20);
		config.setRememberSortMode(false);
		config.setLastSortMode(StorageSort.COUNT_ASC);
		config.save();
		assertTrue(Files.isRegularFile(file));

		ModConfig loaded = ModConfig.loadFrom(file);
		assertEquals(12, loaded.maxSharedPlayers());
		assertFalse(loaded.liveRefreshEnabled());
		assertEquals(20, loaded.liveRefreshIntervalTicks());
		assertFalse(loaded.rememberSortMode());
		assertEquals(StorageSort.COUNT_ASC, loaded.lastSortMode());
	}

	@Test
	void valuesClampAndBrokenJsonFallsBackToDefaults() throws IOException {
		ModConfig config = ModConfig.loadFrom(this.tempDir.resolve("clamp.json"));
		config.setMaxSharedPlayers(0);
		assertEquals(ModConfig.MIN_SHARED_PLAYERS, config.maxSharedPlayers());
		config.setMaxSharedPlayers(999);
		assertEquals(ModConfig.MAX_SHARED_PLAYERS, config.maxSharedPlayers());
		config.setLiveRefreshIntervalTicks(0);
		assertEquals(ModConfig.MIN_LIVE_REFRESH_INTERVAL_TICKS, config.liveRefreshIntervalTicks());
		config.setLiveRefreshIntervalTicks(999);
		assertEquals(ModConfig.MAX_LIVE_REFRESH_INTERVAL_TICKS, config.liveRefreshIntervalTicks());
		config.setLastSortMode(null);
		assertEquals(StorageSort.NAME_ASC, config.lastSortMode());

		Path broken = this.tempDir.resolve("broken.json");
		Files.writeString(broken, "{not json");
		ModConfig fallback = ModConfig.loadFrom(broken);
		assertEquals(ModConfig.DEFAULT_SHARED_PLAYERS, fallback.maxSharedPlayers());
		assertTrue(fallback.liveRefreshEnabled());
	}
}
