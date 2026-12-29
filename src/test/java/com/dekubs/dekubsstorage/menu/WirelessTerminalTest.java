package com.dekubs.dekubsstorage.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dekubs.dekubsstorage.TestBuffers;
import com.dekubs.dekubsstorage.TestSetup;
import com.dekubs.dekubsstorage.block.StorageHubBlockEntity;
import com.dekubs.dekubsstorage.item.WirelessTerminalItem;
import com.dekubs.dekubsstorage.network.StorageError;
import com.dekubs.dekubsstorage.registry.ModBlocks;
import com.dekubs.dekubsstorage.registry.ModComponents;
import com.dekubs.dekubsstorage.registry.ModItems;
import com.dekubs.dekubsstorage.registry.ModMenus;
import com.dekubs.dekubsstorage.storage.DiskStore;
import com.dekubs.dekubsstorage.storage.DiskTiers;
import com.dekubs.dekubsstorage.storage.NetworkColor;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.entity.EntityEquipment;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class WirelessTerminalTest {
	@BeforeAll
	static void beforeAll() {
		TestSetup.bootstrap();
	}

	private static Inventory emptyInventory() {
		return new Inventory(null, new EntityEquipment());
	}

	@Test
	void itemRegistersAsNonStackableWithPersistentAndSyncedBindingComponents() {
		assertNotNull(ModItems.WIRELESS_TERMINAL);
		ItemStack stack = new ItemStack(ModItems.WIRELESS_TERMINAL);
		assertEquals(1, stack.getMaxStackSize());
		assertNull(WirelessTerminalItem.boundNetwork(stack));
		assertNull(WirelessTerminalItem.cachedNetworkName(stack));
		assertNull(WirelessTerminalItem.cachedNetworkColor(stack));

		UUID first = UUID.randomUUID();
		UUID second = UUID.randomUUID();
		WirelessTerminalItem.bind(stack, first, "Base Ops", NetworkColor.CYAN);
		assertEquals(first, WirelessTerminalItem.boundNetwork(stack));
		assertEquals("Base Ops", WirelessTerminalItem.cachedNetworkName(stack));
		assertEquals(NetworkColor.CYAN, WirelessTerminalItem.cachedNetworkColor(stack));
		assertTrue(WirelessTerminalItem.isBoundTo(stack, first));
		assertFalse(WirelessTerminalItem.isBoundTo(stack, second));

		WirelessTerminalItem.bind(stack, second, "Field Team", NetworkColor.RED);
		assertEquals(second, stack.get(ModComponents.BOUND_NETWORK));
		assertEquals("Field Team", stack.get(ModComponents.BOUND_NETWORK_NAME));
		assertEquals(NetworkColor.RED, stack.get(ModComponents.BOUND_NETWORK_COLOR));
		assertFalse(WirelessTerminalItem.isBoundTo(stack, first));
		assertTrue(WirelessTerminalItem.isBoundTo(stack, second));

		ItemStack decodedNbt = ItemStack.CODEC
			.parse(NbtOps.INSTANCE, ItemStack.CODEC.encodeStart(NbtOps.INSTANCE, stack).getOrThrow())
			.getOrThrow();
		assertTrue(ItemStack.isSameItemSameComponents(stack, decodedNbt));
		assertEquals(second, WirelessTerminalItem.boundNetwork(decodedNbt));
		assertEquals("Field Team", WirelessTerminalItem.cachedNetworkName(decodedNbt));
		assertEquals(NetworkColor.RED, WirelessTerminalItem.cachedNetworkColor(decodedNbt));

		ItemStack decodedStream = TestBuffers.roundTrip(ItemStack.STREAM_CODEC, stack);
		assertTrue(ItemStack.isSameItemSameComponents(stack, decodedStream));
		assertEquals(second, WirelessTerminalItem.boundNetwork(decodedStream));
		assertEquals("Field Team", WirelessTerminalItem.cachedNetworkName(decodedStream));
		assertEquals(NetworkColor.RED, WirelessTerminalItem.cachedNetworkColor(decodedStream));

		WirelessTerminalItem.bind(stack, first, null);
		assertEquals(first, WirelessTerminalItem.boundNetwork(stack));
		assertNull(WirelessTerminalItem.cachedNetworkName(stack));
		assertEquals(NetworkColor.DEFAULT, WirelessTerminalItem.cachedNetworkColor(stack));
		assertTrue(WirelessTerminalItem.isBoundTo(stack, first));

		WirelessTerminalItem.clearBinding(stack);
		assertNull(WirelessTerminalItem.boundNetwork(stack));
		assertNull(WirelessTerminalItem.cachedNetworkName(stack));
		assertNull(WirelessTerminalItem.cachedNetworkColor(stack));
		assertFalse(WirelessTerminalItem.isBoundTerminal(stack));
		assertFalse(stack.has(ModComponents.BOUND_NETWORK));
		assertFalse(stack.has(ModComponents.BOUND_NETWORK_NAME));
		assertFalse(stack.has(ModComponents.BOUND_NETWORK_COLOR));
	}

	@Test
	void carriedTerminalDetectionChecksMainInventoryOffhandAndBinding() {
		UUID networkId = UUID.randomUUID();
		UUID otherNetwork = UUID.randomUUID();
		ItemStack bound = new ItemStack(ModItems.WIRELESS_TERMINAL);
		WirelessTerminalItem.bind(bound, networkId, "Base Ops");
		ItemStack otherBound = new ItemStack(ModItems.WIRELESS_TERMINAL);
		WirelessTerminalItem.bind(otherBound, otherNetwork, "Other");
		ItemStack unbound = new ItemStack(ModItems.WIRELESS_TERMINAL);

		List<ItemStack> main = new ArrayList<>();
		for (int index = 0; index < 36; index++) {
			main.add(ItemStack.EMPTY);
		}
		assertFalse(WirelessTerminalItem.carriesBoundTerminal(main, ItemStack.EMPTY, networkId));
		main.set(4, unbound);
		assertFalse(WirelessTerminalItem.carriesBoundTerminal(main, ItemStack.EMPTY, networkId));
		main.set(4, otherBound);
		assertFalse(WirelessTerminalItem.carriesBoundTerminal(main, ItemStack.EMPTY, networkId));
		main.set(4, new ItemStack(Items.STONE));
		assertFalse(WirelessTerminalItem.carriesBoundTerminal(main, ItemStack.EMPTY, networkId));

		main.set(4, bound);
		assertTrue(WirelessTerminalItem.carriesBoundTerminal(main, ItemStack.EMPTY, networkId));
		main.set(4, ItemStack.EMPTY);
		assertTrue(WirelessTerminalItem.carriesBoundTerminal(main, bound, networkId));
		assertFalse(WirelessTerminalItem.carriesBoundTerminal(main, bound, otherNetwork));
		assertFalse(WirelessTerminalItem.carriesBoundTerminal(main, bound, null));
		assertFalse(WirelessTerminalItem.carriesBoundTerminal(List.of(bound), ItemStack.EMPTY, null));
	}

	@Test
	void boundTerminalSlotSearchPrefersSelectedThenOffhandThenMainInventory() {
		Inventory inventory = emptyInventory();
		UUID networkId = UUID.randomUUID();
		ItemStack bound = new ItemStack(ModItems.WIRELESS_TERMINAL);
		WirelessTerminalItem.bind(bound, networkId, "Base Ops");
		ItemStack unbound = new ItemStack(ModItems.WIRELESS_TERMINAL);
		assertEquals(Inventory.NOT_FOUND_INDEX, WirelessTerminalItem.findBoundTerminalSlot(inventory));

		inventory.setItem(5, bound);
		assertEquals(5, WirelessTerminalItem.findBoundTerminalSlot(inventory));
		inventory.setItem(20, bound.copy());
		inventory.setItem(Inventory.SLOT_OFFHAND, bound.copy());
		assertEquals(Inventory.SLOT_OFFHAND, WirelessTerminalItem.findBoundTerminalSlot(inventory));
		inventory.setItem(0, bound.copy());
		inventory.setSelectedSlot(0);
		assertEquals(0, WirelessTerminalItem.findBoundTerminalSlot(inventory));

		Inventory unboundOnly = emptyInventory();
		unboundOnly.setItem(3, unbound);
		assertEquals(Inventory.NOT_FOUND_INDEX, WirelessTerminalItem.findBoundTerminalSlot(unboundOnly));
		assertFalse(WirelessTerminalItem.isBoundTerminal(unbound));
		assertTrue(WirelessTerminalItem.isBoundTerminal(bound));
	}

	@Test
	void terminalRefusesOnlyTheOpenTerminalForDeposit() {
		Inventory inventory = emptyInventory();
		UUID networkId = UUID.randomUUID();
		ItemStack open = new ItemStack(ModItems.WIRELESS_TERMINAL);
		WirelessTerminalItem.bind(open, networkId, "Base Ops");
		ItemStack other = new ItemStack(ModItems.WIRELESS_TERMINAL);
		WirelessTerminalItem.bind(other, networkId, "Base Ops");
		ItemStack otherNetwork = new ItemStack(ModItems.WIRELESS_TERMINAL);
		WirelessTerminalItem.bind(otherNetwork, UUID.randomUUID(), "Other");
		ItemStack unbound = new ItemStack(ModItems.WIRELESS_TERMINAL);
		inventory.setItem(0, open);
		inventory.setItem(1, other);
		inventory.setSelectedSlot(0);

		WirelessTerminalMenu terminal = new WirelessTerminalMenu(0, inventory, networkId, 0);
		assertEquals(StorageError.TERMINAL_IN_USE, terminal.validateDeposit(null, open));
		assertEquals(StorageError.NONE, terminal.validateDeposit(null, other));
		assertEquals(StorageError.NONE, terminal.validateDeposit(null, otherNetwork));
		assertEquals(StorageError.NONE, terminal.validateDeposit(null, unbound));
		assertEquals(StorageError.NONE, terminal.validateDeposit(null, new ItemStack(Items.STONE)));

		inventory.setItem(0, ItemStack.EMPTY);
		ItemStack pickedUpOpen = open.copy();
		assertEquals(StorageError.TERMINAL_IN_USE, terminal.validateDeposit(null, pickedUpOpen));
	}

	@Test
	void accessValidationCoversUnboundMissingOwnerlessNonOwnerAndOwner() {
		DiskStore store = new DiskStore();
		UUID owner = UUID.randomUUID();
		UUID other = UUID.randomUUID();
		UUID ownedNetwork = UUID.randomUUID();
		UUID ownerlessNetwork = UUID.randomUUID();

		assertEquals(StorageError.NOT_BOUND, WirelessTerminalItem.validateAccess(store, null, owner));
		assertEquals(StorageError.DISCONNECTED, WirelessTerminalItem.validateAccess(store, ownedNetwork, owner));

		store.getOrCreateNetwork(ownerlessNetwork, null);
		assertEquals(StorageError.NOT_OWNER, WirelessTerminalItem.validateAccess(store, ownerlessNetwork, owner));

		store.getOrCreateNetwork(ownedNetwork, owner);
		assertEquals(StorageError.NONE, WirelessTerminalItem.validateAccess(store, ownedNetwork, owner));
		assertEquals(StorageError.NOT_OWNER, WirelessTerminalItem.validateAccess(store, ownedNetwork, other));
		assertEquals(StorageError.NOT_OWNER, WirelessTerminalItem.validateAccess(store, ownedNetwork, null));

		store.removeNetwork(ownedNetwork);
		assertEquals(StorageError.DISCONNECTED, WirelessTerminalItem.validateAccess(store, ownedNetwork, owner));
		assertEquals("gui.dekubs_storage.error.terminal_in_use", StorageError.TERMINAL_IN_USE.translationKey());
	}

	@Test
	void terminalLazyUnbindClearsMissingNetworkOnly() {
		DiskStore store = new DiskStore();
		UUID network = UUID.randomUUID();
		store.getOrCreateNetwork(network, UUID.randomUUID());
		ItemStack stack = new ItemStack(ModItems.WIRELESS_TERMINAL);
		WirelessTerminalItem.bind(stack, UUID.randomUUID(), "Deleted");
		assertTrue(WirelessTerminalItem.clearBindingIfNetworkMissing(store, stack));
		assertFalse(WirelessTerminalItem.isBoundTerminal(stack));
		assertNull(WirelessTerminalItem.boundNetwork(stack));
		assertFalse(WirelessTerminalItem.clearBindingIfNetworkMissing(store, stack));

		WirelessTerminalItem.bind(stack, network, "Base Ops");
		assertFalse(WirelessTerminalItem.clearBindingIfNetworkMissing(store, stack));
		assertTrue(WirelessTerminalItem.isBoundTo(stack, network));
	}

	@Test
	void terminalMenuValidityClosesOnSlotMoveLostAccessAndDeletedNetwork() {
		DiskStore store = new DiskStore();
		UUID owner = UUID.randomUUID();
		UUID friend = UUID.randomUUID();
		UUID firstNetwork = UUID.randomUUID();
		UUID secondNetwork = UUID.randomUUID();
		store.getOrCreateNetwork(firstNetwork, owner);
		store.getOrCreateNetwork(secondNetwork, owner);
		Inventory inventory = emptyInventory();
		ItemStack terminal = new ItemStack(ModItems.WIRELESS_TERMINAL);
		WirelessTerminalItem.bind(terminal, firstNetwork, "Base Ops");
		inventory.setItem(0, terminal);

		assertTrue(WirelessTerminalMenu.isValidState(store, firstNetwork, owner, 0, inventory));
		assertFalse(WirelessTerminalMenu.isValidState(store, firstNetwork, friend, 0, inventory));
		assertTrue(store.grantNetworkAccess(firstNetwork, friend, com.dekubs.dekubsstorage.storage.NetworkRole.FULL));
		assertTrue(WirelessTerminalMenu.isValidState(store, firstNetwork, friend, 0, inventory));
		assertFalse(WirelessTerminalMenu.isValidState(store, secondNetwork, friend, 0, inventory));

		inventory.setItem(0, ItemStack.EMPTY);
		assertFalse(WirelessTerminalMenu.isValidState(store, firstNetwork, owner, 0, inventory));
		inventory.setItem(0, terminal);
		assertTrue(WirelessTerminalMenu.isValidState(store, firstNetwork, owner, 0, inventory));

		store.revokeNetworkAccess(firstNetwork, friend);
		assertFalse(WirelessTerminalMenu.isValidState(store, firstNetwork, friend, 0, inventory));
		assertTrue(WirelessTerminalMenu.isValidState(store, firstNetwork, owner, 0, inventory));

		store.removeNetwork(firstNetwork);
		assertNull(store.getNetwork(firstNetwork));
		assertFalse(WirelessTerminalMenu.isValidState(store, firstNetwork, owner, 0, inventory));

		store.getOrCreateNetwork(secondNetwork, owner);
		WirelessTerminalItem.bind(terminal, secondNetwork, null);
		assertTrue(WirelessTerminalMenu.isValidState(store, secondNetwork, owner, 0, inventory));
		assertFalse(WirelessTerminalMenu.isValidState(store, firstNetwork, owner, 0, inventory));
	}

	@Test
	void terminalMenuUsesSharedLayoutWithoutDiskBayAndTreatsDisksAsStorageItems() {
		Inventory inventory = emptyInventory();
		UUID networkId = UUID.randomUUID();
		WirelessTerminalMenu terminal = new WirelessTerminalMenu(0, inventory, networkId);
		assertEquals(ModMenus.WIRELESS_TERMINAL, terminal.getType());
		assertEquals(networkId, terminal.networkId());
		assertEquals(AbstractStorageMenu.PLAYER_SLOT_END, terminal.slots.size());
		assertEquals(AbstractStorageMenu.RESULT_SLOT, terminal.getResultSlot().index);
		assertEquals(AbstractStorageMenu.CRAFT_SLOT_COUNT, terminal.getInputGridSlots().size());

		ItemStack disk = new ItemStack(DiskTiers.byId("disk_tier_1").item());
		ItemStack stone = new ItemStack(Items.STONE);
		assertFalse(terminal.handlesQuickMoveAsDisk(disk));
		assertFalse(terminal.handlesQuickMoveAsDisk(new ItemStack(disk.getItem(), 2)));
		assertFalse(terminal.handlesQuickMoveAsDisk(stone));

		StorageHubBlockEntity hub = new StorageHubBlockEntity(BlockPos.ZERO, ModBlocks.STORAGE_HUB.defaultBlockState());
		StorageHubMenu hubMenu = new StorageHubMenu(0, inventory, hub);
		assertTrue(hubMenu.handlesQuickMoveAsDisk(disk));
		assertTrue(hubMenu.handlesQuickMoveAsDisk(new ItemStack(disk.getItem(), 2)));
		assertFalse(hubMenu.handlesQuickMoveAsDisk(stone));

		DiskStore store = new DiskStore();
		assertEquals(1, terminal.diskPageCount(store));
		assertTrue(terminal.buildDiskEntries(store, 0, 18).isEmpty());
	}
}
