package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record DepositInventoryPayload(UUID networkId, int skippedMainMask) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<DepositInventoryPayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("deposit_inventory")
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, DepositInventoryPayload> STREAM_CODEC = StreamCodec.composite(
		UUIDUtil.STREAM_CODEC,
		DepositInventoryPayload::networkId,
		ByteBufCodecs.VAR_INT,
		DepositInventoryPayload::skippedMainMask,
		DepositInventoryPayload::new
	);

	private static final int MAIN_SLOT_MASK = (1 << StorageHubLimits.MAIN_INVENTORY_SIZE) - 1;

	public static int normalizeSkippedMask(int rawMask) {
		return rawMask & MAIN_SLOT_MASK;
	}

	public static boolean isSkipped(int mask, int relativeMainIndex) {
		if (relativeMainIndex < 0 || relativeMainIndex >= StorageHubLimits.MAIN_INVENTORY_SIZE) {
			return true;
		}
		return (mask & (1 << relativeMainIndex)) != 0;
	}

	public static int maskForInventorySlots(Iterable<Integer> inventorySlots) {
		if (inventorySlots == null) {
			return 0;
		}
		int mask = 0;
		for (Integer inventorySlot : inventorySlots) {
			if (inventorySlot == null) {
				continue;
			}
			int relative = inventorySlot - StorageHubLimits.MAIN_INVENTORY_START;
			if (relative >= 0 && relative < StorageHubLimits.MAIN_INVENTORY_SIZE) {
				mask |= 1 << relative;
			}
		}
		return mask;
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
