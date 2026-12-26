package com.dekubs.dekubsstorage.registry;

import com.dekubs.dekubsstorage.DekubsStorage;
import com.dekubs.dekubsstorage.block.StorageHubBlock;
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
	}
}
