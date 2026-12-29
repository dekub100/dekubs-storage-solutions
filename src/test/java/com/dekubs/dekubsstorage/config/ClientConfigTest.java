package com.dekubs.dekubsstorage.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ClientConfigTest {
	@TempDir
	Path tempDir;

	@Test
	void defaultsEnableSoundsWhenFileIsMissing() {
		ClientConfig config = ClientConfig.loadFrom(this.tempDir.resolve("missing.json"));
		assertTrue(config.soundsEnabled());
	}

	@Test
	void saveAndReloadRoundTripsSoundsToggle() {
		Path file = this.tempDir.resolve("nested").resolve("client.json");
		ClientConfig config = ClientConfig.loadFrom(file);
		config.setSoundsEnabled(false);
		config.save();
		assertTrue(Files.isRegularFile(file));
		assertFalse(ClientConfig.loadFrom(file).soundsEnabled());
	}

	@Test
	void brokenOrPartialJsonFallsBackSafely() throws IOException {
		Path broken = this.tempDir.resolve("broken.json");
		Files.writeString(broken, "{not json");
		assertTrue(ClientConfig.loadFrom(broken).soundsEnabled());

		Path partial = this.tempDir.resolve("partial.json");
		Files.writeString(partial, "{\"other\": 1}");
		assertTrue(ClientConfig.loadFrom(partial).soundsEnabled());

		Path empty = this.tempDir.resolve("empty.json");
		Files.writeString(empty, "");
		assertTrue(ClientConfig.loadFrom(empty).soundsEnabled());
	}
}
