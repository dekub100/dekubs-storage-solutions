package com.dekubs.dekubsstorage.registry;

import com.dekubs.dekubsstorage.DekubsStorage;
import com.dekubs.dekubsstorage.block.StorageHubBlockEntity;
import com.dekubs.dekubsstorage.block.WirelessAccessPointBlockEntity;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;

public final class ModBlockEntities {
	public static BlockEntityType<StorageHubBlockEntity> STORAGE_HUB;
	public static BlockEntityType<WirelessAccessPointBlockEntity> WIRELESS_ACCESS_POINT;

	private static boolean registered;

	private ModBlockEntities() {
	}

	public static void register() {
		if (registered) {
			return;
		}
		registered = true;
		STORAGE_HUB = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE,
			DekubsStorage.id("storage_hub"),
			FabricBlockEntityTypeBuilder.create(StorageHubBlockEntity::new, ModBlocks.STORAGE_HUB).build()
		);
		WIRELESS_ACCESS_POINT = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE,
			DekubsStorage.id("wireless_access_point"),
			FabricBlockEntityTypeBuilder.create(WirelessAccessPointBlockEntity::new, ModBlocks.WIRELESS_ACCESS_POINT).build()
		);
		ItemStorage.SIDED.registerForBlockEntity(
			(blockEntity, side) -> blockEntity.getItemStorage(side),
			WIRELESS_ACCESS_POINT
		);
	}
}
