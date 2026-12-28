package com.dekubs.dekubsstorage.item;

import com.dekubs.dekubsstorage.menu.WirelessTerminalMenuProvider;
import com.dekubs.dekubsstorage.network.StorageError;
import com.dekubs.dekubsstorage.storage.DiskStore;
import com.dekubs.dekubsstorage.storage.NetworkRecord;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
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
		UUID networkId = boundNetwork(stack);
		if (networkId == null) {
			return StorageError.NOT_BOUND;
		}
		DiskStore store = DiskStore.get(serverLevel);
		StorageError access = validateAccess(store, networkId, player.getUUID());
		if (access != StorageError.NONE) {
			return access;
		}
		NetworkRecord network = store.getNetwork(networkId);
		if (network == null) {
			return StorageError.DISCONNECTED;
		}
		player.openMenu(new WirelessTerminalMenuProvider(networkId, network.displayName(), terminalSlot));
		return StorageError.NONE;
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

	@Override
	public InteractionResult useOn(UseOnContext context) {
		return NetworkBinding.tryBindOnHub(context);
	}

	public static void bind(ItemStack stack, UUID networkId, @Nullable String displayName) {
		NetworkBinding.bind(stack, networkId, displayName);
	}

	public static @Nullable UUID boundNetwork(@Nullable ItemStack stack) {
		return NetworkBinding.boundNetwork(stack);
	}

	public static @Nullable String cachedNetworkName(@Nullable ItemStack stack) {
		return NetworkBinding.cachedNetworkName(stack);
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
