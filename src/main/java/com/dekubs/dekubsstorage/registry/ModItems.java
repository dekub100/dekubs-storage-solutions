package com.dekubs.dekubsstorage.registry;

import com.dekubs.dekubsstorage.DekubsStorage;
import com.dekubs.dekubsstorage.item.DiskItem;
import com.dekubs.dekubsstorage.item.WirelessTerminalItem;
import com.dekubs.dekubsstorage.storage.DiskSummary;
import com.dekubs.dekubsstorage.storage.DiskTier;
import com.dekubs.dekubsstorage.storage.DiskTiers;
import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

public final class ModItems {
	private record DiskDefinition(String id, int capacity) {
	}

	private static final List<DiskDefinition> DISK_DEFINITIONS = List.of(
		new DiskDefinition("disk_tier_1", 1_000),
		new DiskDefinition("disk_tier_2", 5_000),
		new DiskDefinition("disk_tier_3", 25_000),
		new DiskDefinition("disk_tier_4", 100_000),
		new DiskDefinition("disk_tier_5", 250_000)
	);

	public static Item STORAGE_CHIP;
	public static WirelessTerminalItem WIRELESS_TERMINAL;

	private static boolean registered;

	private ModItems() {
	}

	public static void register() {
		if (registered) {
			return;
		}
		registered = true;
		ResourceKey<Item> chipKey = ResourceKey.create(Registries.ITEM, DekubsStorage.id("storage_chip"));
		STORAGE_CHIP = Registry.register(
			BuiltInRegistries.ITEM,
			chipKey,
			new Item(new Item.Properties().setId(chipKey))
		);
		ResourceKey<Item> terminalKey = ResourceKey.create(Registries.ITEM, DekubsStorage.id("wireless_terminal"));
		WIRELESS_TERMINAL = Registry.register(
			BuiltInRegistries.ITEM,
			terminalKey,
			new WirelessTerminalItem(new Item.Properties().setId(terminalKey).stacksTo(1))
		);
		for (DiskDefinition definition : DISK_DEFINITIONS) {
			ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, DekubsStorage.id(definition.id()));
			Item item = Registry.register(
				BuiltInRegistries.ITEM,
				key,
				new DiskItem(new Item.Properties()
					.setId(key)
					.stacksTo(1)
					.component(ModComponents.DISK_SUMMARY, new DiskSummary(definition.capacity(), 0)))
			);
			DiskTier tier = DiskTiers.register(definition.id(), definition.capacity(), item);
			DekubsStorage.LOGGER.debug("Registered disk tier {} with capacity {}", tier.id(), tier.capacity());
		}
	}
}
