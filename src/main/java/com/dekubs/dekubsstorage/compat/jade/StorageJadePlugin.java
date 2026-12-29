package com.dekubs.dekubsstorage.compat.jade;

import com.dekubs.dekubsstorage.block.StorageHubBlock;
import com.dekubs.dekubsstorage.block.WirelessAccessPointBlock;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

@WailaPlugin
public class StorageJadePlugin implements IWailaPlugin {
	private static final String CLIENT_PROVIDER = "com.dekubs.dekubsstorage.client.compat.jade.StorageJadeClientProvider";

	@Override
	public void register(IWailaCommonRegistration registration) {
		registration.registerBlockDataProvider(StorageJadeServerDataProvider.INSTANCE, StorageHubBlock.class);
		registration.registerBlockDataProvider(StorageJadeServerDataProvider.INSTANCE, WirelessAccessPointBlock.class);
	}

	@Override
	public void registerClient(IWailaClientRegistration registration) {
		try {
			Class.forName(CLIENT_PROVIDER)
				.getMethod("register", IWailaClientRegistration.class)
				.invoke(null, registration);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException("Failed to register Jade client providers", e);
		}
	}
}
