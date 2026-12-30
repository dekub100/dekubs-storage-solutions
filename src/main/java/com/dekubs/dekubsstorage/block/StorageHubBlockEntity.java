package com.dekubs.dekubsstorage.block;

import com.dekubs.dekubsstorage.menu.StorageHubMenu;
import com.dekubs.dekubsstorage.menu.StorageHubOpenData;
import com.dekubs.dekubsstorage.network.NetworkManagerService;
import com.dekubs.dekubsstorage.network.StorageHubLimits;
import com.dekubs.dekubsstorage.registry.ModBlockEntities;
import com.dekubs.dekubsstorage.storage.DiskStore;
import com.dekubs.dekubsstorage.storage.EndpointLocation;
import com.dekubs.dekubsstorage.storage.HubRecord;
import com.dekubs.dekubsstorage.storage.NetworkRecord;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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

public class StorageHubBlockEntity extends BlockEntity implements ExtendedMenuProvider<StorageHubOpenData> {
	private @Nullable UUID hubId;

	public StorageHubBlockEntity(BlockPos worldPosition, BlockState blockState) {
		super(ModBlockEntities.STORAGE_HUB, worldPosition, blockState);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		this.hubId = input.read("hub_id", UUIDUtil.CODEC).orElse(null);
		if (this.level instanceof ServerLevel serverLevel) {
			this.ensureHubRecord(DiskStore.get(serverLevel));
		}
	}

	@Override
	public void setLevel(Level level) {
		super.setLevel(level);
		if (!(level instanceof ServerLevel serverLevel) || this.hubId == null) {
			return;
		}
		DiskStore store = DiskStore.get(serverLevel);
		if (store.getHub(this.hubId) == null) {
			return;
		}
		EndpointLocation location = new EndpointLocation(serverLevel.dimension().identifier(), this.worldPosition);
		if (store.updateHubLocation(this.hubId, location)) {
			NetworkManagerService.broadcastRows(serverLevel.getServer());
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.storeNullable("hub_id", UUIDUtil.CODEC, this.hubId);
	}

	public @Nullable UUID getHubId() {
		return this.hubId;
	}

	public UUID ensureHubId() {
		if (this.hubId == null) {
			this.hubId = UUID.randomUUID();
			this.setChanged();
		}
		return this.hubId;
	}

	public UUID ensureHubRecord(DiskStore store) {
		UUID id = this.ensureHubId();
		HubRecord hub = store.ensureHub(id);
		UUID boundNetwork = hub.boundNetwork();
		if (boundNetwork != null && store.getNetwork(boundNetwork) == null) {
			store.unbindHub(id);
		}
		if (this.level instanceof ServerLevel serverLevel) {
			EndpointLocation location = new EndpointLocation(serverLevel.dimension().identifier(), this.worldPosition);
			if (store.updateHubLocation(id, location)) {
				NetworkManagerService.broadcastRows(serverLevel.getServer());
			}
		}
		return id;
	}

	@Override
	public Component getDisplayName() {
		return Component.translatable("container.dekubs_storage.storage_hub");
	}

	@Override
	public StorageHubMenu createMenu(int containerId, Inventory inventory, Player player) {
		return new StorageHubMenu(containerId, inventory, this);
	}

	@Override
	public StorageHubOpenData getScreenOpeningData(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel serverLevel)) {
			return new StorageHubOpenData(this.worldPosition, this.ensureHubId(), null, null, true, List.of());
		}
		DiskStore store = DiskStore.get(serverLevel);
		UUID id = this.ensureHubRecord(store);
		HubRecord hub = store.getHub(id);
		UUID networkId = hub == null ? null : hub.boundNetwork();
		NetworkRecord network = store.getNetwork(networkId);
		if (networkId != null && network == null) {
			store.unbindHub(id);
			networkId = null;
		}
		String networkName = network == null ? null : network.name();
		boolean unbound = networkId == null;
		List<com.dekubs.dekubsstorage.network.StorageHubStatePayload.DiskBayEntry> diskEntries = StorageHubMenu.buildDiskEntries(
			store,
			id,
			0,
			StorageHubLimits.DISK_BAY_PAGE_SIZE
		);
		return new StorageHubOpenData(this.worldPosition, id, networkId, networkName, unbound, diskEntries);
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		if (this.level instanceof ServerLevel serverLevel && this.hubId != null) {
			DiskStore store = DiskStore.get(serverLevel);
			for (ItemStack disk : store.removeHub(this.hubId)) {
				Block.popResource(serverLevel, pos, disk);
			}
			NetworkManagerService.broadcastRows(serverLevel.getServer());
		}
		super.preRemoveSideEffects(pos, state);
	}
}
