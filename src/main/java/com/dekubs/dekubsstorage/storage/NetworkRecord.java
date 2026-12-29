package com.dekubs.dekubsstorage.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

public final class NetworkRecord {
	public static final String DEFAULT_NAME_TRANSLATION_KEY = "gui.dekubs_storage.default_network_name";
	public static final int MAX_NAME_LENGTH = 32;

	public static final Codec<NetworkRecord> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		UUIDUtil.CODEC.fieldOf("id").forGetter(NetworkRecord::id),
		UUIDUtil.CODEC.optionalFieldOf("owner").forGetter(record -> Optional.ofNullable(record.owner)),
		Codec.STRING.optionalFieldOf("name").forGetter(record -> Optional.ofNullable(record.name)),
		NetworkColor.CODEC.optionalFieldOf("color", NetworkColor.DEFAULT).forGetter(NetworkRecord::color),
		Codec.unboundedMap(UUIDUtil.STRING_CODEC, NetworkRole.CODEC)
			.optionalFieldOf("access", Map.<UUID, NetworkRole>of())
			.forGetter(NetworkRecord::access)
	).apply(instance, NetworkRecord::fromCodec));

	private final UUID id;
	private final @Nullable UUID owner;
	private @Nullable String name;
	private NetworkColor color;
	private final LinkedHashMap<UUID, NetworkRole> access = new LinkedHashMap<>();

	public NetworkRecord(UUID id, @Nullable UUID owner) {
		this.id = Objects.requireNonNull(id, "Network id must not be null");
		this.owner = owner;
		this.name = null;
		this.color = NetworkColor.DEFAULT;
	}

	NetworkRecord(UUID id, @Nullable UUID owner, @Nullable String name, NetworkColor color, Map<UUID, NetworkRole> access) {
		this.id = id;
		this.owner = owner;
		this.name = name;
		this.color = color == null ? NetworkColor.DEFAULT : color;
		if (access != null) {
			for (Map.Entry<UUID, NetworkRole> entry : access.entrySet()) {
				this.putAccess(entry.getKey(), entry.getValue());
			}
		}
	}

	private static NetworkRecord fromCodec(
		UUID id,
		Optional<UUID> owner,
		Optional<String> name,
		NetworkColor color,
		Map<UUID, NetworkRole> access
	) {
		return new NetworkRecord(id, owner.orElse(null), name.orElse(null), color, access);
	}

	private void putAccess(@Nullable UUID playerId, @Nullable NetworkRole role) {
		if (playerId == null || role == null || playerId.equals(this.owner)) {
			return;
		}
		this.access.put(playerId, role);
	}

	public boolean grantAccess(@Nullable UUID playerId, @Nullable NetworkRole role) {
		if (playerId == null || role == null || playerId.equals(this.owner)) {
			return false;
		}
		return this.access.put(playerId, role) != role;
	}

	public boolean revokeAccess(@Nullable UUID playerId) {
		return playerId != null && this.access.remove(playerId) != null;
	}

	public boolean hasFullAccess(@Nullable UUID playerId) {
		if (playerId == null) {
			return false;
		}
		if (this.isOwnedBy(playerId)) {
			return true;
		}
		return this.access.get(playerId) == NetworkRole.FULL;
	}

	public UUID id() {
		return this.id;
	}

	public @Nullable UUID owner() {
		return this.owner;
	}

	public @Nullable String name() {
		return this.name;
	}

	public NetworkColor color() {
		return this.color;
	}

	public boolean setColor(NetworkColor color) {
		NetworkColor normalized = color == null ? NetworkColor.DEFAULT : color;
		if (this.color == normalized) {
			return false;
		}
		this.color = normalized;
		return true;
	}

	public boolean rename(@Nullable String newName) {
		String normalized = normalizeName(newName);
		if (Objects.equals(this.name, normalized)) {
			return false;
		}
		this.name = normalized;
		return true;
	}

	public static @Nullable String normalizeName(@Nullable String rawName) {
		if (rawName == null) {
			return null;
		}
		String trimmed = rawName.trim();
		return trimmed.isEmpty() ? null : trimmed;
	}

	public boolean isOwnedBy(@Nullable UUID playerId) {
		return playerId != null && playerId.equals(this.owner);
	}

	public Component displayName() {
		return this.name != null ? Component.literal(this.name) : Component.translatable(DEFAULT_NAME_TRANSLATION_KEY);
	}

	public Map<UUID, NetworkRole> access() {
		return Collections.unmodifiableMap(new LinkedHashMap<>(this.access));
	}
}
