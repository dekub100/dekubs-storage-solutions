package com.dekubs.dekubsstorage.compat.wthit;

import com.dekubs.dekubsstorage.block.StorageHubBlockEntity;
import com.dekubs.dekubsstorage.block.WirelessAccessPointBlockEntity;
import mcp.mobius.waila.api.ICommonRegistrar;
import mcp.mobius.waila.api.IWailaCommonPlugin;

public final class StorageWthitCommonPlugin implements IWailaCommonPlugin {
	@Override
	public void register(ICommonRegistrar registrar) {
		registrar.blockData(StorageHubOverlayDataProvider.INSTANCE, StorageHubBlockEntity.class);
		registrar.blockData(AccessPointOverlayDataProvider.INSTANCE, WirelessAccessPointBlockEntity.class);
	}
}
