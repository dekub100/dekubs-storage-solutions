package com.dekubs.dekubsstorage.item;

import com.dekubs.dekubsstorage.advancement.ModCriteria;
import com.dekubs.dekubsstorage.menu.WirelessTerminalMenuProvider;
import com.dekubs.dekubsstorage.network.OpenNetworkPickerPayload;
import com.dekubs.dekubsstorage.network.PickerTarget;
import com.dekubs.dekubsstorage.network.StorageError;
import com.dekubs.dekubsstorage.storage.DiskStore;
import com.dekubs.dekubsstorage.storage.NetworkColor;
import com.dekubs.dekubsstorage.storage.NetworkRecord;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

public class WirelessTerminalItem extends Item {
	public WirelessTerminalItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (!(level instanceof ServerLevel) || !(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.PASS;
		}
		ItemStack stack = player.getItemInHand(hand);
		int terminalSlot = hand == InteractionHand.MAIN_HAND
			? serverPlayer.getInventory().getSelectedSlot()
			: Inventory.SLOT_OFFHAND;
		StorageError result = openTerminal(serverPlayer, stack, terminalSlot);
		if (result != StorageError.NONE) {
			return NetworkBinding.deny(serverPlayer, result);
		}
		return InteractionResult.SUCCESS;
	}

	public static StorageError openTerminal(ServerPlayer player, ItemStack stack, int terminalSlot) {
		if (!(player.level() instanceof ServerLevel serverLevel)) {
			return StorageError.INVALID_REQUEST;
		}
		DiskStore store = DiskStore.get(serverLevel);
		UUID networkId = boundNetwork(stack);
		if (networkId == null) {
			openPicker(player, terminalSlot);
			return StorageError.NONE;
		}
		if (clearBindingIfNetworkMissing(store, stack)) {
			syncInventory(player);
			openPicker(player, terminalSlot);
			return StorageError.NONE;
		}
		NetworkRecord network = store.getNetwork(networkId);
		if (network == null) {
			return StorageError.DISCONNECTED;
		}
		if (!network.hasFullAccess(player.getUUID())) {
			return StorageError.NOT_OWNER;
		}
		player.openMenu(new WirelessTerminalMenuProvider(networkId, network.displayName(), terminalSlot));
		ModCriteria.TERMINAL_USE.trigger(player);
		return StorageError.NONE;
	}

	public static boolean clearBindingIfNetworkMissing(DiskStore store, ItemStack stack) {
		UUID networkId = boundNetwork(stack);
		if (networkId == null || store.getNetwork(networkId) != null) {
			return false;
		}
		clearBinding(stack);
		return true;
	}

	private static void openPicker(ServerPlayer player, int terminalSlot) {
		ServerPlayNetworking.send(
			player,
			new OpenNetworkPickerPayload(PickerTarget.TERMINAL, BlockPos.ZERO, terminalSlot, null, null)
		);
	}

	public static void syncInventory(ServerPlayer player) {
		player.inventoryMenu.broadcastChanges();
		player.containerMenu.broadcastChanges();
	}

	public static StorageError openTerminalFromInventory(ServerPlayer player) {
		Inventory inventory = player.getInventory();
		int slot = findBoundTerminalSlot(inventory);
		if (slot == Inventory.NOT_FOUND_INDEX) {
			return StorageError.NOT_BOUND;
		}
		return openTerminal(player, inventory.getItem(slot), slot);
	}

	public static int findBoundTerminalSlot(Inventory inventory) {
		if (inventory == null) {
			return Inventory.NOT_FOUND_INDEX;
		}
		if (isBoundTerminal(inventory.getSelectedItem())) {
			return inventory.getSelectedSlot();
		}
		if (isBoundTerminal(inventory.getItem(Inventory.SLOT_OFFHAND))) {
			return Inventory.SLOT_OFFHAND;
		}
		for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
			if (isBoundTerminal(inventory.getItem(slot))) {
				return slot;
			}
		}
		return Inventory.NOT_FOUND_INDEX;
	}

	public static boolean isBoundTerminal(@Nullable ItemStack stack) {
		return stack != null
			&& !stack.isEmpty()
			&& stack.getItem() instanceof WirelessTerminalItem
			&& boundNetwork(stack) != null;
	}

	public static void bind(ItemStack stack, UUID networkId, @Nullable String displayName, NetworkColor color) {
		NetworkBinding.bind(stack, networkId, displayName, color);
	}

	public static void bind(ItemStack stack, UUID networkId, @Nullable String displayName) {
		NetworkBinding.bind(stack, networkId, displayName, NetworkColor.DEFAULT);
	}

	public static void clearBinding(ItemStack stack) {
		NetworkBinding.clear(stack);
	}

	public static @Nullable UUID boundNetwork(@Nullable ItemStack stack) {
		return NetworkBinding.boundNetwork(stack);
	}

	public static @Nullable String cachedNetworkName(@Nullable ItemStack stack) {
		return NetworkBinding.cachedNetworkName(stack);
	}

	public static @Nullable NetworkColor cachedNetworkColor(@Nullable ItemStack stack) {
		return NetworkBinding.cachedNetworkColor(stack);
	}

	public static boolean isBoundTo(@Nullable ItemStack stack, UUID networkId) {
		return stack != null
			&& !stack.isEmpty()
			&& stack.getItem() instanceof WirelessTerminalItem
			&& networkId != null
			&& networkId.equals(boundNetwork(stack));
	}

	public static boolean carriesBoundTerminal(Player player, UUID networkId) {
		return carriesBoundTerminal(player.getInventory().getNonEquipmentItems(), player.getOffhandItem(), networkId);
	}

	public static boolean carriesBoundTerminal(List<ItemStack> mainItems, @Nullable ItemStack offhand, UUID networkId) {
		if (networkId == null) {
			return false;
		}
		if (mainItems != null) {
			for (ItemStack stack : mainItems) {
				if (isBoundTo(stack, networkId)) {
					return true;
				}
			}
		}
		return isBoundTo(offhand, networkId);
	}

	public static StorageError validateAccess(DiskStore store, @Nullable UUID networkId, @Nullable UUID playerId) {
		return NetworkBinding.validateAccess(store, networkId, playerId);
	}
}
