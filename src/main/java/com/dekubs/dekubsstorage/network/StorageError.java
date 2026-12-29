package com.dekubs.dekubsstorage.network;

import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public enum StorageError {
	NONE,
	NOT_OWNER,
	INVALID_REQUEST,
	INVALID_DISK,
	ALREADY_INSTALLED,
	UNKNOWN_ITEM,
	DISK_NOT_FOUND,
	NO_DISKS,
	NO_SPACE,
	INVENTORY_FULL,
	RECIPE_NOT_FOUND,
	MISSING_INGREDIENTS,
	NOT_BOUND,
	DISCONNECTED,
	TERMINAL_IN_USE,
	SHARE_PLAYER_NOT_FOUND,
	SHARE_SELF,
	SHARE_ALREADY_EXISTS,
	SHARE_NOT_FOUND,
	SHARE_LIMIT_REACHED,
	INVALID_NAME,
	NETWORK_HAS_DISKS;

	public static final StreamCodec<ByteBuf, StorageError> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(
		StorageError::fromId,
		StorageError::id
	);

	public int id() {
		return this.ordinal();
	}

	public static StorageError fromId(int id) {
		StorageError[] values = values();
		if (id < 0 || id >= values.length) {
			return StorageError.INVALID_REQUEST;
		}
		return values[id];
	}

	public String translationKey() {
		return "gui.dekubs_storage.error." + this.name().toLowerCase(Locale.ROOT);
	}
}
