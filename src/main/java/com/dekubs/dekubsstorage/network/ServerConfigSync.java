package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.config.ServerConfig;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import org.jspecify.annotations.Nullable;

public final class ServerConfigSync {
	private ServerConfigSync() {
	}

	public static ServerConfigPayload buildPayload(MinecraftServer server, ServerPlayer player) {
		ServerConfig config = ServerConfig.get();
		return new ServerConfigPayload(
			config.maxSharedPlayers(),
			config.liveRefreshEnabled(),
			config.liveRefreshIntervalTicks(),
			canEditServerConfig(server, player)
		);
	}

	public static boolean canEditServerConfig(MinecraftServer server, ServerPlayer player) {
		if (server == null || player == null) {
			return false;
		}
		return canEditServerConfig(
			server.isSingleplayerOwner(player.nameAndId()),
			player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)
		);
	}

	static boolean canEditServerConfig(boolean singleplayerOwner, boolean hasGamemasterPermission) {
		return singleplayerOwner || hasGamemasterPermission;
	}

	public static void sendTo(ServerPlayer player, MinecraftServer server) {
		ServerPlayNetworking.send(player, buildPayload(server, player));
	}

	public static void broadcast(MinecraftServer server) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			sendTo(player, server);
		}
	}

	public static void handleRequest(ServerPlayer player) {
		MinecraftServer server = serverOf(player);
		if (server != null) {
			sendTo(player, server);
		}
	}

	public static void handleUpdate(ServerPlayer player, ServerConfigUpdatePayload payload) {
		MinecraftServer server = serverOf(player);
		if (server == null) {
			return;
		}
		if (!canEditServerConfig(server, player)) {
			sendTo(player, server);
			return;
		}
		ServerConfig config = ServerConfig.get();
		config.setMaxSharedPlayers(payload.maxSharedPlayers());
		config.setLiveRefreshEnabled(payload.liveRefreshEnabled());
		config.setLiveRefreshIntervalTicks(payload.liveRefreshIntervalTicks());
		config.save();
		broadcast(server);
	}

	private static @Nullable MinecraftServer serverOf(ServerPlayer player) {
		if (player.level() instanceof ServerLevel level) {
			return level.getServer();
		}
		return null;
	}
}
