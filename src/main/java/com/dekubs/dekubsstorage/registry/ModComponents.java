package com.dekubs.dekubsstorage.registry;

import com.dekubs.dekubsstorage.DekubsStorage;
import com.dekubs.dekubsstorage.storage.DiskSummary;
import com.dekubs.dekubsstorage.storage.NetworkColor;
import com.mojang.serialization.Codec;
import java.util.UUID;
import net.minecraft.core.Registry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;

public final class ModComponents {
	public static DataComponentType<UUID> DISK_ID;
	public static DataComponentType<DiskSummary> DISK_SUMMARY;
	public static DataComponentType<UUID> BOUND_NETWORK;
	public static DataComponentType<String> BOUND_NETWORK_NAME;
	public static DataComponentType<NetworkColor> BOUND_NETWORK_COLOR;

	private static boolean registered;

	private ModComponents() {
	}

	public static void register() {
		if (registered) {
			return;
		}
		registered = true;
		DISK_ID = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			DekubsStorage.id("disk_id"),
			DataComponentType.<UUID>builder()
				.persistent(UUIDUtil.CODEC)
				.networkSynchronized(UUIDUtil.STREAM_CODEC)
				.build()
		);
		DISK_SUMMARY = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			DekubsStorage.id("disk_summary"),
			DataComponentType.<DiskSummary>builder()
				.persistent(DiskSummary.CODEC)
				.networkSynchronized(DiskSummary.STREAM_CODEC)
				.build()
		);
		BOUND_NETWORK = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			DekubsStorage.id("bound_network"),
			DataComponentType.<UUID>builder()
				.persistent(UUIDUtil.CODEC)
				.networkSynchronized(UUIDUtil.STREAM_CODEC)
				.build()
		);
		BOUND_NETWORK_NAME = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			DekubsStorage.id("bound_network_name"),
			DataComponentType.<String>builder()
				.persistent(Codec.STRING)
				.networkSynchronized(ByteBufCodecs.STRING_UTF8)
				.build()
		);
		BOUND_NETWORK_COLOR = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			DekubsStorage.id("bound_network_color"),
			DataComponentType.<NetworkColor>builder()
				.persistent(NetworkColor.CODEC)
				.networkSynchronized(NetworkColor.STREAM_CODEC)
				.build()
		);
	}
}
