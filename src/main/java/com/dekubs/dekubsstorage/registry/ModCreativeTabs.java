package com.dekubs.dekubsstorage.registry;

import com.dekubs.dekubsstorage.storage.DiskTier;
import com.dekubs.dekubsstorage.storage.DiskTiers;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.world.item.CreativeModeTabs;

public final class ModCreativeTabs {
	private static boolean registered;

	private ModCreativeTabs() {
	}

	public static void register() {
		if (registered) {
			return;
		}
		registered = true;
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(output -> {
			output.accept(ModBlocks.STORAGE_HUB_ITEM);
			output.accept(ModBlocks.WIRELESS_ACCESS_POINT_ITEM);
			output.accept(ModBlocks.NETWORK_MANAGER_ITEM);
		});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(output -> {
			output.accept(ModItems.WIRELESS_TERMINAL);
		});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(output -> {
			output.accept(ModItems.STORAGE_CHIP);
			for (DiskTier tier : DiskTiers.all()) {
				output.accept(tier.item());
			}
		});
	}
}
