package com.dekubs.dekubsstorage.client.compat.wthit;

import com.dekubs.dekubsstorage.block.StorageHubBlock;
import com.dekubs.dekubsstorage.compat.overlay.NetworkOverlayData;
import mcp.mobius.waila.api.IBlockAccessor;
import mcp.mobius.waila.api.IBlockComponentProvider;
import mcp.mobius.waila.api.IPluginConfig;
import mcp.mobius.waila.api.ITooltip;

public final class StorageWthitClientProvider implements IBlockComponentProvider {
	public static final StorageWthitClientProvider INSTANCE = new StorageWthitClientProvider();

	private StorageWthitClientProvider() {
	}

	@Override
	public void appendBody(ITooltip tooltip, IBlockAccessor accessor, IPluginConfig config) {
		NetworkOverlayData overlay = NetworkOverlayData.read(accessor.getData().raw());
		if (overlay == null) {
			return;
		}
		if (!overlay.connected()) {
			tooltip.addLine(NetworkOverlayData.unconnectedLine());
			return;
		}
		tooltip.addLine(overlay.identityLine());
		if (accessor.getBlock() instanceof StorageHubBlock) {
			tooltip.addLine(overlay.capacityLine());
		}
	}
}
