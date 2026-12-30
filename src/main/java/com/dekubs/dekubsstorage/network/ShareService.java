package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.advancement.ModCriteria;
import com.dekubs.dekubsstorage.config.ServerConfig;
import com.dekubs.dekubsstorage.storage.DiskStore;
import com.dekubs.dekubsstorage.storage.NetworkRecord;
import com.dekubs.dekubsstorage.storage.NetworkRole;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.util.StringUtil;
import org.jspecify.annotations.Nullable;

public final class ShareService {
	private ShareService() {
	}

	public static void handleList(ServerPlayer player, UUID networkId) {
		if (networkId == null || !(player.level() instanceof ServerLevel level)) {
			return;
		}
		NetworkRecord network = DiskStore.get(level).getNetwork(networkId);
		if (network == null || !network.isOwnedBy(player.getUUID())) {
			sendError(player, networkId, network, network == null ? StorageError.DISCONNECTED : StorageError.NOT_OWNER);
			return;
		}
		sendList(player, level, networkId, network, StorageError.NONE);
	}

	public static void handleAdd(ServerPlayer player, ShareAddPayload payload) {
		UUID networkId = payload.networkId();
		if (networkId == null || !(player.level() instanceof ServerLevel level)) {
			return;
		}
		DiskStore store = DiskStore.get(level);
		NetworkRecord network = store.getNetwork(networkId);
		if (network == null || !network.isOwnedBy(player.getUUID())) {
			sendError(player, networkId, network, network == null ? StorageError.DISCONNECTED : StorageError.NOT_OWNER);
			return;
		}
		String playerName = payload.playerName() == null ? "" : payload.playerName().trim();
		if (playerName.isEmpty() || !StringUtil.isValidPlayerName(playerName)) {
			sendList(player, level, networkId, network, StorageError.SHARE_PLAYER_NOT_FOUND);
			return;
		}
		if (network.access().size() >= ServerConfig.get().maxSharedPlayers()) {
			sendList(player, level, networkId, network, StorageError.SHARE_LIMIT_REACHED);
			return;
		}
		MinecraftServer server = level.getServer();
		NameAndId target = resolveTarget(server, playerName);
		if (target == null) {
			sendList(player, level, networkId, network, StorageError.SHARE_PLAYER_NOT_FOUND);
			return;
		}
		if (target.id().equals(player.getUUID()) || target.id().equals(network.owner())) {
			sendList(player, level, networkId, network, StorageError.SHARE_SELF);
			return;
		}
		if (network.access().containsKey(target.id())) {
			sendList(player, level, networkId, network, StorageError.SHARE_ALREADY_EXISTS);
			return;
		}
		if (!store.grantNetworkAccess(networkId, target.id(), NetworkRole.FULL)) {
			sendList(player, level, networkId, network, StorageError.SHARE_ALREADY_EXISTS);
			return;
		}
		ModCriteria.NETWORK_SHARE.trigger(player);
		NetworkManagerService.broadcastRows(level.getServer());
		sendList(player, level, networkId, network, StorageError.NONE);
	}

	public static void handleRemove(ServerPlayer player, ShareRemovePayload payload) {
		UUID networkId = payload.networkId();
		if (networkId == null || !(player.level() instanceof ServerLevel level)) {
			return;
		}
		DiskStore store = DiskStore.get(level);
		NetworkRecord network = store.getNetwork(networkId);
		if (network == null || !network.isOwnedBy(player.getUUID())) {
			sendError(player, networkId, network, network == null ? StorageError.DISCONNECTED : StorageError.NOT_OWNER);
			return;
		}
		UUID playerId = payload.playerId();
		if (playerId == null) {
			sendList(player, level, networkId, network, StorageError.INVALID_REQUEST);
			return;
		}
		if (!store.revokeNetworkAccess(networkId, playerId)) {
			sendList(player, level, networkId, network, StorageError.SHARE_NOT_FOUND);
			return;
		}
		NetworkManagerService.broadcastRows(level.getServer());
		sendList(player, level, networkId, network, StorageError.NONE);
	}

	private static void sendError(ServerPlayer player, UUID networkId, @Nullable NetworkRecord network, StorageError error) {
		String customName = network == null || network.name() == null ? "" : network.name();
		ServerPlayNetworking.send(player, new ShareListPayload(networkId, customName, List.of(), error));
	}

	private static void sendList(ServerPlayer player, ServerLevel level, UUID networkId, NetworkRecord network, StorageError error) {
		MinecraftServer server = level.getServer();
		List<ShareListPayload.ShareEntry> entries = network.access().keySet().stream()
			.map(playerId -> new ShareListPayload.ShareEntry(playerId, resolveName(server, playerId)))
			.sorted(Comparator
				.comparing(ShareListPayload.ShareEntry::name, String.CASE_INSENSITIVE_ORDER)
				.thenComparing(entry -> entry.playerId().toString()))
			.limit(StorageHubLimits.HARD_MAX_SHARE_ENTRIES)
			.toList();
		String customName = network.name() == null ? "" : network.name();
		ServerPlayNetworking.send(player, new ShareListPayload(networkId, customName, entries, error));
	}

	private static @Nullable NameAndId resolveTarget(MinecraftServer server, String name) {
		ServerPlayer online = server.getPlayerList().getPlayerByName(name);
		if (online != null) {
			return online.nameAndId();
		}
		return server.services().nameToIdCache().get(name).orElse(null);
	}

	private static String resolveName(MinecraftServer server, UUID playerId) {
		ServerPlayer online = server.getPlayerList().getPlayer(playerId);
		if (online != null) {
			return online.nameAndId().name();
		}
		return server.services().nameToIdCache().get(playerId).map(NameAndId::name).orElse(playerId.toString());
	}
}
