package com.dekubs.dekubsstorage.config;

import com.dekubs.dekubsstorage.DekubsStorage;
import com.dekubs.dekubsstorage.network.StorageHubLimits;
import com.dekubs.dekubsstorage.network.StorageSort;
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

public final class ModConfig {
	public static final String FILE_NAME = "dekubs_storage.json";
	public static final int MIN_SHARED_PLAYERS = 1;
	public static final int MAX_SHARED_PLAYERS = StorageHubLimits.HARD_MAX_SHARE_ENTRIES;
	public static final int DEFAULT_SHARED_PLAYERS = 64;
	public static final int MIN_LIVE_REFRESH_INTERVAL_TICKS = 1;
	public static final int MAX_LIVE_REFRESH_INTERVAL_TICKS = 200;
	public static final int DEFAULT_LIVE_REFRESH_INTERVAL_TICKS = 5;

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static volatile ModConfig instance;

	private final Path path;
	private volatile int maxSharedPlayers = DEFAULT_SHARED_PLAYERS;
	private volatile boolean liveRefreshEnabled = true;
	private volatile int liveRefreshIntervalTicks = DEFAULT_LIVE_REFRESH_INTERVAL_TICKS;
	private volatile boolean rememberSortMode = true;
	private volatile StorageSort lastSortMode = StorageHubLimits.DEFAULT_SORT;

	private ModConfig(Path path) {
		this.path = path;
		this.read();
	}

	public static ModConfig get() {
		ModConfig current = instance;
		if (current == null) {
			synchronized (ModConfig.class) {
				current = instance;
				if (current == null) {
					current = new ModConfig(FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME));
					instance = current;
				}
			}
		}
		return current;
	}

	public static synchronized ModConfig reload() {
		instance = new ModConfig(FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME));
		return instance;
	}

	public static ModConfig loadFrom(Path path) {
		return new ModConfig(path);
	}

	public int maxSharedPlayers() {
		return this.maxSharedPlayers;
	}

	public void setMaxSharedPlayers(int maxSharedPlayers) {
		this.maxSharedPlayers = clamp(maxSharedPlayers, MIN_SHARED_PLAYERS, MAX_SHARED_PLAYERS);
	}

	public boolean liveRefreshEnabled() {
		return this.liveRefreshEnabled;
	}

	public void setLiveRefreshEnabled(boolean liveRefreshEnabled) {
		this.liveRefreshEnabled = liveRefreshEnabled;
	}

	public int liveRefreshIntervalTicks() {
		return this.liveRefreshIntervalTicks;
	}

	public void setLiveRefreshIntervalTicks(int liveRefreshIntervalTicks) {
		this.liveRefreshIntervalTicks = clamp(
			liveRefreshIntervalTicks,
			MIN_LIVE_REFRESH_INTERVAL_TICKS,
			MAX_LIVE_REFRESH_INTERVAL_TICKS
		);
	}

	public boolean rememberSortMode() {
		return this.rememberSortMode;
	}

	public void setRememberSortMode(boolean rememberSortMode) {
		this.rememberSortMode = rememberSortMode;
	}

	public StorageSort lastSortMode() {
		return this.lastSortMode;
	}

	public void setLastSortMode(StorageSort sortMode) {
		this.lastSortMode = sortMode == null ? StorageHubLimits.DEFAULT_SORT : sortMode;
	}

	public synchronized void save() {
		JsonObject root = new JsonObject();
		root.addProperty("maxSharedPlayers", this.maxSharedPlayers);
		root.addProperty("liveRefreshEnabled", this.liveRefreshEnabled);
		root.addProperty("liveRefreshIntervalTicks", this.liveRefreshIntervalTicks);
		root.addProperty("rememberSortMode", this.rememberSortMode);
		root.addProperty("lastSortMode", this.lastSortMode.name());
		try {
			Path parent = this.path.getParent();
			if (parent != null) {
				Files.createDirectories(parent);
			}
			Files.writeString(this.path, GSON.toJson(root) + System.lineSeparator(), StandardCharsets.UTF_8);
		} catch (IOException exception) {
			DekubsStorage.LOGGER.warn("Could not save config to {}", this.path, exception);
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
			this.setMaxSharedPlayers(intOr(root, "maxSharedPlayers", DEFAULT_SHARED_PLAYERS));
			this.liveRefreshEnabled = booleanOr(root, "liveRefreshEnabled", true);
			this.liveRefreshIntervalTicks = clamp(
				intOr(root, "liveRefreshIntervalTicks", DEFAULT_LIVE_REFRESH_INTERVAL_TICKS),
				MIN_LIVE_REFRESH_INTERVAL_TICKS,
				MAX_LIVE_REFRESH_INTERVAL_TICKS
			);
			this.rememberSortMode = booleanOr(root, "rememberSortMode", true);
			this.lastSortMode = sortOr(root, "lastSortMode", StorageHubLimits.DEFAULT_SORT);
		} catch (Exception exception) {
			DekubsStorage.LOGGER.warn("Could not read config from {}, using defaults", this.path, exception);
		}
	}

	private static int intOr(JsonObject root, String key, int fallback) {
		try {
			JsonElement value = root.get(key);
			return value != null && value.isJsonPrimitive() ? value.getAsInt() : fallback;
		} catch (Exception exception) {
			return fallback;
		}
	}

	private static boolean booleanOr(JsonObject root, String key, boolean fallback) {
		try {
			JsonElement value = root.get(key);
			return value != null && value.isJsonPrimitive() ? value.getAsBoolean() : fallback;
		} catch (Exception exception) {
			return fallback;
		}
	}

	private static StorageSort sortOr(JsonObject root, String key, StorageSort fallback) {
		try {
			JsonElement value = root.get(key);
			if (value == null || !value.isJsonPrimitive()) {
				return fallback;
			}
			return StorageSort.valueOf(value.getAsString());
		} catch (Exception exception) {
			return fallback;
		}
	}

	private static int clamp(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}
}
