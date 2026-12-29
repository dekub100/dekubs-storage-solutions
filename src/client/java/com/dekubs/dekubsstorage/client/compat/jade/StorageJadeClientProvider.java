package com.dekubs.dekubsstorage.client.compat.jade;

import com.dekubs.dekubsstorage.DekubsStorage;
import com.dekubs.dekubsstorage.block.StorageHubBlock;
import com.dekubs.dekubsstorage.block.WirelessAccessPointBlock;
import com.dekubs.dekubsstorage.compat.overlay.NetworkOverlayData;
import net.minecraft.resources.Identifier;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.config.IPluginConfig;

public final class StorageJadeClientProvider implements IBlockComponentProvider {
	public static final StorageJadeClientProvider INSTANCE = new StorageJadeClientProvider();

	private StorageJadeClientProvider() {
	}

	public static void register(IWailaClientRegistration registration) {
		registration.registerBlockComponent(INSTANCE, StorageHubBlock.class);
		registration.registerBlockComponent(INSTANCE, WirelessAccessPointBlock.class);
	}

	@Override
	public Identifier getUid() {
		return DekubsStorage.id("overlay");
	}

	@Override
	public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
		NetworkOverlayData overlay = NetworkOverlayData.read(accessor.getServerData());
		if (overlay == null) {
			return;
		}
		if (!overlay.connected()) {
			tooltip.add(NetworkOverlayData.unconnectedLine());
			return;
		}
		tooltip.add(overlay.identityLine());
		if (accessor.getBlock() instanceof StorageHubBlock) {
			tooltip.add(overlay.capacityLine());
		}
	}
}
