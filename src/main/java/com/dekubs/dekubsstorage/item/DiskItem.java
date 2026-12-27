package com.dekubs.dekubsstorage.item;

import com.dekubs.dekubsstorage.registry.ModComponents;
import com.dekubs.dekubsstorage.storage.DiskStore;
import com.dekubs.dekubsstorage.storage.DiskTier;
import com.dekubs.dekubsstorage.storage.DiskTiers;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class DiskItem extends Item {
	public DiskItem(Properties properties) {
		super(properties);
	}

	@Override
	public void onCraftedPostProcess(ItemStack stack, Level level) {
		super.onCraftedPostProcess(stack, level);
		if (!(level instanceof ServerLevel serverLevel)) {
			return;
		}
		DiskTier tier = DiskTiers.forItem(stack);
		if (tier == null) {
			return;
		}
		DiskStore store = DiskStore.get(serverLevel);
		UUID diskId = stack.get(ModComponents.DISK_ID);
		if (diskId != null) {
			store.raiseCapacityForCraft(diskId, tier.capacity());
		}
		store.refreshSummary(stack);
	}
}
