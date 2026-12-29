package com.dekubs.dekubsstorage.compat.wthit;

import com.dekubs.dekubsstorage.block.StorageHubBlockEntity;
import com.dekubs.dekubsstorage.compat.overlay.NetworkOverlayData;
import com.dekubs.dekubsstorage.storage.DiskStore;
import mcp.mobius.waila.api.IDataProvider;
import mcp.mobius.waila.api.IDataWriter;
import mcp.mobius.waila.api.IPluginConfig;
import mcp.mobius.waila.api.IServerAccessor;

public final class StorageHubOverlayDataProvider implements IDataProvider<StorageHubBlockEntity> {
	public static final StorageHubOverlayDataProvider INSTANCE = new StorageHubOverlayDataProvider();

	private StorageHubOverlayDataProvider() {
	}

	@Override
	public void appendData(IDataWriter data, IServerAccessor<StorageHubBlockEntity> accessor, IPluginConfig config) {
		NetworkOverlayData.fromHub(DiskStore.get(accessor.getLevel()), accessor.getTarget().getHubId()).write(data.raw());
	}
}
