package com.dekubs.dekubsstorage.gametest;

import com.dekubs.dekubsstorage.DekubsStorage;
import com.dekubs.dekubsstorage.block.StorageHubBlockEntity;
import com.dekubs.dekubsstorage.block.WirelessAccessPointBlockEntity;
import com.dekubs.dekubsstorage.menu.NetworkManagerMenu;
import com.dekubs.dekubsstorage.menu.WirelessAccessPointMenu;
import com.dekubs.dekubsstorage.registry.ModBlocks;
import com.dekubs.dekubsstorage.registry.ModComponents;
import com.dekubs.dekubsstorage.storage.DiskStore;
import com.dekubs.dekubsstorage.storage.DiskTier;
import com.dekubs.dekubsstorage.storage.DiskTiers;
import com.dekubs.dekubsstorage.storage.EndpointLocation;
import com.dekubs.dekubsstorage.storage.HubRecord;
import com.dekubs.dekubsstorage.storage.NetworkRole;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public class StorageGameTests {
	private static final BlockPos HUB_POS = new BlockPos(2, 2, 2);

	private static StorageHubBlockEntity placeHub(GameTestHelper helper, Player player) {
		helper.placeAt(player, new ItemStack(ModBlocks.STORAGE_HUB_ITEM), HUB_POS.below(), Direction.UP);
		helper.assertBlockPresent(ModBlocks.STORAGE_HUB, HUB_POS);
		return helper.getBlockEntity(HUB_POS, StorageHubBlockEntity.class);
	}

	private static StorageHubBlockEntity placeHubAt(GameTestHelper helper, Player player, BlockPos pos) {
		helper.placeAt(player, new ItemStack(ModBlocks.STORAGE_HUB_ITEM), pos.below(), Direction.UP);
		helper.assertBlockPresent(ModBlocks.STORAGE_HUB, pos);
		return helper.getBlockEntity(pos, StorageHubBlockEntity.class);
	}

	@GameTest(maxTicks = 60)
	public void placingHubCreatesUnboundHubWithoutNetwork(GameTestHelper helper) {
		Player player = helper.makeMockServerPlayer(GameType.SURVIVAL);
		StorageHubBlockEntity hub = placeHub(helper, player);

		DiskStore store = DiskStore.get(helper.getLevel());
		UUID hubId = hub.getHubId();
		helper.assertTrue(hubId != null, "Placing a hub should assign a hub id");
		HubRecord hubRecord = store.getHub(hubId);
		helper.assertTrue(hubRecord != null, "Placing a hub should create a hub record");
		helper.assertTrue(hubRecord.boundNetwork() == null, "Placed hubs start unbound");
		EndpointLocation expectedLocation = new EndpointLocation(
			helper.getLevel().dimension().identifier(),
			helper.absolutePos(HUB_POS)
		);
		helper.assertValueEqual(hubRecord.location(), expectedLocation, "Placed hubs should record their dimension and position");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void commandPlacedHubCreatesRecordOnFirstInteraction(GameTestHelper helper) {
		Player player = helper.makeMockServerPlayer(GameType.SURVIVAL);
		helper.setBlock(HUB_POS, ModBlocks.STORAGE_HUB);
		StorageHubBlockEntity hub = helper.getBlockEntity(HUB_POS, StorageHubBlockEntity.class);
		DiskStore store = DiskStore.get(helper.getLevel());
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DiskTiers.byId("disk_tier_1").item()));
		helper.useBlock(HUB_POS, player);

		UUID hubId = hub.getHubId();
		helper.assertTrue(hubId != null, "Interacting with a command-placed hub should assign a hub id");
		helper.assertTrue(store.getHub(hubId) != null, "Interacting with a command-placed hub should create its hub record");
		helper.assertTrue(store.hubInstalledDisks(hubId).size() == 1, "The disk should install into the lazy hub record");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void installDiskOnUnboundHubThenBindAndUseNetwork(GameTestHelper helper) {
		Player player = helper.makeMockServerPlayer(GameType.SURVIVAL);
		StorageHubBlockEntity hub = placeHub(helper, player);
		UUID hubId = hub.getHubId();
		helper.assertTrue(hubId != null, "Hub id missing");

		DiskTier tier = DiskTiers.all().getFirst();
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(tier.item()));
		helper.useBlock(HUB_POS, player);

		DiskStore store = DiskStore.get(helper.getLevel());
		ItemStack installed = store.installedDiskAt(hubId, 0);
		helper.assertTrue(installed != null && !installed.isEmpty(), "Using a disk on an unbound hub should install it in slot 0");
		helper.assertTrue(player.getMainHandItem().isEmpty(), "Installing a disk should consume it from the player hand");

		UUID networkId = UUID.randomUUID();
		store.getOrCreateNetwork(networkId, player.getUUID());
		helper.assertTrue(store.bindHub(hubId, networkId), "Binding the hub should succeed");
		int deposited = store.deposit(networkId, new ItemStack(Items.DIAMOND), 12);
		helper.assertValueEqual(deposited, 12, "Deposit should accept items into the bound hub's disk");
		int taken = store.take(networkId, new ItemStack(Items.DIAMOND), 5);
		helper.assertValueEqual(taken, 5, "Taking should remove stored items");
		helper.assertValueEqual(store.summary(networkId).stored(), 7L, "Network summary should show the remaining stored count");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void changingHubNetworkMovesOnlyThatHubAndItsDisks(GameTestHelper helper) {
		Player player = helper.makeMockServerPlayer(GameType.SURVIVAL);
		BlockPos secondPos = new BlockPos(3, 2, 2);
		StorageHubBlockEntity firstHub = placeHub(helper, player);
		StorageHubBlockEntity secondHub = placeHubAt(helper, player, secondPos);
		DiskStore store = DiskStore.get(helper.getLevel());
		UUID firstHubId = firstHub.ensureHubRecord(store);
		UUID secondHubId = secondHub.ensureHubRecord(store);
		UUID oldNetwork = UUID.randomUUID();
		UUID newNetwork = UUID.randomUUID();
		store.getOrCreateNetwork(oldNetwork, player.getUUID());
		store.getOrCreateNetwork(newNetwork, player.getUUID());
		store.bindHub(firstHubId, oldNetwork);
		store.bindHub(secondHubId, oldNetwork);
		ItemStack firstDisk = new ItemStack(DiskTiers.byId("disk_tier_1").item());
		ItemStack secondDisk = new ItemStack(DiskTiers.byId("disk_tier_2").item());
		helper.assertValueEqual(store.installDisk(firstHubId, 0, firstDisk), DiskStore.InstallResult.SUCCESS, "first disk install");
		helper.assertValueEqual(store.installDisk(secondHubId, 0, secondDisk), DiskStore.InstallResult.SUCCESS, "second disk install");

		helper.assertTrue(store.bindHub(firstHubId, newNetwork), "Moving hub should succeed");
		helper.assertValueEqual(store.summary(oldNetwork).capacity(), 5_000L, "Old network keeps second hub capacity");
		helper.assertValueEqual(store.summary(oldNetwork).stored(), 0L, "Old network starts empty");
		helper.assertValueEqual(store.summary(newNetwork).capacity(), 1_000L, "New network gains first hub capacity");
		helper.assertValueEqual(store.boundHubCount(oldNetwork), 1, "Old network keeps one hub");
		helper.assertValueEqual(store.boundHubCount(newNetwork), 1, "New network has one hub");
		helper.assertTrue(store.installedDiskAt(firstHubId, 0) != null, "Moved hub keeps its disk");
		helper.assertTrue(store.installedDiskAt(secondHubId, 0) != null, "Other hub keeps its disk");
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void breakingHubDropsPlainItemAndDisksAndLeavesOtherHubIntact(GameTestHelper helper) {
		Player player = helper.makeMockServerPlayer(GameType.SURVIVAL);
		BlockPos secondPos = new BlockPos(3, 2, 2);
		StorageHubBlockEntity firstHub = placeHub(helper, player);
		StorageHubBlockEntity secondHub = placeHubAt(helper, player, secondPos);
		DiskStore store = DiskStore.get(helper.getLevel());
		UUID firstHubId = firstHub.ensureHubRecord(store);
		UUID secondHubId = secondHub.ensureHubRecord(store);
		UUID networkId = UUID.randomUUID();
		store.getOrCreateNetwork(networkId, player.getUUID());
		store.bindHub(firstHubId, networkId);
		ItemStack firstDisk = new ItemStack(DiskTiers.byId("disk_tier_1").item());
		ItemStack secondDisk = new ItemStack(DiskTiers.byId("disk_tier_2").item());
		helper.assertValueEqual(store.installDisk(firstHubId, 0, firstDisk), DiskStore.InstallResult.SUCCESS, "first disk install");
		UUID firstDiskId = firstDisk.get(ModComponents.DISK_ID);
		helper.assertValueEqual(store.deposit(networkId, new ItemStack(Items.STONE), 50), 50, "deposit");
		store.bindHub(secondHubId, networkId);
		helper.assertValueEqual(store.installDisk(secondHubId, 0, secondDisk), DiskStore.InstallResult.SUCCESS, "second disk install");

		BlockPos absoluteHubPos = helper.absolutePos(HUB_POS);
		helper.getLevel().destroyBlock(absoluteHubPos, true, null);
		helper.assertBlockNotPresent(ModBlocks.STORAGE_HUB, HUB_POS);
		helper.assertTrue(store.getHub(firstHubId) == null, "Broken hub record should be removed");
		helper.assertFalse(store.isInstalled(firstDiskId), "Dropped disk is no longer installed");
		helper.assertTrue(store.getRecord(firstDiskId) != null, "Dropped non-empty disk record remains");
		helper.assertValueEqual(store.getRecord(firstDiskId).storedCount(), 50, "Dropped disk keeps its stored items");
		helper.assertTrue(store.getUninstalledRecords().containsKey(firstDiskId), "Dropped disk appears as an orphan record");
		helper.assertTrue(store.getHub(secondHubId) != null, "Other hub record remains");
		helper.assertValueEqual(store.summary(networkId).capacity(), 5_000L, "Other hub storage stays on network");
		helper.assertValueEqual(store.summary(networkId).stored(), 0L, "Other hub was not touched by the break");

		List<ItemEntity> items = helper.getLevel().getEntities(
			EntityTypes.ITEM,
			new AABB(absoluteHubPos).inflate(3.0),
			Entity::isAlive
		);
		boolean foundHubItem = false;
		boolean foundDisk = false;
		for (ItemEntity item : items) {
			ItemStack stack = item.getItem();
			if (stack.is(ModBlocks.STORAGE_HUB_ITEM)) {
				foundHubItem = true;
				helper.assertTrue(!stack.has(ModComponents.BOUND_NETWORK), "Dropped hub item is plain and unbound");
			}
			if (stack.is(DiskTiers.byId("disk_tier_1").item())
				&& firstDiskId != null
				&& firstDiskId.equals(stack.get(ModComponents.DISK_ID))) {
				foundDisk = true;
			}
		}
		helper.assertTrue(foundHubItem, "Breaking a hub should drop a hub item");
		helper.assertTrue(foundDisk, "Breaking a hub should drop its installed disk");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void endpointBreakGuardsCheckAccessAndCreativeBypass(GameTestHelper helper) {
		Player owner = helper.makeMockPlayer(GameType.SURVIVAL);
		Player friend = helper.makeMockPlayer(GameType.SURVIVAL);
		Player stranger = helper.makeMockPlayer(GameType.SURVIVAL);
		Player creativeStranger = helper.makeMockPlayer(GameType.CREATIVE);
		BlockPos wapPos = new BlockPos(3, 2, 2);
		StorageHubBlockEntity hub = placeHub(helper, owner);
		helper.placeAt(owner, new ItemStack(ModBlocks.WIRELESS_ACCESS_POINT_ITEM), wapPos.below(), Direction.UP);
		helper.assertBlockPresent(ModBlocks.WIRELESS_ACCESS_POINT, wapPos);
		WirelessAccessPointBlockEntity accessPoint = helper.getBlockEntity(wapPos, WirelessAccessPointBlockEntity.class);
		DiskStore store = DiskStore.get(helper.getLevel());
		UUID hubId = hub.ensureHubRecord(store);
		UUID networkId = UUID.randomUUID();
		store.getOrCreateNetwork(networkId, owner.getUUID());
		store.bindHub(hubId, networkId);
		store.grantNetworkAccess(networkId, friend.getUUID(), NetworkRole.FULL);
		accessPoint.setBinding(networkId, owner.getUUID());

		BlockPos absoluteHubPos = helper.absolutePos(HUB_POS);
		BlockPos absoluteWapPos = helper.absolutePos(wapPos);
		BlockState hubState = helper.getLevel().getBlockState(absoluteHubPos);
		BlockState wapState = helper.getLevel().getBlockState(absoluteWapPos);
		BlockEntity hubEntity = helper.getLevel().getBlockEntity(absoluteHubPos);
		BlockEntity wapEntity = helper.getLevel().getBlockEntity(absoluteWapPos);

		helper.assertTrue(breakAllowed(helper, owner, absoluteHubPos, hubState, hubEntity), "Owner can break bound hub");
		helper.assertFalse(breakAllowed(helper, friend, absoluteHubPos, hubState, hubEntity), "Shared player cannot break bound hub");
		helper.assertFalse(breakAllowed(helper, stranger, absoluteHubPos, hubState, hubEntity), "Stranger cannot break bound hub");
		helper.assertTrue(breakAllowed(helper, creativeStranger, absoluteHubPos, hubState, hubEntity), "Creative bypasses hub guard");

		helper.assertTrue(breakAllowed(helper, owner, absoluteWapPos, wapState, wapEntity), "Owner can break bound access point");
		helper.assertTrue(breakAllowed(helper, friend, absoluteWapPos, wapState, wapEntity), "Shared player can break bound access point");
		helper.assertFalse(breakAllowed(helper, stranger, absoluteWapPos, wapState, wapEntity), "Stranger cannot break bound access point");
		helper.assertTrue(breakAllowed(helper, creativeStranger, absoluteWapPos, wapState, wapEntity), "Creative bypasses access point guard");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void unboundEndpointsCanBeBrokenByAnyPlayer(GameTestHelper helper) {
		Player owner = helper.makeMockPlayer(GameType.SURVIVAL);
		Player stranger = helper.makeMockPlayer(GameType.SURVIVAL);
		BlockPos wapPos = new BlockPos(3, 2, 2);
		StorageHubBlockEntity hub = placeHub(helper, owner);
		helper.placeAt(owner, new ItemStack(ModBlocks.WIRELESS_ACCESS_POINT_ITEM), wapPos.below(), Direction.UP);
		WirelessAccessPointBlockEntity accessPoint = helper.getBlockEntity(wapPos, WirelessAccessPointBlockEntity.class);
		DiskStore store = DiskStore.get(helper.getLevel());
		UUID hubId = hub.ensureHubRecord(store);
		helper.assertTrue(store.getHub(hubId).boundNetwork() == null, "Hub starts unbound");
		helper.assertTrue(accessPoint.getBoundNetwork() == null, "Access point starts unbound");

		BlockPos absoluteHubPos = helper.absolutePos(HUB_POS);
		BlockPos absoluteWapPos = helper.absolutePos(wapPos);
		helper.assertTrue(
			breakAllowed(
				helper,
				stranger,
				absoluteHubPos,
				helper.getLevel().getBlockState(absoluteHubPos),
				helper.getLevel().getBlockEntity(absoluteHubPos)
			),
			"Unbound hub can be broken by any player"
		);
		helper.assertTrue(
			breakAllowed(
				helper,
				stranger,
				absoluteWapPos,
				helper.getLevel().getBlockState(absoluteWapPos),
				helper.getLevel().getBlockEntity(absoluteWapPos)
			),
			"Unbound access point can be broken by any player"
		);
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void boundAccessPointLocationIsTrackedUntilBreak(GameTestHelper helper) {
		Player player = helper.makeMockServerPlayer(GameType.SURVIVAL);
		BlockPos wapPos = new BlockPos(3, 2, 2);
		helper.placeAt(player, new ItemStack(ModBlocks.WIRELESS_ACCESS_POINT_ITEM), wapPos.below(), Direction.UP);
		helper.assertBlockPresent(ModBlocks.WIRELESS_ACCESS_POINT, wapPos);
		WirelessAccessPointBlockEntity accessPoint = helper.getBlockEntity(wapPos, WirelessAccessPointBlockEntity.class);
		DiskStore store = DiskStore.get(helper.getLevel());
		UUID networkId = UUID.randomUUID();
		store.getOrCreateNetwork(networkId, player.getUUID());
		accessPoint.setBinding(networkId, player.getUUID());
		EndpointLocation expectedLocation = new EndpointLocation(
			helper.getLevel().dimension().identifier(),
			helper.absolutePos(wapPos)
		);
		helper.assertValueEqual(store.accessPointsForNetwork(networkId).size(), 1, "Bound access point should register one location");
		helper.assertValueEqual(
			store.accessPointsForNetwork(networkId).getFirst().location(),
			expectedLocation,
			"Access point location should match its dimension and coordinates"
		);

		BlockPos absoluteWapPos = helper.absolutePos(wapPos);
		helper.getLevel().destroyBlock(absoluteWapPos, true, null);
		helper.assertTrue(store.accessPointsForNetwork(networkId).isEmpty(), "Breaking an access point should remove its location record");
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void breakingAccessPointDoesNotDropGhostFilter(GameTestHelper helper) {
		Player player = helper.makeMockServerPlayer(GameType.SURVIVAL);
		BlockPos wapPos = new BlockPos(3, 2, 2);
		helper.placeAt(player, new ItemStack(ModBlocks.WIRELESS_ACCESS_POINT_ITEM), wapPos.below(), Direction.UP);
		helper.assertBlockPresent(ModBlocks.WIRELESS_ACCESS_POINT, wapPos);
		WirelessAccessPointBlockEntity accessPoint = helper.getBlockEntity(wapPos, WirelessAccessPointBlockEntity.class);
		accessPoint.setFilter(new ItemStack(Items.DIRT));
		accessPoint.setItem(WirelessAccessPointBlockEntity.INSERT_SLOT, new ItemStack(Items.STONE, 3));

		BlockPos absoluteWapPos = helper.absolutePos(wapPos);
		helper.getLevel().destroyBlock(absoluteWapPos, true, null);
		helper.assertBlockNotPresent(ModBlocks.WIRELESS_ACCESS_POINT, wapPos);

		List<ItemEntity> items = helper.getLevel().getEntities(
			EntityTypes.ITEM,
			new AABB(absoluteWapPos).inflate(3.0),
			Entity::isAlive
		);
		boolean foundAccessPoint = false;
		boolean foundInsertLeftover = false;
		for (ItemEntity item : items) {
			ItemStack stack = item.getItem();
			helper.assertTrue(!stack.is(Items.DIRT), "Breaking an access point must not drop the ghost filter");
			if (stack.is(ModBlocks.WIRELESS_ACCESS_POINT_ITEM)) {
				foundAccessPoint = true;
				helper.assertTrue(!stack.has(ModComponents.BOUND_NETWORK), "Dropped access point item is plain");
			}
			if (stack.is(Items.STONE)) {
				foundInsertLeftover = true;
			}
		}
		helper.assertTrue(foundAccessPoint, "Breaking an access point should drop its block item");
		helper.assertTrue(foundInsertLeftover, "Breaking an access point should drop insert slot leftovers");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void shiftClickingPlayerStackSetsFilterWithoutMovingStack(GameTestHelper helper) {
		Player player = helper.makeMockServerPlayer(GameType.SURVIVAL);
		BlockPos wapPos = new BlockPos(3, 2, 2);
		helper.placeAt(player, new ItemStack(ModBlocks.WIRELESS_ACCESS_POINT_ITEM), wapPos.below(), Direction.UP);
		helper.assertBlockPresent(ModBlocks.WIRELESS_ACCESS_POINT, wapPos);
		WirelessAccessPointBlockEntity accessPoint = helper.getBlockEntity(wapPos, WirelessAccessPointBlockEntity.class);
		BlockPos absoluteWapPos = helper.absolutePos(wapPos);
		player.setPos(absoluteWapPos.getX() + 0.5, absoluteWapPos.getY() + 0.5, absoluteWapPos.getZ() + 0.5);
		accessPoint.setFilter(new ItemStack(Items.STONE));
		player.getInventory().setItem(9, new ItemStack(Items.DIRT, 5));
		WirelessAccessPointMenu menu = new WirelessAccessPointMenu(1, player.getInventory(), accessPoint, player);

		ItemStack result = menu.quickMoveStack(player, WirelessAccessPointMenu.PLAYER_SLOT_START);
		helper.assertTrue(result.isEmpty(), "Shift-click filter set returns no moved stack");
		helper.assertTrue(accessPoint.getFilter().is(Items.DIRT), "Shift-clicking a player stack sets the ghost filter");
		helper.assertValueEqual(accessPoint.getFilter().getCount(), 1, "Ghost filter is normalized to count 1");
		helper.assertValueEqual(player.getInventory().getItem(9).getCount(), 5, "Shift-clicking leaves the player stack in place");
		helper.assertTrue(accessPoint.getItem(WirelessAccessPointBlockEntity.INSERT_SLOT).isEmpty(), "Shift-clicking does not deposit into the insert slot");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void networkManagerMenuClosesWhenBlockRemoved(GameTestHelper helper) {
		BlockPos managerPos = new BlockPos(2, 2, 2);
		helper.setBlock(managerPos, ModBlocks.NETWORK_MANAGER);
		BlockPos absoluteManagerPos = helper.absolutePos(managerPos);
		helper.assertTrue(
			helper.getLevel().getBlockState(absoluteManagerPos).getMenuProvider(helper.getLevel(), absoluteManagerPos) != null,
			"Network manager block provides a menu"
		);
		Player player = helper.makeMockServerPlayer(GameType.SURVIVAL);
		player.setPos(absoluteManagerPos.getX() + 0.5, absoluteManagerPos.getY() + 0.5, absoluteManagerPos.getZ() + 0.5);
		NetworkManagerMenu menu = new NetworkManagerMenu(
			1,
			player.getInventory(),
			net.minecraft.world.inventory.ContainerLevelAccess.create(helper.getLevel(), absoluteManagerPos)
		);
		helper.assertTrue(menu.stillValid(player), "Manager menu is valid while the block exists");
		helper.setBlock(managerPos, Blocks.AIR);
		helper.assertFalse(menu.stillValid(player), "Manager menu becomes invalid when the block is removed");
		helper.succeed();
	}

	@GameTest(maxTicks = 20)
	public void visibleAdvancementTreeLoads(GameTestHelper helper) {
		var advancements = helper.getLevel().getServer().getAdvancements();
		for (String path : List.of(
			"root",
			"place_hub",
			"install_disk",
			"connect_network",
			"craft_network",
			"bind_terminal",
			"use_terminal",
			"bind_access_point",
			"share_network"
		)) {
			helper.assertTrue(
				advancements.get(DekubsStorage.id(path)) != null,
				"Advancement " + path + " should load"
			);
		}
		helper.assertTrue(
			advancements.get(DekubsStorage.id("recipes/disk_tier_1")) != null,
			"Recipe unlock advancements should still load"
		);
		helper.succeed();
	}

	private static boolean breakAllowed(
		GameTestHelper helper,
		Player player,
		BlockPos absolutePos,
		BlockState state,
		BlockEntity blockEntity
	) {
		return PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(
			helper.getLevel(),
			player,
			absolutePos,
			state,
			blockEntity
		);
	}
}
