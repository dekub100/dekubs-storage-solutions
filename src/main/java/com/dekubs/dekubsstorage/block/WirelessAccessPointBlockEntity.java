package com.dekubs.dekubsstorage.block;

import com.dekubs.dekubsstorage.menu.WirelessAccessPointMenu;
import com.dekubs.dekubsstorage.menu.WirelessAccessPointOpenData;
import com.dekubs.dekubsstorage.network.NetworkManagerService;
import com.dekubs.dekubsstorage.registry.ModBlockEntities;
import com.dekubs.dekubsstorage.storage.DiskStore;
import com.dekubs.dekubsstorage.storage.EndpointLocation;
import com.dekubs.dekubsstorage.storage.NetworkRecord;
import java.util.UUID;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

public class WirelessAccessPointBlockEntity extends BlockEntity implements ExtendedMenuProvider<WirelessAccessPointOpenData> {
	public static final int INSERT_SLOT = 0;
	private static final int CONTAINER_SIZE = 1;

	private @Nullable UUID boundNetwork;
	private @Nullable UUID binder;
	private ItemStack filter = ItemStack.EMPTY;
	private long localRevision;
	private final SimpleContainer insertSlot = new SimpleContainer(CONTAINER_SIZE) {
		@Override
		public void setChanged() {
			WirelessAccessPointBlockEntity.this.setChanged();
		}
	};
	private final WirelessAccessPointItemStorage itemStorage = new WirelessAccessPointItemStorage(
		this::resolveStore,
		this::getBoundNetwork,
		this::getBinder,
		this::getFilter,
		this::getLocalRevision
	);

	public WirelessAccessPointBlockEntity(BlockPos worldPosition, BlockState blockState) {
		super(ModBlockEntities.WIRELESS_ACCESS_POINT, worldPosition, blockState);
	}

	private @Nullable DiskStore resolveStore() {
		return this.level instanceof ServerLevel serverLevel ? DiskStore.get(serverLevel) : null;
	}

	public Storage<ItemVariant> getItemStorage(@Nullable Direction side) {
		return this.itemStorage;
	}

	public SimpleContainer getInsertContainer() {
		return this.insertSlot;
	}

	public @Nullable UUID getBoundNetwork() {
		return this.boundNetwork;
	}

	public @Nullable UUID getBinder() {
		return this.binder;
	}

	public ItemStack getFilter() {
		return this.filter.copy();
	}

	public static ItemStack normalizeFilter(@Nullable ItemStack stack) {
		if (stack == null || stack.isEmpty()) {
			return ItemStack.EMPTY;
		}
		return stack.copyWithCount(1);
	}

	public void setFilter(ItemStack stack) {
		this.filter = normalizeFilter(stack);
		this.localRevision++;
		this.setChanged();
	}

	public long getLocalRevision() {
		return this.localRevision;
	}

	public void setBinding(UUID networkId, UUID binderId) {
		this.boundNetwork = networkId;
		this.binder = binderId;
		this.localRevision++;
		this.setChanged();
		this.syncEndpointIndex();
	}

	public void clearBinding() {
		this.boundNetwork = null;
		this.binder = null;
		this.localRevision++;
		this.setChanged();
		this.syncEndpointIndex();
	}

	public boolean ensureValidBinding(DiskStore store) {
		if (this.boundNetwork != null && store.getNetwork(this.boundNetwork) == null) {
			this.clearBinding();
		}
		return this.boundNetwork != null;
	}

	@Override
	public void setLevel(Level level) {
		super.setLevel(level);
		this.syncEndpointIndex();
	}

