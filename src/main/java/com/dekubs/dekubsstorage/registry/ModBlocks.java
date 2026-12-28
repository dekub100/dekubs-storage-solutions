package com.dekubs.dekubsstorage.registry;

import com.dekubs.dekubsstorage.DekubsStorage;
import com.dekubs.dekubsstorage.block.StorageHubBlock;
import com.dekubs.dekubsstorage.block.WirelessAccessPointBlock;
import com.dekubs.dekubsstorage.item.WirelessAccessPointItem;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

public final class ModBlocks {
	public static Block STORAGE_HUB;
	public static BlockItem STORAGE_HUB_ITEM;
	public static Block WIRELESS_ACCESS_POINT;
	public static WirelessAccessPointItem WIRELESS_ACCESS_POINT_ITEM;

	private static boolean registered;

	private ModBlocks() {
	}

	public static void register() {
		if (registered) {
			return;
		}
		registered = true;
		ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, DekubsStorage.id("storage_hub"));
		STORAGE_HUB = Registry.register(
			BuiltInRegistries.BLOCK,
			blockKey,
			new StorageHubBlock(BlockBehaviour.Properties.of()
				.setId(blockKey)
				.strength(3.5F)
				.requiresCorrectToolForDrops()
				.sound(SoundType.METAL))
		);
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, DekubsStorage.id("storage_hub"));
		STORAGE_HUB_ITEM = Registry.register(
			BuiltInRegistries.ITEM,
			itemKey,
			new BlockItem(STORAGE_HUB, new Item.Properties()
				.setId(itemKey)
				.useBlockDescriptionPrefix())
		);
		ResourceKey<Block> accessPointBlockKey = ResourceKey.create(Registries.BLOCK, DekubsStorage.id("wireless_access_point"));
		WIRELESS_ACCESS_POINT = Registry.register(
			BuiltInRegistries.BLOCK,
			accessPointBlockKey,
			new WirelessAccessPointBlock(BlockBehaviour.Properties.of()
				.setId(accessPointBlockKey)
				.strength(3.5F)
				.requiresCorrectToolForDrops()
				.sound(SoundType.METAL))
		);
		ResourceKey<Item> accessPointItemKey = ResourceKey.create(Registries.ITEM, DekubsStorage.id("wireless_access_point"));
		WIRELESS_ACCESS_POINT_ITEM = Registry.register(
			BuiltInRegistries.ITEM,
			accessPointItemKey,
			new WirelessAccessPointItem(WIRELESS_ACCESS_POINT, new Item.Properties()
				.setId(accessPointItemKey)
				.stacksTo(1)
				.useBlockDescriptionPrefix())
		);
	}
}
