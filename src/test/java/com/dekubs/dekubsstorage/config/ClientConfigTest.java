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

class ClientConfigTest {
	@TempDir
	Path tempDir;

	@Test
	void defaultsEnableSoundsAndRememberSortWhenFileIsMissing() {
		ClientConfig config = ClientConfig.loadFrom(this.tempDir.resolve("missing.json"));
		assertTrue(config.soundsEnabled());
		assertTrue(config.rememberSortMode());
		assertEquals(StorageSort.NAME_ASC, config.lastSortMode());
	}

	@Test
	void saveAndReloadRoundTripsClientSettingsOnly() throws IOException {
		Path file = this.tempDir.resolve("nested").resolve("client.json");
		ClientConfig config = ClientConfig.loadFrom(file);
		config.setSoundsEnabled(false);
		config.setRememberSortMode(false);
		config.setLastSortMode(StorageSort.COUNT_ASC);
		config.save();
		assertTrue(Files.isRegularFile(file));
		String json = Files.readString(file);
		assertTrue(json.contains("\"soundsEnabled\""));
		assertTrue(json.contains("\"rememberSortMode\""));
		assertTrue(json.contains("\"lastSortMode\""));
		assertFalse(json.contains("maxSharedPlayers"));
		assertFalse(json.contains("liveRefresh"));

		ClientConfig loaded = ClientConfig.loadFrom(file);
		assertFalse(loaded.soundsEnabled());
		assertFalse(loaded.rememberSortMode());
		assertEquals(StorageSort.COUNT_ASC, loaded.lastSortMode());
	}

	@Test
	void brokenOrPartialJsonFallsBackSafely() throws IOException {
		Path broken = this.tempDir.resolve("broken.json");
		Files.writeString(broken, "{not json");
		ClientConfig brokenConfig = ClientConfig.loadFrom(broken);
		assertTrue(brokenConfig.soundsEnabled());
		assertTrue(brokenConfig.rememberSortMode());
		assertEquals(StorageSort.NAME_ASC, brokenConfig.lastSortMode());

		Path partial = this.tempDir.resolve("partial.json");
		Files.writeString(partial, "{\"other\": 1}");
		ClientConfig partialConfig = ClientConfig.loadFrom(partial);
		assertTrue(partialConfig.soundsEnabled());
		assertTrue(partialConfig.rememberSortMode());
		assertEquals(StorageSort.NAME_ASC, partialConfig.lastSortMode());

		Path empty = this.tempDir.resolve("empty.json");
		Files.writeString(empty, "");
		assertTrue(ClientConfig.loadFrom(empty).soundsEnabled());

		Path invalidSort = this.tempDir.resolve("invalid_sort.json");
		Files.writeString(invalidSort, "{\"lastSortMode\": \"NOT_A_SORT\"}");
		assertEquals(StorageSort.NAME_ASC, ClientConfig.loadFrom(invalidSort).lastSortMode());
	}

	@Test
	void nullSortFallsBackToDefault() {
		ClientConfig config = ClientConfig.loadFrom(this.tempDir.resolve("null_sort.json"));
		config.setLastSortMode(null);
		assertEquals(StorageSort.NAME_ASC, config.lastSortMode());
	}
}
