package com.dekubs.dekubsstorage.client.compat.ipn;

import com.dekubs.dekubsstorage.network.DepositInventoryPayload;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;

public final class IpnLockedSlots {
	public static final String IPN_MOD_ID = "inventoryprofilesnext";

	private IpnLockedSlots() {
	}

	public static boolean isLoaded() {
		return FabricLoader.getInstance().isModLoaded(IPN_MOD_ID);
	}

	public static int skippedMainInventoryMask() {
		if (!isLoaded()) {
			return 0;
		}
		try {
			return DepositInventoryPayload.maskForInventorySlots(IpnLockedSlotsAccess.lockedInventorySlots());
		} catch (Throwable ignored) {
			return 0;
		}
	}

	public static Set<Integer> lockedInventorySlots() {
		if (!isLoaded()) {
			return Set.of();
		}
		try {
			return IpnLockedSlotsAccess.lockedInventorySlots();
		} catch (Throwable ignored) {
			return Set.of();
		}
	}

	public static boolean isConfigModifierDown() {
		return InputConstants.isKeyDown(InputConstants.KEY_LALT)
			|| InputConstants.isKeyDown(InputConstants.KEY_RALT);
	}
}
