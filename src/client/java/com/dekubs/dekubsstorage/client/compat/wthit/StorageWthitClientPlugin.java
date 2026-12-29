package com.dekubs.dekubsstorage.client.compat.wthit;

import com.dekubs.dekubsstorage.block.StorageHubBlock;
import com.dekubs.dekubsstorage.block.WirelessAccessPointBlock;
import mcp.mobius.waila.api.IClientRegistrar;
import mcp.mobius.waila.api.IWailaClientPlugin;

public final class StorageWthitClientPlugin implements IWailaClientPlugin {
	@Override
	public void register(IClientRegistrar registrar) {
		registrar.body(StorageWthitClientProvider.INSTANCE, StorageHubBlock.class);
		registrar.body(StorageWthitClientProvider.INSTANCE, WirelessAccessPointBlock.class);
	}
}
