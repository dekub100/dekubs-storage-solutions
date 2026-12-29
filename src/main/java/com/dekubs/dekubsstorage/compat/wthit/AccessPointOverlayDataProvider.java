package com.dekubs.dekubsstorage.compat.wthit;

import com.dekubs.dekubsstorage.block.WirelessAccessPointBlockEntity;
import com.dekubs.dekubsstorage.compat.overlay.NetworkOverlayData;
import com.dekubs.dekubsstorage.storage.DiskStore;
import mcp.mobius.waila.api.IDataProvider;
import mcp.mobius.waila.api.IDataWriter;
import mcp.mobius.waila.api.IPluginConfig;
import mcp.mobius.waila.api.IServerAccessor;

public final class AccessPointOverlayDataProvider implements IDataProvider<WirelessAccessPointBlockEntity> {
	public static final AccessPointOverlayDataProvider INSTANCE = new AccessPointOverlayDataProvider();

	private AccessPointOverlayDataProvider() {
	}

	@Override
	public void appendData(IDataWriter data, IServerAccessor<WirelessAccessPointBlockEntity> accessor, IPluginConfig config) {
		NetworkOverlayData.fromAccessPoint(DiskStore.get(accessor.getLevel()), accessor.getTarget().getBoundNetwork()).write(data.raw());
	}
}
