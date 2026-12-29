package com.dekubs.dekubsstorage.block;

import com.dekubs.dekubsstorage.DekubsStorage;
import com.dekubs.dekubsstorage.storage.DiskStore;
import com.dekubs.dekubsstorage.storage.NetworkRecord;
import com.dekubs.dekubsstorage.storage.NetworkSummary;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StoragePreconditions;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.fabricmc.fabric.api.transfer.v1.transaction.base.SnapshotParticipant;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

public final class WirelessAccessPointItemStorage extends SnapshotParticipant<WirelessAccessPointItemStorage.State>
	implements Storage<ItemVariant> {
	private final Supplier<@Nullable DiskStore> storeSupplier;
	private final Supplier<@Nullable UUID> networkSupplier;
	private final Supplier<@Nullable UUID> binderSupplier;
	private final Supplier<ItemStack> filterSupplier;
	private final LongSupplier localRevisionSupplier;
	private final List<PendingDeposit> pendingDeposits = new ArrayList<>();
	private final List<PendingExtraction> pendingExtractions = new ArrayList<>();

	public WirelessAccessPointItemStorage(
		Supplier<@Nullable DiskStore> storeSupplier,
		Supplier<@Nullable UUID> networkSupplier,
		Supplier<@Nullable UUID> binderSupplier
	) {
		this(storeSupplier, networkSupplier, binderSupplier, () -> ItemStack.EMPTY, () -> 0L);
	}

	public WirelessAccessPointItemStorage(
		Supplier<@Nullable DiskStore> storeSupplier,
		Supplier<@Nullable UUID> networkSupplier,
		Supplier<@Nullable UUID> binderSupplier,
		Supplier<ItemStack> filterSupplier,
		LongSupplier localRevisionSupplier
	) {
		this.storeSupplier = storeSupplier;
		this.networkSupplier = networkSupplier;
		this.binderSupplier = binderSupplier;
		this.filterSupplier = filterSupplier;
		this.localRevisionSupplier = localRevisionSupplier;
	}

	@Override
	public boolean supportsInsertion() {
		return true;
	}

	@Override
	public boolean supportsExtraction() {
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
		UUID binderId = this.binderSupplier.get();
		if (store == null || !this.hasBinderAccess(store, networkId, binderId)) {
			return 0L;
		}
		if (store.installedDisks(networkId).isEmpty()) {
			return 0L;
		}
		NetworkSummary summary = store.summary(networkId);
		long free = Math.max(0L, summary.capacity() - summary.stored());
		for (PendingDeposit deposit : this.pendingDeposits) {
			free -= deposit.amount();
		}
		long accepted = Math.min(maxAmount, Math.min(free, Integer.MAX_VALUE));
		if (accepted <= 0L) {
			return 0L;
		}
		this.updateSnapshots(transaction);
		this.pendingDeposits.add(new PendingDeposit(resource.toStack(1), (int) accepted));
		return accepted;
	}

	@Override
	public long extract(ItemVariant resource, long maxAmount, TransactionContext transaction) {
		StoragePreconditions.notBlankNotNegative(resource, maxAmount);
		if (maxAmount <= 0L) {
			return 0L;
		}
		DiskStore store = this.storeSupplier.get();
		UUID networkId = this.networkSupplier.get();
		UUID binderId = this.binderSupplier.get();
		ItemStack filter = this.filterSupplier.get();
		if (store == null || filter == null || filter.isEmpty() || !this.hasBinderAccess(store, networkId, binderId)) {
			return 0L;
		}
		ItemVariant variant = ItemVariant.of(filter);
		if (!variant.equals(resource)) {
			return 0L;
		}
		long available = this.availableAmount(store, networkId, filter, variant);
		long accepted = Math.min(maxAmount, Math.min(available, Integer.MAX_VALUE));
		if (accepted <= 0L) {
			return 0L;
		}
		this.updateSnapshots(transaction);
		this.pendingExtractions.add(new PendingExtraction(variant, (int) accepted));
		return accepted;
	}

	private long availableAmount(DiskStore store, UUID networkId, ItemStack filter, ItemVariant variant) {
		long committed = store.countInNetwork(networkId, filter);
		long reserved = 0L;
		for (PendingExtraction extraction : this.pendingExtractions) {
			if (extraction.variant().equals(variant)) {
				reserved += extraction.amount();
			}
		}
		return Math.max(0L, committed - reserved);
	}

	private boolean hasBinderAccess(DiskStore store, @Nullable UUID networkId, @Nullable UUID binderId) {
		if (networkId == null || binderId == null) {
			return false;
		}
		NetworkRecord network = store.getNetwork(networkId);
		return network != null && network.hasFullAccess(binderId);
	}

	@Override
	public Iterator<StorageView<ItemVariant>> iterator() {
		DiskStore store = this.storeSupplier.get();
		UUID networkId = this.networkSupplier.get();
		UUID binderId = this.binderSupplier.get();
		ItemStack filter = this.filterSupplier.get();
		if (store == null
			|| filter == null
			|| filter.isEmpty()
			|| !this.hasBinderAccess(store, networkId, binderId)
			|| store.countInNetwork(networkId, filter) <= 0L) {
			return Collections.emptyIterator();
		}
		return Collections.<StorageView<ItemVariant>>singletonList(new FilteredView(filter)).iterator();
	}

	@Override
	public long getVersion() {
		if (Transaction.isOpen()) {
			throw new IllegalStateException("getVersion() may not be called during a transaction.");
		}
		DiskStore store = this.storeSupplier.get();
		long storeVersion = store == null ? 0L : store.version();
		return storeVersion + this.localRevisionSupplier.getAsLong();
	}

	@Override
	protected State createSnapshot() {
		return new State(List.copyOf(this.pendingDeposits), List.copyOf(this.pendingExtractions));
	}

	@Override
	protected void readSnapshot(State snapshot) {
		this.pendingDeposits.clear();
		this.pendingDeposits.addAll(snapshot.deposits());
		this.pendingExtractions.clear();
		this.pendingExtractions.addAll(snapshot.extractions());
	}

	@Override
	protected void onFinalCommit() {
		if (this.pendingDeposits.isEmpty() && this.pendingExtractions.isEmpty()) {
			return;
		}
		DiskStore store = this.storeSupplier.get();
		UUID networkId = this.networkSupplier.get();
		UUID binderId = this.binderSupplier.get();
		if (store != null && this.hasBinderAccess(store, networkId, binderId)) {
			for (PendingExtraction extraction : this.pendingExtractions) {
				int remaining = extraction.amount();
				ItemStack stack = extraction.variant().toStack(1);
				while (remaining > 0) {
					int taken = store.take(networkId, stack, remaining);
					if (taken <= 0) {
						DekubsStorage.LOGGER.warn(
							"Wireless access point could not extract {} x{} from network {}",
							stack.getItem(),
							remaining,
							networkId
						);
						break;
					}
					remaining -= taken;
				}
			}
			for (PendingDeposit deposit : this.pendingDeposits) {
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
		this.pendingExtractions.clear();
		this.pendingDeposits.clear();
	}

	private final class FilteredView implements StorageView<ItemVariant> {
		private final ItemStack filter;
		private final ItemVariant variant;

		private FilteredView(ItemStack filter) {
			this.filter = WirelessAccessPointBlockEntity.normalizeFilter(filter);
			this.variant = ItemVariant.of(this.filter);
		}

		@Override
		public long extract(ItemVariant resource, long maxAmount, TransactionContext transaction) {
			if (resource == null || !this.variant.equals(resource)) {
				return 0L;
			}
			return WirelessAccessPointItemStorage.this.extract(resource, maxAmount, transaction);
		}

		@Override
		public boolean isResourceBlank() {
			return false;
		}

		@Override
		public ItemVariant getResource() {
			return this.variant;
		}

		@Override
		public long getAmount() {
			DiskStore store = WirelessAccessPointItemStorage.this.storeSupplier.get();
			UUID networkId = WirelessAccessPointItemStorage.this.networkSupplier.get();
			UUID binderId = WirelessAccessPointItemStorage.this.binderSupplier.get();
			if (store == null || !WirelessAccessPointItemStorage.this.hasBinderAccess(store, networkId, binderId)) {
				return 0L;
			}
			return WirelessAccessPointItemStorage.this.availableAmount(store, networkId, this.filter, this.variant);
		}

		@Override
		public long getCapacity() {
			return this.getAmount();
		}
	}

	public record State(List<PendingDeposit> deposits, List<PendingExtraction> extractions) {
	}

	public record PendingDeposit(ItemStack stack, int amount) {
	}

	public record PendingExtraction(ItemVariant variant, int amount) {
	}
}
