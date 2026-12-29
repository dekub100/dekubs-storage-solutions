package com.dekubs.dekubsstorage.client;

import com.dekubs.dekubsstorage.network.NetworkNamesPayload;
import com.dekubs.dekubsstorage.storage.NetworkColor;
import com.dekubs.dekubsstorage.storage.NetworkRecord;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

public final class NetworkNameCache {
	private record CachedNetwork(String customName, NetworkColor color) {
	}

	private static volatile Map<UUID, CachedNetwork> cache = Map.of();

	private NetworkNameCache() {
	}

	public static void replace(@Nullable NetworkNamesPayload payload) {
		Map<UUID, CachedNetwork> next = new HashMap<>();
		if (payload != null && payload.entries() != null) {
			for (NetworkNamesPayload.NetworkNameEntry entry : payload.entries()) {
				if (entry == null || entry.networkId() == null) {
					continue;
				}
				String name = entry.customName() == null ? "" : entry.customName();
				NetworkColor color = entry.color() == null ? NetworkColor.DEFAULT : entry.color();
				next.put(entry.networkId(), new CachedNetwork(name, color));
			}
		}
		cache = Map.copyOf(next);
	}

	public static Component displayName(@Nullable UUID networkId, @Nullable String cachedComponentName) {
		Map<UUID, CachedNetwork> entries = cache;
		if (networkId != null && entries.containsKey(networkId)) {
			CachedNetwork cached = entries.get(networkId);
			if (cached != null && cached.customName() != null && !cached.customName().isEmpty()) {
				return Component.literal(cached.customName());
			}
			return Component.translatable(NetworkRecord.DEFAULT_NAME_TRANSLATION_KEY);
		}
		if (cachedComponentName != null && !cachedComponentName.isEmpty()) {
			return Component.literal(cachedComponentName);
		}
		return Component.translatable(NetworkRecord.DEFAULT_NAME_TRANSLATION_KEY);
	}

	public static NetworkColor color(@Nullable UUID networkId, @Nullable NetworkColor cachedColor) {
		Map<UUID, CachedNetwork> entries = cache;
		if (networkId != null && entries.containsKey(networkId)) {
			CachedNetwork cached = entries.get(networkId);
			if (cached != null && cached.color() != null) {
				return cached.color();
			}
		}
		return cachedColor == null ? NetworkColor.DEFAULT : cachedColor;
	}

	public static Component swatch(NetworkColor color) {
		NetworkColor resolved = color == null ? NetworkColor.DEFAULT : color;
		return Component.literal("\u25A0").withColor(resolved.rgb());
	}
}