	private void syncEndpointIndex() {
		if (!(this.level instanceof ServerLevel serverLevel)) {
			return;
		}
		DiskStore store = DiskStore.get(serverLevel);
		EndpointLocation location = new EndpointLocation(serverLevel.dimension().identifier(), this.worldPosition);
		boolean changed;
		if (this.boundNetwork != null && store.getNetwork(this.boundNetwork) != null) {
			changed = store.setAccessPointBinding(location, this.boundNetwork);
		} else {
			changed = store.removeAccessPoint(location);
		}
		if (changed) {
			NetworkManagerService.broadcastRows(serverLevel.getServer());
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		this.boundNetwork = input.read("bound_network", UUIDUtil.CODEC).orElse(null);
		this.binder = input.read("binder", UUIDUtil.CODEC).orElse(null);
		ItemStack loaded = input.read("insert_item", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
		ItemStack insert = loaded.isEmpty() ? ItemStack.EMPTY : loaded.copyWithCount(Math.min(loaded.getCount(), loaded.getMaxStackSize()));
		this.insertSlot.items.set(INSERT_SLOT, insert);
		this.filter = normalizeFilter(input.read("filter", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY));
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.storeNullable("bound_network", UUIDUtil.CODEC, this.boundNetwork);
		output.storeNullable("binder", UUIDUtil.CODEC, this.binder);
		ItemStack insert = this.insertSlot.getItem(INSERT_SLOT);
		if (!insert.isEmpty()) {
			output.storeNullable("insert_item", ItemStack.OPTIONAL_CODEC, insert);
		}
		if (!this.filter.isEmpty()) {
			output.storeNullable("filter", ItemStack.OPTIONAL_CODEC, this.filter);
		}
	}

	@Override
	public Component getDisplayName() {
		return Component.translatable("container.dekubs_storage.wireless_access_point");
	}

	@Override
	public WirelessAccessPointMenu createMenu(int containerId, Inventory inventory, Player player) {
		return new WirelessAccessPointMenu(containerId, inventory, this, player);
	}

	@Override
	public WirelessAccessPointOpenData getScreenOpeningData(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel serverLevel)) {
			return new WirelessAccessPointOpenData(this.worldPosition, null, null, true, ItemStack.EMPTY);
		}
		DiskStore store = DiskStore.get(serverLevel);
		this.ensureValidBinding(store);
		UUID networkId = this.boundNetwork;
		NetworkRecord network = store.getNetwork(networkId);
		String name = network == null ? null : network.name();
		boolean canManage = networkId == null || this.canManageBinding(network, player);
		return new WirelessAccessPointOpenData(this.worldPosition, networkId, name, canManage, this.getFilter());
	}

	public boolean canManageBinding(@Nullable NetworkRecord network, Player player) {
		if (this.boundNetwork == null || network == null) {
			return true;
		}
		return com.dekubs.dekubsstorage.item.NetworkBinding.canManageAccessPoint(network, this.binder, player.getUUID());
	}

	public int getContainerSize() {
		return this.insertSlot.getContainerSize();
	}

	public boolean isEmpty() {
		return this.insertSlot.isEmpty();
	}

	public ItemStack getItem(int slot) {
		return this.insertSlot.getItem(slot);
	}

	public ItemStack removeItem(int slot, int count) {
		return this.insertSlot.removeItem(slot, count);
	}

	public ItemStack removeItemNoUpdate(int slot) {
		return this.insertSlot.removeItemNoUpdate(slot);
	}

	public void setItem(int slot, ItemStack stack) {
		this.insertSlot.setItem(slot, stack);
	}

	public void clearContent() {
		this.insertSlot.clearContent();
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		if (this.level instanceof ServerLevel serverLevel) {
			DiskStore store = DiskStore.get(serverLevel);
			EndpointLocation location = new EndpointLocation(serverLevel.dimension().identifier(), pos);
			if (store.removeAccessPoint(location)) {
				NetworkManagerService.broadcastRows(serverLevel.getServer());
			}
			ItemStack leftover = this.insertSlot.removeItemNoUpdate(INSERT_SLOT);
			if (!leftover.isEmpty()) {
				Block.popResource(serverLevel, pos, leftover);
			}
		}
		super.preRemoveSideEffects(pos, state);
	}
}
