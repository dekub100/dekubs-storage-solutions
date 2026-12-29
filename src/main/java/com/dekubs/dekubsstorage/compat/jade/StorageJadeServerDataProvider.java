package com.dekubs.dekubsstorage.compat.jade;

import com.dekubs.dekubsstorage.DekubsStorage;
import com.dekubs.dekubsstorage.block.StorageHubBlockEntity;
import com.dekubs.dekubsstorage.block.WirelessAccessPointBlockEntity;
import com.dekubs.dekubsstorage.compat.overlay.NetworkOverlayData;
import com.dekubs.dekubsstorage.storage.DiskStore;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IServerDataProvider;

public final class StorageJadeServerDataProvider implements IServerDataProvider<BlockAccessor> {
	public static final StorageJadeServerDataProvider INSTANCE = new StorageJadeServerDataProvider();

	private StorageJadeServerDataProvider() {
	}

	@Override
	public Identifier getUid() {
		return DekubsStorage.id("overlay");
	}

	@Override
	public void appendServerData(CompoundTag data, BlockAccessor accessor) {
		if (!(accessor.getLevel() instanceof ServerLevel serverLevel)) {
			return;
		}
		DiskStore store = DiskStore.get(serverLevel);
		if (accessor.getBlockEntity() instanceof StorageHubBlockEntity hub) {
			NetworkOverlayData.fromHub(store, hub.getHubId()).write(data);
		} else if (accessor.getBlockEntity() instanceof WirelessAccessPointBlockEntity accessPoint) {
			NetworkOverlayData.fromAccessPoint(store, accessPoint.getBoundNetwork()).write(data);
		}
	}
}
