package com.dekubs.dekubsstorage.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;

public enum NetworkRole {
	FULL("full");

	public static final Codec<NetworkRole> CODEC = Codec.STRING.comapFlatMap(
		NetworkRole::fromSerializedName,
		NetworkRole::serializedName
	);

	private final String serializedName;

	NetworkRole(String serializedName) {
		this.serializedName = serializedName;
	}

	public String serializedName() {
		return this.serializedName;
	}

	private static DataResult<NetworkRole> fromSerializedName(String serializedName) {
		for (NetworkRole role : values()) {
			if (role.serializedName.equals(serializedName)) {
				return DataResult.success(role);
			}
		}
		return DataResult.error(() -> "Unknown network role: " + serializedName);
	}
}
