package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.storage.NetworkColor;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record NetworkPickerEntry(UUID networkId, String name, String role, NetworkColor color) {
	public static final StreamCodec<RegistryFriendlyByteBuf, NetworkPickerEntry> STREAM_CODEC = StreamCodec.composite(
		UUIDUtil.STREAM_CODEC,
		NetworkPickerEntry::networkId,
		ByteBufCodecs.stringUtf8(StorageHubLimits.MAX_NETWORK_NAME_LENGTH),
		NetworkPickerEntry::name,
		ByteBufCodecs.stringUtf8(StorageHubLimits.MAX_ROLE_LENGTH),
		NetworkPickerEntry::role,
		NetworkColor.STREAM_CODEC,
		NetworkPickerEntry::color,
		NetworkPickerEntry::new
	);
}
