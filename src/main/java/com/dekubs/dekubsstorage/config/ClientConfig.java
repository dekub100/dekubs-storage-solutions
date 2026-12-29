package com.dekubs.dekubsstorage.config;

import com.dekubs.dekubsstorage.DekubsStorage;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

public final class ClientConfig {
	public static final String FILE_NAME = "dekubs_storage-client.json";
	public static final boolean DEFAULT_SOUNDS_ENABLED = true;

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static volatile ClientConfig instance;

	private final Path path;
	private volatile boolean soundsEnabled = DEFAULT_SOUNDS_ENABLED;

	private ClientConfig(Path path) {
		this.path = path;
		this.read();
	}

	public static ClientConfig get() {
		ClientConfig current = instance;
		if (current == null) {
			synchronized (ClientConfig.class) {
				current = instance;
				if (current == null) {
					current = new ClientConfig(FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME));
					instance = current;
				}
			}
		}
		return current;
	}

	public static synchronized ClientConfig reload() {
		instance = new ClientConfig(FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME));
		return instance;
	}

	public static ClientConfig loadFrom(Path path) {
		return new ClientConfig(path);
	}

	public boolean soundsEnabled() {
		return this.soundsEnabled;
	}

	public void setSoundsEnabled(boolean soundsEnabled) {
		this.soundsEnabled = soundsEnabled;
	}

	public synchronized void save() {
		JsonObject root = new JsonObject();
		root.addProperty("soundsEnabled", this.soundsEnabled);
		try {
			Path parent = this.path.getParent();
			if (parent != null) {
				Files.createDirectories(parent);
			}
			Files.writeString(this.path, GSON.toJson(root) + System.lineSeparator(), StandardCharsets.UTF_8);
		} catch (IOException exception) {
			DekubsStorage.LOGGER.warn("Could not save client config to {}", this.path, exception);
		}
	}

	private synchronized void read() {
		if (!Files.isRegularFile(this.path)) {
			return;
		}
		try {
			String json = Files.readString(this.path, StandardCharsets.UTF_8);
			JsonElement parsed = JsonParser.parseString(json);
			if (!parsed.isJsonObject()) {
				return;
			}
			JsonObject root = parsed.getAsJsonObject();
			JsonElement value = root.get("soundsEnabled");
			if (value != null && value.isJsonPrimitive()) {
				this.soundsEnabled = value.getAsBoolean();
			}
		} catch (Exception exception) {
			DekubsStorage.LOGGER.warn("Could not read client config from {}, using defaults", this.path, exception);
		}
	}
}
