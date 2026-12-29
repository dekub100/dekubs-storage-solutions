package com.dekubs.dekubsstorage.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dekubs.dekubsstorage.TestBuffers;
import com.dekubs.dekubsstorage.TestSetup;
import com.dekubs.dekubsstorage.block.WirelessAccessPointBlockEntity;
import com.dekubs.dekubsstorage.item.NetworkBinding;
import com.dekubs.dekubsstorage.network.StorageError;
import com.dekubs.dekubsstorage.registry.ModBlockEntities;
import com.dekubs.dekubsstorage.registry.ModBlocks;
import com.dekubs.dekubsstorage.registry.ModMenus;
import com.dekubs.dekubsstorage.storage.AggregatedEntry;
import com.dekubs.dekubsstorage.storage.DiskStore;
import com.dekubs.dekubsstorage.storage.DiskTiers;
import com.dekubs.dekubsstorage.storage.NetworkRole;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntityEquipment;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class WirelessAccessPointTest {
	@BeforeAll
	static void beforeAll() {
		TestSetup.bootstrap();
	}

	private static Inventory emptyInventory() {
		return new Inventory(null, new EntityEquipment());
	}

	private static WirelessAccessPointBlockEntity newBlockEntity() {
		return new WirelessAccessPointBlockEntity(BlockPos.ZERO, ModBlocks.WIRELESS_ACCESS_POINT.defaultBlockState());
	}

	private static ItemStack oldBoundAccessPoint(UUID networkId, String name) {
		ItemStack stack = new ItemStack(ModBlocks.WIRELESS_ACCESS_POINT_ITEM);
		NetworkBinding.bind(stack, networkId, name);
		return stack;
	}

	private static long storedStone(DiskStore store, UUID networkId) {
		List<AggregatedEntry> aggregate = store.aggregate(networkId);
		for (AggregatedEntry entry : aggregate) {
			if (entry.key().is(Items.STONE)) {
				return entry.count();
			}
		}
		return 0L;
	}

	private static UUID createNetworkWithHub(DiskStore store, UUID owner) {
		UUID networkId = UUID.randomUUID();
		store.getOrCreateNetwork(networkId, owner);
		UUID hubId = UUID.randomUUID();
		store.ensureHub(hubId);
		store.bindHub(hubId, networkId);
		return networkId;
	}

	@Test
	void blockItemIsPlainUnboundAndStackable() {
		assertNotNull(ModBlocks.WIRELESS_ACCESS_POINT);
		assertNotNull(ModBlocks.WIRELESS_ACCESS_POINT_ITEM);
		assertNotNull(ModBlockEntities.WIRELESS_ACCESS_POINT);
		assertNotNull(ModMenus.WIRELESS_ACCESS_POINT);
		assertTrue(ModBlocks.WIRELESS_ACCESS_POINT_ITEM instanceof BlockItem);

		ItemStack stack = new ItemStack(ModBlocks.WIRELESS_ACCESS_POINT_ITEM);
		assertEquals(64, stack.getMaxStackSize());
		assertSame(ModBlocks.WIRELESS_ACCESS_POINT, ((BlockItem) stack.getItem()).getBlock());
		assertNull(NetworkBinding.boundNetwork(stack));
		assertNull(NetworkBinding.cachedNetworkName(stack));
		ItemStack decoded = TestBuffers.roundTrip(ItemStack.STREAM_CODEC, stack);
		assertTrue(ItemStack.isSameItemSameComponents(stack, decoded));
		assertNull(NetworkBinding.boundNetwork(decoded));
		assertNull(NetworkBinding.cachedNetworkName(decoded));
	}

	@Test
	void blockEntityIgnoresImplicitItemBindingComponents() {
		UUID networkId = UUID.randomUUID();
		WirelessAccessPointBlockEntity accessPoint = newBlockEntity();
		assertFalse(accessPoint instanceof net.minecraft.world.Container);
		assertNull(accessPoint.getBoundNetwork());
		assertNull(accessPoint.getBinder());
		assertEquals(1, accessPoint.getContainerSize());
		assertEquals(1, accessPoint.getInsertContainer().getContainerSize());
		assertTrue(accessPoint.isEmpty());

		accessPoint.applyComponentsFromItemStack(oldBoundAccessPoint(networkId, "Base Ops"));
		assertNull(accessPoint.getBoundNetwork());
		assertNull(accessPoint.getBinder());
		assertFalse(accessPoint.ensureValidBinding(new DiskStore()));
		assertNull(accessPoint.getBoundNetwork());
	}

	@Test
	void blockEntitySaveAndLoadPersistsBindingBinderAndInsertSlot() {
		UUID networkId = UUID.randomUUID();
		UUID binder = UUID.randomUUID();
		WirelessAccessPointBlockEntity accessPoint = newBlockEntity();
		accessPoint.setBinding(networkId, binder);
		accessPoint.setItem(WirelessAccessPointBlockEntity.INSERT_SLOT, new ItemStack(Items.STONE, 37));

		TagValueOutput output = TagValueOutput.createWithoutContext(ProblemReporter.DISCARDING);
		accessPoint.saveCustomOnly(output);
		CompoundTag tag = output.buildResult();
		assertTrue(tag.contains("bound_network"));
		assertTrue(tag.contains("binder"));
		assertFalse(tag.contains("bound_network_name"));

		WirelessAccessPointBlockEntity loaded = newBlockEntity();
		loaded.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, TestBuffers.registryAccess(), tag));
		assertEquals(networkId, loaded.getBoundNetwork());
		assertEquals(binder, loaded.getBinder());
		ItemStack insert = loaded.getItem(WirelessAccessPointBlockEntity.INSERT_SLOT);
		assertEquals(Items.STONE, insert.getItem());
		assertEquals(37, insert.getCount());

		WirelessAccessPointBlockEntity empty = newBlockEntity();
		empty.loadCustomOnly(TagValueInput.create(
			ProblemReporter.DISCARDING,
			TestBuffers.registryAccess(),
			new CompoundTag()
		));
		assertNull(empty.getBoundNetwork());
		assertNull(empty.getBinder());
		assertTrue(empty.isEmpty());
	}

	@Test
	void staleBindingClearsOnValidate() {
		DiskStore store = new DiskStore();
		WirelessAccessPointBlockEntity accessPoint = newBlockEntity();
		UUID missing = UUID.randomUUID();
		UUID binder = UUID.randomUUID();
		accessPoint.setBinding(missing, binder);
		assertFalse(accessPoint.ensureValidBinding(store));
		assertNull(accessPoint.getBoundNetwork());
		assertNull(accessPoint.getBinder());
	}

	@Test
	void insertSlotDepositsIntoNetworkAndKeepsLeftovers() {
		DiskStore store = new DiskStore();
		UUID owner = UUID.randomUUID();
		UUID networkId = createNetworkWithHub(store, owner);
		UUID hubId = store.boundHubIds(networkId).getFirst();
		assertEquals(
			DiskStore.InstallResult.SUCCESS,
			store.installDisk(hubId, 0, new ItemStack(DiskTiers.byId("disk_tier_1").item()))
		);
		SimpleContainer container = new SimpleContainer(1);
		container.setItem(0, new ItemStack(Items.STONE, 64));
		assertEquals(64, WirelessAccessPointMenu.depositInsertStack(store, networkId, container));
		assertTrue(container.isEmpty());
		assertEquals(64L, storedStone(store, networkId));

		container.setItem(0, new ItemStack(Items.STONE, 64));
		for (int index = 0; index < 13; index++) {
			assertEquals(64, WirelessAccessPointMenu.depositInsertStack(store, networkId, container));
			container.setItem(0, new ItemStack(Items.STONE, 64));
		}
		assertEquals(896L, storedStone(store, networkId));
		container.setItem(0, new ItemStack(Items.STONE, 4));
		assertEquals(4, WirelessAccessPointMenu.depositInsertStack(store, networkId, container));
		assertEquals(900L, storedStone(store, networkId));
		container.setItem(0, new ItemStack(Items.STONE, 64));
		assertEquals(64, WirelessAccessPointMenu.depositInsertStack(store, networkId, container));
		assertEquals(964L, storedStone(store, networkId));
		container.setItem(0, new ItemStack(Items.STONE, 64));
		assertEquals(36, WirelessAccessPointMenu.depositInsertStack(store, networkId, container));
		ItemStack leftover = container.getItem(0);
		assertEquals(Items.STONE, leftover.getItem());
		assertEquals(28, leftover.getCount());
		assertEquals(1000L, storedStone(store, networkId));

		container.setItem(0, new ItemStack(Items.STONE, 50));
		assertEquals(0, WirelessAccessPointMenu.depositInsertStack(store, networkId, container));
		assertEquals(50, container.getItem(0).getCount());
	}

	@Test
	void insertSlotRefusesMissingNetworkAndUninstalledDisks() {
		DiskStore store = new DiskStore();
		UUID owner = UUID.randomUUID();
		UUID noDisksNetwork = createNetworkWithHub(store, owner);
		SimpleContainer container = new SimpleContainer(1);
		container.setItem(0, new ItemStack(Items.DIRT, 12));

		assertEquals(0, WirelessAccessPointMenu.depositInsertStack(store, noDisksNetwork, container));
		assertEquals(12, container.getItem(0).getCount());
		assertEquals(0, WirelessAccessPointMenu.depositInsertStack(store, UUID.randomUUID(), container));
		assertEquals(12, container.getItem(0).getCount());
		assertEquals(0, WirelessAccessPointMenu.depositInsertStack(store, null, container));
		assertEquals(12, container.getItem(0).getCount());
		assertEquals(0, WirelessAccessPointMenu.depositInsertStack(store, noDisksNetwork, null));
	}

	@Test
	void accessPointMenuHasInsertAndPlayerSlotsAndDisablesUnboundInsert() {
		Inventory inventory = emptyInventory();
		WirelessAccessPointMenu menu = new WirelessAccessPointMenu(0, inventory);
		assertEquals(ModMenus.WIRELESS_ACCESS_POINT, menu.getType());
		assertEquals(WirelessAccessPointMenu.PLAYER_SLOT_END, menu.slots.size());
		assertEquals(WirelessAccessPointMenu.INSERT_SLOT, menu.getSlot(0).index);
		assertEquals(WirelessAccessPointMenu.INSERT_SLOT_X, menu.getSlot(0).x);
		assertEquals(WirelessAccessPointMenu.INSERT_SLOT_Y, menu.getSlot(0).y);
		assertEquals(WirelessAccessPointMenu.PLAYER_SLOT_START, menu.getSlot(1).index);
		assertEquals(WirelessAccessPointMenu.PLAYER_SLOT_END - 1, menu.getSlot(menu.slots.size() - 1).index);

		WirelessAccessPointBlockEntity accessPoint = newBlockEntity();
		WirelessAccessPointMenu serverMenu = new WirelessAccessPointMenu(0, inventory, accessPoint);
		assertSame(accessPoint.getInsertContainer(), serverMenu.getSlot(0).container);
		assertEquals(1, accessPoint.getContainerSize());
		assertNull(serverMenu.boundNetwork());
		assertNull(serverMenu.cachedNetworkName());
		assertFalse(serverMenu.isBound());
		assertFalse(serverMenu.getSlot(0).mayPlace(new ItemStack(Items.STONE)));

		UUID networkId = UUID.randomUUID();
		accessPoint.setBinding(networkId, UUID.randomUUID());
		WirelessAccessPointMenu boundServerMenu = new WirelessAccessPointMenu(0, inventory, accessPoint);
		assertEquals(networkId, boundServerMenu.boundNetwork());
		assertNull(boundServerMenu.cachedNetworkName());
		assertTrue(boundServerMenu.isBound());
		assertTrue(boundServerMenu.getSlot(0).mayPlace(new ItemStack(Items.STONE)));

		WirelessAccessPointMenu clientMenu = new WirelessAccessPointMenu(
			0,
			inventory,
			new WirelessAccessPointOpenData(BlockPos.ZERO, networkId, "Base Ops", true, ItemStack.EMPTY)
		);
		assertEquals(networkId, clientMenu.boundNetwork());
		assertEquals("Base Ops", clientMenu.cachedNetworkName());
		assertTrue(clientMenu.canManageBinding());
		assertTrue(clientMenu.isBound());
		assertEquals(WirelessAccessPointMenu.PLAYER_SLOT_END, clientMenu.slots.size());

		WirelessAccessPointMenu unboundClient = new WirelessAccessPointMenu(
			0,
			inventory,
			new WirelessAccessPointOpenData(BlockPos.ZERO, null, null, true, ItemStack.EMPTY)
		);
		assertFalse(unboundClient.isBound());
		assertTrue(unboundClient.canManageBinding());
		assertFalse(unboundClient.getSlot(0).mayPlace(new ItemStack(Items.STONE)));
	}

	@Test
	void accessPointMenuValidityTracksBindingChangesAndAccess() {
		DiskStore store = new DiskStore();
		UUID owner = UUID.randomUUID();
		UUID friend = UUID.randomUUID();
		UUID bound = UUID.randomUUID();
		store.getOrCreateNetwork(bound, owner);
		assertTrue(WirelessAccessPointMenu.isValidBinding(store, null, null, friend));
		assertTrue(WirelessAccessPointMenu.isValidBinding(store, bound, bound, owner));
		assertFalse(WirelessAccessPointMenu.isValidBinding(store, bound, bound, friend));
		assertTrue(store.grantNetworkAccess(bound, friend, NetworkRole.FULL));
		assertTrue(WirelessAccessPointMenu.isValidBinding(store, bound, bound, friend));
		assertFalse(WirelessAccessPointMenu.isValidBinding(store, null, bound, friend));
		assertFalse(WirelessAccessPointMenu.isValidBinding(store, bound, null, owner));
		store.revokeNetworkAccess(bound, friend);
		assertFalse(WirelessAccessPointMenu.isValidBinding(store, bound, bound, friend));
		assertTrue(WirelessAccessPointMenu.isValidBinding(store, bound, bound, owner));
	}

	@Test
	void accessPointBindingManagementAllowsOwnerOrBinderOnly() {
		UUID owner = UUID.randomUUID();
		UUID binder = UUID.randomUUID();
		UUID shared = UUID.randomUUID();
		UUID stranger = UUID.randomUUID();
		UUID networkId = UUID.randomUUID();
		com.dekubs.dekubsstorage.storage.NetworkRecord network = new com.dekubs.dekubsstorage.storage.NetworkRecord(networkId, owner);
		assertTrue(network.grantAccess(shared, NetworkRole.FULL));
		assertTrue(NetworkBinding.canManageAccessPoint(network, binder, owner));
		assertTrue(NetworkBinding.canManageAccessPoint(network, binder, binder));
		assertFalse(NetworkBinding.canManageAccessPoint(network, binder, shared));
		assertFalse(NetworkBinding.canManageAccessPoint(network, binder, stranger));
		assertTrue(NetworkBinding.canManageAccessPoint(null, binder, binder));
		assertFalse(NetworkBinding.canManageAccessPoint(network, null, null));
	}

	@Test
	void networkBindingAccessValidationCoversRefusalStates() {
		DiskStore store = new DiskStore();
		UUID owner = UUID.randomUUID();
		UUID other = UUID.randomUUID();
		UUID owned = UUID.randomUUID();
		UUID ownerless = UUID.randomUUID();
		assertEquals(StorageError.NOT_BOUND, NetworkBinding.validateAccess(store, null, owner));
		assertEquals(StorageError.DISCONNECTED, NetworkBinding.validateAccess(store, owned, owner));
		store.getOrCreateNetwork(ownerless, null);
		assertEquals(StorageError.NOT_OWNER, NetworkBinding.validateAccess(store, ownerless, owner));
		store.getOrCreateNetwork(owned, owner);
		assertEquals(StorageError.NONE, NetworkBinding.validateAccess(store, owned, owner));
		assertEquals(StorageError.NOT_OWNER, NetworkBinding.validateAccess(store, owned, other));
		assertEquals(StorageError.NOT_OWNER, NetworkBinding.validateAccess(store, owned, null));
		assertTrue(store.grantNetworkAccess(owned, other, NetworkRole.FULL));
		assertTrue(store.canAccess(owned, other));
		assertEquals(StorageError.NONE, NetworkBinding.validateAccess(store, owned, other));
		assertFalse(store.grantNetworkAccess(owned, owner, NetworkRole.FULL));
		assertTrue(store.revokeNetworkAccess(owned, other));
		assertEquals(StorageError.NOT_OWNER, NetworkBinding.validateAccess(store, owned, other));
		assertFalse(store.revokeNetworkAccess(owned, other));
		store.removeNetwork(owned);
		assertEquals(StorageError.DISCONNECTED, NetworkBinding.validateAccess(store, owned, owner));
		// Plain data component binding still round-trips for terminal-style items only.
		ItemStack stack = new ItemStack(ModBlocks.WIRELESS_ACCESS_POINT_ITEM);
		NetworkBinding.bind(stack, owned, "Base Ops");
		ItemStack decodedNbt = ItemStack.CODEC
			.parse(NbtOps.INSTANCE, ItemStack.CODEC.encodeStart(NbtOps.INSTANCE, stack).getOrThrow())
			.getOrThrow();
		assertEquals(owned, NetworkBinding.boundNetwork(decodedNbt));
	}

	@Test
	void blockEntityFilterPersistsNormalizedAndSurvivesBindingChanges() {
		ItemStack named = new ItemStack(Items.STONE, 12);
		named.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Special Rock"));
		WirelessAccessPointBlockEntity accessPoint = newBlockEntity();
		accessPoint.setFilter(named);
		ItemStack storedFilter = accessPoint.getFilter();
		assertEquals(1, storedFilter.getCount());
		assertTrue(ItemStack.isSameItemSameComponents(named.copyWithCount(1), storedFilter));
		assertTrue(accessPoint.getInsertContainer().isEmpty());

		UUID networkId = UUID.randomUUID();
		accessPoint.setBinding(networkId, UUID.randomUUID());
		assertTrue(ItemStack.isSameItemSameComponents(named.copyWithCount(1), accessPoint.getFilter()));
		accessPoint.clearBinding();
		assertTrue(ItemStack.isSameItemSameComponents(named.copyWithCount(1), accessPoint.getFilter()));
		accessPoint.setItem(WirelessAccessPointBlockEntity.INSERT_SLOT, new ItemStack(Items.DIRT, 4));
		accessPoint.clearContent();
		assertTrue(ItemStack.isSameItemSameComponents(named.copyWithCount(1), accessPoint.getFilter()));
		assertTrue(accessPoint.isEmpty());

		TagValueOutput output = TagValueOutput.createWithoutContext(ProblemReporter.DISCARDING);
		accessPoint.saveCustomOnly(output);
		CompoundTag tag = output.buildResult();
		assertTrue(tag.contains("filter"));

		WirelessAccessPointBlockEntity loaded = newBlockEntity();
		loaded.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, TestBuffers.registryAccess(), tag));
		assertEquals(1, loaded.getFilter().getCount());
		assertTrue(ItemStack.isSameItemSameComponents(named.copyWithCount(1), loaded.getFilter()));

		CompoundTag legacyFilter = new CompoundTag();
		WirelessAccessPointBlockEntity legacy = newBlockEntity();
		legacy.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, TestBuffers.registryAccess(), legacyFilter));
		assertTrue(legacy.getFilter().isEmpty());
	}

	@Test
	void normalizeFilterClearsEmptyAndTrimsCount() {
		assertTrue(WirelessAccessPointBlockEntity.normalizeFilter(null).isEmpty());
		assertTrue(WirelessAccessPointBlockEntity.normalizeFilter(ItemStack.EMPTY).isEmpty());
		ItemStack named = new ItemStack(Items.STONE, 42);
		named.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Rock"));
		ItemStack normalized = WirelessAccessPointBlockEntity.normalizeFilter(named);
		assertEquals(1, normalized.getCount());
		assertTrue(ItemStack.isSameItemSameComponents(named.copyWithCount(1), normalized));
	}

	@Test
	void localRevisionChangesOnFilterBindingAndClear() {
		WirelessAccessPointBlockEntity accessPoint = newBlockEntity();
		long initial = accessPoint.getLocalRevision();
		accessPoint.setFilter(new ItemStack(Items.STONE));
		long afterFilter = accessPoint.getLocalRevision();
		assertTrue(afterFilter > initial);
		accessPoint.setBinding(UUID.randomUUID(), UUID.randomUUID());
		long afterBind = accessPoint.getLocalRevision();
		assertTrue(afterBind > afterFilter);
		accessPoint.clearBinding();
		assertTrue(accessPoint.getLocalRevision() > afterBind);
	}

	@Test
	void menuExposesServerAndClientFilterAndClientSyncUpdatesIt() {
		WirelessAccessPointBlockEntity accessPoint = newBlockEntity();
		ItemStack named = new ItemStack(Items.STONE, 8);
		named.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Special Rock"));
		accessPoint.setFilter(named);
		Inventory inventory = emptyInventory();
		WirelessAccessPointMenu serverMenu = new WirelessAccessPointMenu(0, inventory, accessPoint);
		assertEquals(1, serverMenu.filter().getCount());
		assertTrue(ItemStack.isSameItemSameComponents(named.copyWithCount(1), serverMenu.filter()));
		accessPoint.setFilter(ItemStack.EMPTY);
		assertTrue(serverMenu.filter().isEmpty());

		WirelessAccessPointOpenData openData = new WirelessAccessPointOpenData(
			BlockPos.ZERO,
			null,
			null,
			true,
			named
		);
		WirelessAccessPointMenu clientMenu = new WirelessAccessPointMenu(0, inventory, openData);
		assertEquals(1, clientMenu.filter().getCount());
		assertTrue(ItemStack.isSameItemSameComponents(named.copyWithCount(1), clientMenu.filter()));
		clientMenu.setClientFilter(new ItemStack(Items.DIRT, 9));
		assertEquals(1, clientMenu.filter().getCount());
		assertTrue(clientMenu.filter().is(Items.DIRT));
		clientMenu.setClientFilter(ItemStack.EMPTY);
		assertTrue(clientMenu.filter().isEmpty());
	}
}
