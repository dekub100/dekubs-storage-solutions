package com.dekubs.dekubsstorage.client;

import com.dekubs.dekubsstorage.network.NetworkNamesPayload;
import com.dekubs.dekubsstorage.storage.NetworkRecord;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

public final class NetworkNameCache {
	private static volatile Map<UUID, String> customNames = Map.of();

	private NetworkNameCache() {
	}

	public static void replace(@Nullable NetworkNamesPayload payload) {
		Map<UUID, String> next = new HashMap<>();
		if (payload != null && payload.entries() != null) {
			for (NetworkNamesPayload.NetworkNameEntry entry : payload.entries()) {
				if (entry == null || entry.networkId() == null) {
					continue;
				}
				next.put(entry.networkId(), entry.customName() == null ? "" : entry.customName());
			}
		}
		customNames = Map.copyOf(next);
	}

	public static Component displayName(@Nullable UUID networkId, @Nullable String cachedComponentName) {
		Map<UUID, String> names = customNames;
		if (networkId != null && names.containsKey(networkId)) {
			String customName = names.get(networkId);
			if (customName != null && !customName.isEmpty()) {
				return Component.literal(customName);
			}
			return Component.translatable(NetworkRecord.DEFAULT_NAME_TRANSLATION_KEY);
		}
		if (cachedComponentName != null && !cachedComponentName.isEmpty()) {
			return Component.literal(cachedComponentName);
		}
		return Component.translatable(NetworkRecord.DEFAULT_NAME_TRANSLATION_KEY);
	}
}
