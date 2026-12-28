package com.dekubs.dekubsstorage.client.compat.ipn;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.anti_ad.mc.ipn.api.access.IPN;

final class IpnLockedSlotsAccess {
	private IpnLockedSlotsAccess() {
	}

	static Set<Integer> lockedInventorySlots() {
		List<?> lockedSlots = IPN.getInstance().getLockedSlots();
		if (lockedSlots == null || lockedSlots.isEmpty()) {
			return Set.of();
		}
		Set<Integer> result = new LinkedHashSet<>();
		for (Object value : lockedSlots) {
			if (value instanceof Number number) {
				result.add(number.intValue());
			}
		}
		return result;
	}
}
