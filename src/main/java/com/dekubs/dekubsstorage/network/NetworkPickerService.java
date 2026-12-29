package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.advancement.ModCriteria;
import com.dekubs.dekubsstorage.block.StorageHubBlockEntity;
import com.dekubs.dekubsstorage.block.WirelessAccessPointBlockEntity;
import com.dekubs.dekubsstorage.item.WirelessTerminalItem;
import com.dekubs.dekubsstorage.menu.StorageHubMenu;
import com.dekubs.dekubsstorage.menu.WirelessAccessPointMenu;
import com.dekubs.dekubsstorage.menu.WirelessTerminalMenu;
import com.dekubs.dekubsstorage.menu.WirelessTerminalMenuProvider;
import com.dekubs.dekubsstorage.storage.DiskStore;
import com.dekubs.dekubsstorage.storage.HubRecord;
import com.dekubs.dekubsstorage.storage.NetworkRecord;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public final class NetworkPickerService {
	private NetworkPickerService() {
	}

	public static void handleList(ServerPlayer player, NetworkPickerListRequestPayload payload) {
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		DiskStore store = DiskStore.get(level);
		List<NetworkRecord> accessible = store.accessibleNetworks(player.getUUID());
		int totalEntries = accessible.size();
		int totalPages = Math.max(1, (totalEntries + StorageHubLimits.PICKER_PAGE_SIZE - 1) / StorageHubLimits.PICKER_PAGE_SIZE);
		int requestedPage = payload.page();
		int page = Math.max(0, Math.min(requestedPage, totalPages - 1));
		int from = page * StorageHubLimits.PICKER_PAGE_SIZE;
		int to = Math.min(from + StorageHubLimits.PICKER_PAGE_SIZE, totalEntries);
		List<NetworkPickerEntry> entries = new ArrayList<>(to - from);
		for (NetworkRecord network : accessible.subList(from, to)) {
			String name = network.name() == null ? "" : network.name();
			String role = network.isOwnedBy(player.getUUID()) ? "owner" : "full";
			entries.add(new NetworkPickerEntry(network.id(), name, role, network.color()));
		}
		ServerPlayNetworking.send(player, new NetworkPickerListPayload(page, totalPages, totalEntries, entries));
	}

	public static void handleSelect(ServerPlayer player, PickerSelectPayload payload) {
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		DiskStore store = DiskStore.get(level);
		if (payload.networkId() == null) {
			sendError(player, StorageError.INVALID_REQUEST);
			return;
		}
		switch (payload.target()) {
			case HUB -> selectHub(level, store, player, payload.pos(), payload.networkId());
			case TERMINAL -> selectTerminal(level, store, player, payload.slot(), payload.networkId());
			case WAP -> selectAccessPoint(level, store, player, payload.pos(), payload.networkId());
		}
	}

	public static void handleCreate(ServerPlayer player, PickerCreatePayload payload) {
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		DiskStore store = DiskStore.get(level);
		switch (payload.target()) {
			case HUB -> createForHub(level, store, player, payload.pos());
			case TERMINAL -> createForTerminal(level, store, player, payload.slot());
			case WAP -> createForAccessPoint(level, store, player, payload.pos());
		}
	}

	public static void handleDisconnect(ServerPlayer player, PickerDisconnectPayload payload) {
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		DiskStore store = DiskStore.get(level);
		switch (payload.target()) {
			case HUB -> disconnectHub(level, store, player, payload.pos());
			case TERMINAL -> disconnectTerminal(level, store, player, payload.slot());
			case WAP -> disconnectAccessPoint(level, store, player, payload.pos());
		}
	}

	private static void selectHub(ServerLevel level, DiskStore store, ServerPlayer player, BlockPos pos, UUID networkId) {
		HubRecord hub = resolveHub(level, store, player, pos);
		if (hub == null) {
			sendError(player, StorageError.INVALID_REQUEST);
			return;
		}
		NetworkRecord target = store.getNetwork(networkId);
		if (target == null) {
			sendError(player, StorageError.DISCONNECTED);
			return;
		}
		if (!canChangeHub(store, hub, player)) {
			sendError(player, StorageError.NOT_OWNER);
			return;
		}
		if (!target.hasFullAccess(player.getUUID())) {
			sendError(player, StorageError.NOT_OWNER);
			return;
		}
		store.bindHub(hub.id(), target.id());
		ModCriteria.NETWORK_CONNECT.trigger(player);
		NetworkManagerService.broadcastRows(level.getServer());
		openHub(player, level, pos);
	}

	private static void createForHub(ServerLevel level, DiskStore store, ServerPlayer player, BlockPos pos) {
		HubRecord hub = resolveHub(level, store, player, pos);
		if (hub == null) {
			sendError(player, StorageError.INVALID_REQUEST);
			return;
		}
		if (!canChangeHub(store, hub, player)) {
			sendError(player, StorageError.NOT_OWNER);
			return;
		}
		NetworkRecord created = store.createNetwork(player.getUUID());
		store.bindHub(hub.id(), created.id());
		ModCriteria.NETWORK_CONNECT.trigger(player);
		NetworkNameSync.broadcast(level.getServer());
		NetworkManagerService.broadcastRows(level.getServer());
		openHub(player, level, pos);
	}

	private static void disconnectHub(ServerLevel level, DiskStore store, ServerPlayer player, BlockPos pos) {
		HubRecord hub = resolveHub(level, store, player, pos);
		if (hub == null) {
			sendError(player, StorageError.INVALID_REQUEST);
			return;
		}
		UUID boundNetwork = hub.boundNetwork();
		if (boundNetwork == null) {
			sendError(player, StorageError.NOT_BOUND);
			return;
		}
		if (!store.isOwnedBy(boundNetwork, player.getUUID())) {
			sendError(player, StorageError.NOT_OWNER);
			return;
		}
		store.unbindHub(hub.id());
		NetworkManagerService.broadcastRows(level.getServer());
		openHub(player, level, pos);
	}

	private static HubRecord resolveHub(ServerLevel level, DiskStore store, ServerPlayer player, BlockPos pos) {
		if (pos == null) {
			return null;
		}
		if (!(player.containerMenu instanceof StorageHubMenu menu)
			|| !menu.pos().equals(pos)
			|| !menu.stillValid(player)) {
			return null;
		}
		if (!(level.getBlockEntity(pos) instanceof StorageHubBlockEntity hubBlock)) {
			return null;
		}
		UUID hubId = hubBlock.ensureHubRecord(store);
		return store.ensureHub(hubId);
	}

	private static boolean canChangeHub(DiskStore store, HubRecord hub, ServerPlayer player) {
		UUID boundNetwork = hub.boundNetwork();
		if (boundNetwork == null) {
			return true;
		}
		NetworkRecord network = store.getNetwork(boundNetwork);
		if (network == null) {
			store.unbindHub(hub.id());
			return true;
		}
		return network.isOwnedBy(player.getUUID());
	}

	private static void openHub(ServerPlayer player, ServerLevel level, BlockPos pos) {
		if (level.getBlockEntity(pos) instanceof StorageHubBlockEntity hubBlock) {
			player.openMenu(hubBlock);
		}
	}

	private static void selectTerminal(ServerLevel level, DiskStore store, ServerPlayer player, int slot, UUID networkId) {
		ItemStack stack = resolveTerminalStack(player, slot);
		if (stack == null) {
			sendError(player, StorageError.INVALID_REQUEST);
			return;
		}
		NetworkRecord target = store.getNetwork(networkId);
		if (target == null) {
			sendError(player, StorageError.DISCONNECTED);
			return;
		}
		if (!target.hasFullAccess(player.getUUID())) {
			sendError(player, StorageError.NOT_OWNER);
			return;
		}
		WirelessTerminalItem.bind(stack, target.id(), target.name(), target.color());
		WirelessTerminalItem.syncInventory(player);
		ModCriteria.NETWORK_CONNECT.trigger(player);
		ModCriteria.TERMINAL_BIND.trigger(player);
		NetworkNameSync.sendTo(player, level.getServer());
		player.openMenu(new WirelessTerminalMenuProvider(target.id(), target.displayName(), slot));
	}

	private static void createForTerminal(ServerLevel level, DiskStore store, ServerPlayer player, int slot) {
		ItemStack stack = resolveTerminalStack(player, slot);
		if (stack == null) {
			sendError(player, StorageError.INVALID_REQUEST);
			return;
		}
		NetworkRecord created = store.createNetwork(player.getUUID());
		WirelessTerminalItem.bind(stack, created.id(), created.name(), created.color());
		WirelessTerminalItem.syncInventory(player);
		ModCriteria.NETWORK_CONNECT.trigger(player);
		ModCriteria.TERMINAL_BIND.trigger(player);
		NetworkNameSync.broadcast(level.getServer());
		NetworkManagerService.broadcastRows(level.getServer());
		player.openMenu(new WirelessTerminalMenuProvider(created.id(), created.displayName(), slot));
	}

	private static void disconnectTerminal(ServerLevel level, DiskStore store, ServerPlayer player, int slot) {
		ItemStack stack = resolveTerminalStack(player, slot);
		if (stack == null) {
			sendError(player, StorageError.INVALID_REQUEST);
			return;
		}
		WirelessTerminalItem.clearBinding(stack);
		WirelessTerminalItem.syncInventory(player);
		if (player.containerMenu instanceof WirelessTerminalMenu) {
			player.closeContainer();
		}
		ServerPlayNetworking.send(
			player,
			new OpenNetworkPickerPayload(PickerTarget.TERMINAL, BlockPos.ZERO, slot, null, null)
		);
	}

	private static ItemStack resolveTerminalStack(ServerPlayer player, int slot) {
		if (slot < 0 || (slot >= Inventory.INVENTORY_SIZE && slot != Inventory.SLOT_OFFHAND)) {
			return null;
		}
		ItemStack stack = player.getInventory().getItem(slot);
		if (stack.isEmpty() || !(stack.getItem() instanceof WirelessTerminalItem)) {
			return null;
		}
		return stack;
	}

	private static void selectAccessPoint(
		ServerLevel level,
		DiskStore store,
		ServerPlayer player,
		BlockPos pos,
		UUID networkId
	) {
		WirelessAccessPointBlockEntity accessPoint = resolveAccessPoint(level, store, player, pos);
		if (accessPoint == null) {
			sendError(player, StorageError.INVALID_REQUEST);
			return;
		}
		NetworkRecord target = store.getNetwork(networkId);
		if (target == null) {
			sendError(player, StorageError.DISCONNECTED);
			return;
		}
		if (!canChangeAccessPoint(store, accessPoint, player)) {
			sendError(player, StorageError.NOT_OWNER);
			return;
		}
		if (!target.hasFullAccess(player.getUUID())) {
			sendError(player, StorageError.NOT_OWNER);
			return;
		}
		accessPoint.setBinding(target.id(), player.getUUID());
		ModCriteria.NETWORK_CONNECT.trigger(player);
		ModCriteria.ACCESS_POINT_BIND.trigger(player);
		player.openMenu(accessPoint);
	}

	private static void createForAccessPoint(ServerLevel level, DiskStore store, ServerPlayer player, BlockPos pos) {
		WirelessAccessPointBlockEntity accessPoint = resolveAccessPoint(level, store, player, pos);
		if (accessPoint == null) {
			sendError(player, StorageError.INVALID_REQUEST);
			return;
		}
		if (!canChangeAccessPoint(store, accessPoint, player)) {
			sendError(player, StorageError.NOT_OWNER);
			return;
		}
		NetworkRecord created = store.createNetwork(player.getUUID());
		accessPoint.setBinding(created.id(), player.getUUID());
		ModCriteria.NETWORK_CONNECT.trigger(player);
		ModCriteria.ACCESS_POINT_BIND.trigger(player);
		NetworkNameSync.broadcast(level.getServer());
		NetworkManagerService.broadcastRows(level.getServer());
		player.openMenu(accessPoint);
	}

	private static void disconnectAccessPoint(
		ServerLevel level,
		DiskStore store,
		ServerPlayer player,
		BlockPos pos
	) {
		WirelessAccessPointBlockEntity accessPoint = resolveAccessPoint(level, store, player, pos);
		if (accessPoint == null) {
			sendError(player, StorageError.INVALID_REQUEST);
			return;
		}
		UUID boundNetwork = accessPoint.getBoundNetwork();
		if (boundNetwork == null) {
			sendError(player, StorageError.NOT_BOUND);
			return;
		}
		if (!canChangeAccessPoint(store, accessPoint, player)) {
			sendError(player, StorageError.NOT_OWNER);
			return;
		}
		accessPoint.clearBinding();
		player.openMenu(accessPoint);
	}

	private static WirelessAccessPointBlockEntity resolveAccessPoint(
		ServerLevel level,
		DiskStore store,
		ServerPlayer player,
		BlockPos pos
	) {
		if (pos == null) {
			return null;
		}
		if (!(player.containerMenu instanceof WirelessAccessPointMenu menu)
			|| !menu.pos().equals(pos)
			|| !menu.stillValid(player)) {
			return null;
		}
		if (!(level.getBlockEntity(pos) instanceof WirelessAccessPointBlockEntity accessPoint)) {
			return null;
		}
		accessPoint.ensureValidBinding(store);
		return accessPoint;
	}

	private static boolean canChangeAccessPoint(
		DiskStore store,
		WirelessAccessPointBlockEntity accessPoint,
		ServerPlayer player
	) {
		UUID boundNetwork = accessPoint.getBoundNetwork();
		if (boundNetwork == null) {
			return true;
		}
		NetworkRecord network = store.getNetwork(boundNetwork);
		if (network == null) {
			accessPoint.clearBinding();
			return true;
		}
		return com.dekubs.dekubsstorage.item.NetworkBinding.canManageAccessPoint(
			network,
			accessPoint.getBinder(),
			player.getUUID()
		);
	}

	private static void sendError(ServerPlayer player, StorageError error) {
		ServerPlayNetworking.send(player, new PickerResultPayload(error));
	}
}
