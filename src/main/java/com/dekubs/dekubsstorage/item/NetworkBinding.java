package com.dekubs.dekubsstorage.item;

import com.dekubs.dekubsstorage.network.StorageError;
import com.dekubs.dekubsstorage.registry.ModComponents;
import com.dekubs.dekubsstorage.storage.DiskStore;
import com.dekubs.dekubsstorage.storage.NetworkColor;
import com.dekubs.dekubsstorage.storage.NetworkRecord;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

public final class NetworkBinding {
	private NetworkBinding() {
	}

	public static void bind(ItemStack stack, UUID networkId, @Nullable String customName, @Nullable NetworkColor color) {
		stack.set(ModComponents.BOUND_NETWORK, networkId);
		stack.set(ModComponents.BOUND_NETWORK_NAME, customName);
		stack.set(ModComponents.BOUND_NETWORK_COLOR, color == null ? NetworkColor.DEFAULT : color);
	}

	public static void bind(ItemStack stack, UUID networkId, @Nullable String customName) {
		bind(stack, networkId, customName, NetworkColor.DEFAULT);
	}

	public static void clear(ItemStack stack) {
		stack.remove(ModComponents.BOUND_NETWORK);
		stack.remove(ModComponents.BOUND_NETWORK_NAME);
		stack.remove(ModComponents.BOUND_NETWORK_COLOR);
	}

	public static @Nullable UUID boundNetwork(@Nullable ItemStack stack) {
		return stack == null ? null : stack.get(ModComponents.BOUND_NETWORK);
	}

	public static @Nullable String cachedNetworkName(@Nullable ItemStack stack) {
		return stack == null ? null : stack.get(ModComponents.BOUND_NETWORK_NAME);
	}

	public static @Nullable NetworkColor cachedNetworkColor(@Nullable ItemStack stack) {
		return stack == null ? null : stack.get(ModComponents.BOUND_NETWORK_COLOR);
	}

	public static StorageError validateAccess(DiskStore store, @Nullable UUID networkId, @Nullable UUID playerId) {
		if (networkId == null) {
			return StorageError.NOT_BOUND;
		}
		NetworkRecord network = store.getNetwork(networkId);
		if (network == null) {
			return StorageError.DISCONNECTED;
		}
		if (!network.hasFullAccess(playerId)) {
			return StorageError.NOT_OWNER;
		}
		return StorageError.NONE;
	}

	public static boolean canManageAccessPoint(@Nullable NetworkRecord network, @Nullable UUID binder, @Nullable UUID playerId) {
		if (playerId == null) {
			return false;
		}
		if (network == null) {
			return true;
		}
		return network.isOwnedBy(playerId) || playerId.equals(binder);
	}

	public static InteractionResult deny(Player player, StorageError error) {
		player.sendOverlayMessage(Component.translatable(error.translationKey()));
		return InteractionResult.CONSUME;
	}
}
