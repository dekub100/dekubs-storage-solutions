package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.block.WirelessAccessPointBlockEntity;
import com.dekubs.dekubsstorage.menu.WirelessAccessPointMenu;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

public final class AccessPointFilterService {
	private AccessPointFilterService() {
	}

	public static void handleSet(ServerPlayer player, SetAccessPointFilterPayload payload) {
		if (!(player.containerMenu instanceof WirelessAccessPointMenu menu)) {
			return;
		}
		if (!menu.pos().equals(payload.pos()) || !menu.stillValid(player)) {
			return;
		}
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		if (!(level.getBlockEntity(payload.pos()) instanceof WirelessAccessPointBlockEntity accessPoint)) {
			return;
		}
		applyFilter(level, accessPoint, payload.filter());
	}

	public static boolean applyFilter(ServerLevel level, WirelessAccessPointBlockEntity accessPoint, ItemStack requested) {
		ItemStack normalized = ItemStack.EMPTY;
		if (requested != null && !requested.isEmpty()) {
			if (!requested.isItemEnabled(level.enabledFeatures())) {
				return false;
			}
			normalized = requested.copyWithCount(1);
		}
		accessPoint.setFilter(normalized);
		broadcast(level, accessPoint.getBlockPos(), accessPoint.getFilter());
		return true;
	}

	private static void broadcast(ServerLevel level, BlockPos pos, ItemStack filter) {
		AccessPointFilterPayload payload = new AccessPointFilterPayload(pos, filter);
		for (ServerPlayer viewer : level.getServer().getPlayerList().getPlayers()) {
			if (viewer.containerMenu instanceof WirelessAccessPointMenu menu
				&& menu.pos().equals(pos)
				&& menu.stillValid(viewer)) {
				ServerPlayNetworking.send(viewer, payload);
			}
		}
	}
}
