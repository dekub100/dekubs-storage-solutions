package com.dekubs.dekubsstorage.gametest;

import com.dekubs.dekubsstorage.block.StorageHubBlockEntity;
import com.dekubs.dekubsstorage.registry.ModBlocks;
import com.dekubs.dekubsstorage.storage.DiskStore;
import com.dekubs.dekubsstorage.storage.DiskTier;
import com.dekubs.dekubsstorage.storage.DiskTiers;
import com.dekubs.dekubsstorage.storage.NetworkRecord;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

public class StorageGameTests {
	@GameTest(maxTicks = 60)
	public void placingHubCreatesOwnedNetwork(GameTestHelper helper) {
		Player player = helper.makeMockServerPlayer(GameType.SURVIVAL);
		BlockPos hubPos = new BlockPos(2, 2, 2);
		helper.placeAt(player, new ItemStack(ModBlocks.STORAGE_HUB_ITEM), hubPos.below(), Direction.UP);

		helper.assertBlockPresent(ModBlocks.STORAGE_HUB, hubPos);
		StorageHubBlockEntity hub = helper.getBlockEntity(hubPos, StorageHubBlockEntity.class);
		UUID networkId = hub.getNetworkId();
		helper.assertTrue(networkId != null, "Placing a hub should assign a network id");
		NetworkRecord network = DiskStore.get(helper.getLevel()).getNetwork(networkId);
		helper.assertTrue(network != null, "Placing a hub should create a network record");
		helper.assertValueEqual(player.getUUID(), network.owner(), "Placing player should own the network");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void installedDiskStoresItems(GameTestHelper helper) {
		Player player = helper.makeMockServerPlayer(GameType.SURVIVAL);
		BlockPos hubPos = new BlockPos(2, 2, 2);
		helper.placeAt(player, new ItemStack(ModBlocks.STORAGE_HUB_ITEM), hubPos.below(), Direction.UP);
		StorageHubBlockEntity hub = helper.getBlockEntity(hubPos, StorageHubBlockEntity.class);
		UUID networkId = hub.getNetworkId();
		helper.assertTrue(networkId != null, "Placing a hub should assign a network id");

		DiskTier tier = DiskTiers.all().getFirst();
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(tier.item()));
		helper.useBlock(hubPos, player);

		DiskStore store = DiskStore.get(helper.getLevel());
		ItemStack installed = store.installedDiskAt(networkId, 0);
		helper.assertTrue(installed != null && !installed.isEmpty(), "Using a disk on the hub should install it in slot 0");
		helper.assertTrue(player.getMainHandItem().isEmpty(), "Installing a disk should consume it from the player hand");
		int deposited = store.deposit(networkId, new ItemStack(Items.DIAMOND), 12);
		helper.assertValueEqual(12, deposited, "Deposit should accept items into the installed disk");
		int taken = store.take(networkId, new ItemStack(Items.DIAMOND), 5);
		helper.assertValueEqual(5, taken, "Taking should remove stored items");
		helper.assertValueEqual(7L, store.summary(networkId).stored(), "Network summary should show the remaining stored count");
		helper.succeed();
	}
}
