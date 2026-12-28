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
		if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.PASS;
		}
		ItemStack stack = player.getItemInHand(hand);
		UUID networkId = boundNetwork(stack);
		if (networkId == null) {
			return NetworkBinding.deny(serverPlayer, StorageError.NOT_BOUND);
		}
		DiskStore store = DiskStore.get(serverLevel);
		StorageError access = validateAccess(store, networkId, serverPlayer.getUUID());
		if (access != StorageError.NONE) {
			return NetworkBinding.deny(serverPlayer, access);
		}
		NetworkRecord network = store.getNetwork(networkId);
		if (network == null) {
			return NetworkBinding.deny(serverPlayer, StorageError.DISCONNECTED);
		}
		int terminalSlot = hand == InteractionHand.MAIN_HAND
			? serverPlayer.getInventory().getSelectedSlot()
			: Inventory.SLOT_OFFHAND;
		serverPlayer.openMenu(new WirelessTerminalMenuProvider(networkId, network.displayName(), terminalSlot));
		return InteractionResult.SUCCESS;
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
