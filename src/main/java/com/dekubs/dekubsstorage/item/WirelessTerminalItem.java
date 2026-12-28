package com.dekubs.dekubsstorage.item;

import com.dekubs.dekubsstorage.block.StorageHubBlock;
import com.dekubs.dekubsstorage.block.StorageHubBlockEntity;
import com.dekubs.dekubsstorage.menu.WirelessTerminalMenuProvider;
import com.dekubs.dekubsstorage.network.StorageError;
import com.dekubs.dekubsstorage.registry.ModComponents;
import com.dekubs.dekubsstorage.storage.DiskStore;
import com.dekubs.dekubsstorage.storage.NetworkRecord;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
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
			return deny(serverPlayer, StorageError.NOT_BOUND);
		}
		DiskStore store = DiskStore.get(serverLevel);
		StorageError access = validateAccess(store, networkId, serverPlayer.getUUID());
		if (access != StorageError.NONE) {
			return deny(serverPlayer, access);
		}
		NetworkRecord network = store.getNetwork(networkId);
		if (network == null) {
			return deny(serverPlayer, StorageError.DISCONNECTED);
		}
		int terminalSlot = hand == InteractionHand.MAIN_HAND
			? serverPlayer.getInventory().getSelectedSlot()
			: Inventory.SLOT_OFFHAND;
		serverPlayer.openMenu(new WirelessTerminalMenuProvider(networkId, network.displayName(), terminalSlot));
		return InteractionResult.SUCCESS;
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		if (!context.isSecondaryUseActive()) {
			return InteractionResult.PASS;
		}
		Player player = context.getPlayer();
		if (player == null) {
			return InteractionResult.PASS;
		}
		Level level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		if (!(level.getBlockState(pos).getBlock() instanceof StorageHubBlock)) {
			return InteractionResult.PASS;
		}
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.PASS;
		}
		if (!(level.getBlockEntity(pos) instanceof StorageHubBlockEntity hub)) {
			return InteractionResult.PASS;
		}
		DiskStore store = DiskStore.get(serverLevel);
		UUID networkId = hub.ensureNetworkId();
		store.getOrCreateNetwork(networkId, null);
		StorageError access = validateAccess(store, networkId, serverPlayer.getUUID());
		if (access != StorageError.NONE) {
			return deny(serverPlayer, access);
		}
		NetworkRecord network = store.getNetwork(networkId);
		if (network == null) {
			return deny(serverPlayer, StorageError.DISCONNECTED);
		}
		Component displayName = network.displayName();
		bind(context.getItemInHand(), networkId, network.name());
		serverPlayer.sendOverlayMessage(Component.translatable("gui.dekubs_storage.terminal.bound", displayName));
		return InteractionResult.SUCCESS;
	}

	public static void bind(ItemStack stack, UUID networkId, @Nullable String displayName) {
		stack.set(ModComponents.BOUND_NETWORK, networkId);
		stack.set(ModComponents.BOUND_NETWORK_NAME, displayName);
	}

	public static @Nullable UUID boundNetwork(@Nullable ItemStack stack) {
		return stack == null ? null : stack.get(ModComponents.BOUND_NETWORK);
	}

	public static @Nullable String cachedNetworkName(@Nullable ItemStack stack) {
		return stack == null ? null : stack.get(ModComponents.BOUND_NETWORK_NAME);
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
		if (networkId == null) {
			return StorageError.NOT_BOUND;
		}
		NetworkRecord network = store.getNetwork(networkId);
		if (network == null) {
			return StorageError.DISCONNECTED;
		}
		if (!network.isOwnedBy(playerId)) {
			return StorageError.NOT_OWNER;
		}
		return StorageError.NONE;
	}

	private static InteractionResult deny(ServerPlayer player, StorageError error) {
		player.sendOverlayMessage(Component.translatable(error.translationKey()));
		return InteractionResult.CONSUME;
	}
}
