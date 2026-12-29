package com.dekubs.dekubsstorage.block;

import com.dekubs.dekubsstorage.item.NetworkBinding;
import com.dekubs.dekubsstorage.network.StorageError;
import com.dekubs.dekubsstorage.storage.DiskStore;
import com.dekubs.dekubsstorage.storage.HubRecord;
import com.dekubs.dekubsstorage.storage.NetworkRecord;
import java.util.UUID;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

public final class EndpointBreakGuard {
	private EndpointBreakGuard() {
	}

	public static void register() {
		PlayerBlockBreakEvents.BEFORE.register(EndpointBreakGuard::beforeBlockBreak);
	}

	public static boolean beforeBlockBreak(
		Level level,
		Player player,
		BlockPos pos,
		BlockState state,
		@Nullable BlockEntity blockEntity
	) {
		if (level.isClientSide() || player.isCreative()) {
			return true;
		}
		if (!(level instanceof ServerLevel serverLevel)) {
			return true;
		}
		if (blockEntity instanceof StorageHubBlockEntity hub) {
			return allowHubBreak(serverLevel, player, hub);
		}
		if (blockEntity instanceof WirelessAccessPointBlockEntity accessPoint) {
			return allowAccessPointBreak(serverLevel, player, accessPoint);
		}
		return true;
	}

	private static boolean allowHubBreak(ServerLevel level, Player player, StorageHubBlockEntity hub) {
		UUID hubId = hub.getHubId();
		if (hubId == null) {
			return true;
		}
		DiskStore store = DiskStore.get(level);
		HubRecord hubRecord = store.getHub(hubId);
		if (hubRecord == null || hubRecord.boundNetwork() == null) {
			return true;
		}
		NetworkRecord network = store.getNetwork(hubRecord.boundNetwork());
		if (network == null) {
			store.unbindHub(hubId);
			return true;
		}
		if (network.isOwnedBy(player.getUUID())) {
			return true;
		}
		NetworkBinding.deny(player, StorageError.NOT_OWNER);
		return false;
	}

	private static boolean allowAccessPointBreak(
		ServerLevel level,
		Player player,
		WirelessAccessPointBlockEntity accessPoint
	) {
		DiskStore store = DiskStore.get(level);
		if (!accessPoint.ensureValidBinding(store)) {
			return true;
		}
		NetworkRecord network = store.getNetwork(accessPoint.getBoundNetwork());
		if (network == null) {
			return true;
		}
		if (network.hasFullAccess(player.getUUID())) {
			return true;
		}
		NetworkBinding.deny(player, StorageError.NOT_OWNER);
		return false;
	}
}
