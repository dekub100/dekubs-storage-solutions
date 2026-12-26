package com.dekubs.dekubsstorage.registry;

import com.dekubs.dekubsstorage.DekubsStorage;
import com.dekubs.dekubsstorage.storage.DiskSummary;
import java.util.UUID;
import net.minecraft.core.Registry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;

public final class ModComponents {
	public static DataComponentType<UUID> DISK_ID;
	public static DataComponentType<DiskSummary> DISK_SUMMARY;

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
	}
}
