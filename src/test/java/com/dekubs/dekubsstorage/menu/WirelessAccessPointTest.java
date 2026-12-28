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
import com.dekubs.dekubsstorage.menu.WirelessAccessPointOpenData;
import com.dekubs.dekubsstorage.network.StorageError;
import com.dekubs.dekubsstorage.registry.ModBlockEntities;
import com.dekubs.dekubsstorage.registry.ModBlocks;
import com.dekubs.dekubsstorage.registry.ModComponents;
import com.dekubs.dekubsstorage.registry.ModMenus;
import com.dekubs.dekubsstorage.storage.AggregatedEntry;
import com.dekubs.dekubsstorage.storage.DiskStore;
import com.dekubs.dekubsstorage.storage.DiskTiers;
import com.dekubs.dekubsstorage.storage.NetworkRole;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentMap;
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

	private static ItemStack boundAccessPoint(UUID networkId, String name) {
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

	@Test
	void itemRegistersAsNonStackableBoundBlockItem() {
		assertNotNull(ModBlocks.WIRELESS_ACCESS_POINT);
		assertNotNull(ModBlocks.WIRELESS_ACCESS_POINT_ITEM);
		assertNotNull(ModBlockEntities.WIRELESS_ACCESS_POINT);
		assertNotNull(ModMenus.WIRELESS_ACCESS_POINT);
		assertTrue(ModBlocks.WIRELESS_ACCESS_POINT_ITEM instanceof BlockItem);

		ItemStack stack = new ItemStack(ModBlocks.WIRELESS_ACCESS_POINT_ITEM);
		assertEquals(1, stack.getMaxStackSize());
		assertSame(ModBlocks.WIRELESS_ACCESS_POINT, ((BlockItem) stack.getItem()).getBlock());
		assertNull(NetworkBinding.boundNetwork(stack));
		assertNull(NetworkBinding.cachedNetworkName(stack));

		UUID first = UUID.randomUUID();
		UUID second = UUID.randomUUID();
		NetworkBinding.bind(stack, first, "Base Ops");
		assertEquals(first, stack.get(ModComponents.BOUND_NETWORK));
		assertEquals("Base Ops", stack.get(ModComponents.BOUND_NETWORK_NAME));
		NetworkBinding.bind(stack, second, null);
		assertEquals(second, NetworkBinding.boundNetwork(stack));
		assertNull(NetworkBinding.cachedNetworkName(stack));

		ItemStack decodedNbt = ItemStack.CODEC
			.parse(NbtOps.INSTANCE, ItemStack.CODEC.encodeStart(NbtOps.INSTANCE, stack).getOrThrow())
			.getOrThrow();
		assertTrue(ItemStack.isSameItemSameComponents(stack, decodedNbt));
		assertEquals(second, NetworkBinding.boundNetwork(decodedNbt));

		NetworkBinding.bind(stack, first, "Base Ops");
		ItemStack decodedStream = TestBuffers.roundTrip(ItemStack.STREAM_CODEC, stack);
		assertTrue(ItemStack.isSameItemSameComponents(stack, decodedStream));
		assertEquals(first, NetworkBinding.boundNetwork(decodedStream));
		assertEquals("Base Ops", NetworkBinding.cachedNetworkName(decodedStream));
	}

	@Test
	void blockEntityCopiesBindingFromItemAndCollectsItForDrops() {
		UUID networkId = UUID.randomUUID();
		WirelessAccessPointBlockEntity accessPoint = newBlockEntity();
		assertFalse(accessPoint instanceof net.minecraft.world.Container);
		assertNull(accessPoint.getBoundNetwork());
		assertNull(accessPoint.getBoundNetworkName());
		assertEquals(1, accessPoint.getContainerSize());
		assertEquals(1, accessPoint.getInsertContainer().getContainerSize());
		assertTrue(accessPoint.isEmpty());

		accessPoint.applyComponentsFromItemStack(boundAccessPoint(networkId, "Base Ops"));
		assertEquals(networkId, accessPoint.getBoundNetwork());
		assertEquals("Base Ops", accessPoint.getBoundNetworkName());

		DataComponentMap collected = accessPoint.collectComponents();
		assertEquals(networkId, collected.get(ModComponents.BOUND_NETWORK));
		assertEquals("Base Ops", collected.get(ModComponents.BOUND_NETWORK_NAME));

		WirelessAccessPointBlockEntity unbound = newBlockEntity();
		unbound.applyComponentsFromItemStack(new ItemStack(ModBlocks.WIRELESS_ACCESS_POINT_ITEM));
		assertNull(unbound.getBoundNetwork());
		assertNull(unbound.getBoundNetworkName());
		DataComponentMap unboundComponents = unbound.collectComponents();
		assertNull(unboundComponents.get(ModComponents.BOUND_NETWORK));
		assertNull(unboundComponents.get(ModComponents.BOUND_NETWORK_NAME));
	}

	@Test
	void blockEntitySaveAndLoadPersistsBindingAndInsertSlot() {
		UUID networkId = UUID.randomUUID();
		WirelessAccessPointBlockEntity accessPoint = newBlockEntity();
		accessPoint.applyComponentsFromItemStack(boundAccessPoint(networkId, "Field Team"));
		accessPoint.setItem(WirelessAccessPointBlockEntity.INSERT_SLOT, new ItemStack(Items.STONE, 37));

		TagValueOutput output = TagValueOutput.createWithoutContext(ProblemReporter.DISCARDING);
		accessPoint.saveCustomOnly(output);
		CompoundTag tag = output.buildResult();

		WirelessAccessPointBlockEntity loaded = newBlockEntity();
		loaded.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, TestBuffers.registryAccess(), tag));
		assertEquals(networkId, loaded.getBoundNetwork());
		assertEquals("Field Team", loaded.getBoundNetworkName());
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
		assertNull(empty.getBoundNetworkName());
		assertTrue(empty.isEmpty());
	}

	@Test
	void insertSlotDepositsIntoNetworkAndKeepsLeftovers() {
		DiskStore store = new DiskStore();
		UUID owner = UUID.randomUUID();
		UUID networkId = UUID.randomUUID();
		store.getOrCreateNetwork(networkId, owner);
		assertEquals(
			DiskStore.InstallResult.SUCCESS,
			store.installDisk(networkId, 0, new ItemStack(DiskTiers.byId("disk_tier_1").item()))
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
		UUID noDisksNetwork = UUID.randomUUID();
		store.getOrCreateNetwork(noDisksNetwork, owner);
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
	void accessPointMenuHasInsertAndPlayerSlots() {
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

		UUID networkId = UUID.randomUUID();
		accessPoint.applyComponentsFromItemStack(boundAccessPoint(networkId, "Base Ops"));
		WirelessAccessPointMenu boundServerMenu = new WirelessAccessPointMenu(0, inventory, accessPoint);
		assertEquals(networkId, boundServerMenu.boundNetwork());
		assertEquals("Base Ops", boundServerMenu.cachedNetworkName());

		WirelessAccessPointMenu clientMenu = new WirelessAccessPointMenu(
			0,
			inventory,
			new WirelessAccessPointOpenData(networkId, "Base Ops")
		);
		assertEquals(networkId, clientMenu.boundNetwork());
		assertEquals("Base Ops", clientMenu.cachedNetworkName());
		assertEquals(WirelessAccessPointMenu.PLAYER_SLOT_END, clientMenu.slots.size());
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
	}
}
