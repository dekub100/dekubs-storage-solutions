package com.dekubs.dekubsstorage.block;

import com.dekubs.dekubsstorage.DekubsStorage;
import com.dekubs.dekubsstorage.storage.DiskStore;
import com.dekubs.dekubsstorage.storage.NetworkSummary;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.StoragePreconditions;
import net.fabricmc.fabric.api.transfer.v1.storage.base.InsertionOnlyStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.fabricmc.fabric.api.transfer.v1.transaction.base.SnapshotParticipant;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

public final class WirelessAccessPointItemStorage extends SnapshotParticipant<List<WirelessAccessPointItemStorage.PendingDeposit>>
	implements InsertionOnlyStorage<ItemVariant> {
	private final Supplier<@Nullable DiskStore> storeSupplier;
	private final Supplier<@Nullable UUID> networkSupplier;
	private final List<PendingDeposit> pending = new ArrayList<>();

	public WirelessAccessPointItemStorage(
		Supplier<@Nullable DiskStore> storeSupplier,
		Supplier<@Nullable UUID> networkSupplier
	) {
		this.storeSupplier = storeSupplier;
		this.networkSupplier = networkSupplier;
	}

	@Override
	public boolean supportsInsertion() {
		return true;
	}

	@Override
	public long insert(ItemVariant resource, long maxAmount, TransactionContext transaction) {
		StoragePreconditions.notBlankNotNegative(resource, maxAmount);
		if (maxAmount <= 0L) {
			return 0L;
		}
		DiskStore store = this.storeSupplier.get();
		UUID networkId = this.networkSupplier.get();
		if (store == null || networkId == null || store.getNetwork(networkId) == null) {
			return 0L;
		}
		if (store.installedDisks(networkId).isEmpty()) {
			return 0L;
		}
		NetworkSummary summary = store.summary(networkId);
		long free = Math.max(0L, summary.capacity() - summary.stored());
		for (PendingDeposit deposit : this.pending) {
			free -= deposit.amount();
		}
		long accepted = Math.min(maxAmount, Math.min(free, Integer.MAX_VALUE));
		if (accepted <= 0L) {
			return 0L;
		}
		this.updateSnapshots(transaction);
		this.pending.add(new PendingDeposit(resource.toStack(1), (int) accepted));
		return accepted;
	}

	@Override
	protected List<PendingDeposit> createSnapshot() {
		return List.copyOf(this.pending);
	}

	@Override
	protected void readSnapshot(List<PendingDeposit> snapshot) {
		this.pending.clear();
		this.pending.addAll(snapshot);
	}

	@Override
	protected void onFinalCommit() {
		if (this.pending.isEmpty()) {
			return;
		}
		DiskStore store = this.storeSupplier.get();
		UUID networkId = this.networkSupplier.get();
		if (store != null && networkId != null) {
			for (PendingDeposit deposit : this.pending) {
				int remaining = deposit.amount();
				while (remaining > 0) {
					int accepted = store.deposit(networkId, deposit.stack(), remaining);
					if (accepted <= 0) {
						DekubsStorage.LOGGER.warn(
							"Wireless access point could not deposit {} x{} into network {}",
							deposit.stack().getItem(),
							remaining,
							networkId
						);
						break;
					}
					remaining -= accepted;
				}
			}
		}
		this.pending.clear();
	}

	public record PendingDeposit(ItemStack stack, int amount) {
	}
}
