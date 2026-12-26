package com.dekubs.dekubsstorage.block;

import com.dekubs.dekubsstorage.registry.ModBlockEntities;
import com.dekubs.dekubsstorage.registry.ModComponents;
import com.dekubs.dekubsstorage.storage.DiskStore;
import com.dekubs.dekubsstorage.storage.DiskTiers;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

public class StorageHubBlockEntity extends BlockEntity {
	private @Nullable UUID networkId;
	private @Nullable UUID owner;
	private final List<ItemStack> installedDisks = new ArrayList<>();

	public StorageHubBlockEntity(BlockPos worldPosition, BlockState blockState) {
		super(ModBlockEntities.STORAGE_HUB, worldPosition, blockState);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		this.networkId = input.read("network_id", UUIDUtil.CODEC).orElse(null);
		this.owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
		this.installedDisks.clear();
		input.listOrEmpty("installed_disks", ItemStack.CODEC).stream()
			.filter(DiskTiers::isDiskItem)
			.forEach(this.installedDisks::add);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.storeNullable("network_id", UUIDUtil.CODEC, this.networkId);
		output.storeNullable("owner", UUIDUtil.CODEC, this.owner);
		ValueOutput.TypedOutputList<ItemStack> disks = output.list("installed_disks", ItemStack.CODEC);
		for (ItemStack disk : this.installedDisks) {
			disks.add(disk);
		}
	}

	public @Nullable UUID getNetworkId() {
		return this.networkId;
	}

	public @Nullable UUID getOwner() {
		return this.owner;
	}

	public boolean isOwnedBy(UUID playerId) {
		return this.owner != null && this.owner.equals(playerId);
	}

	public void initializeForPlacement(@Nullable UUID ownerId) {
		this.networkId = UUID.randomUUID();
		this.owner = ownerId;
		this.setChanged();
	}

	public UUID ensureNetworkId() {
		if (this.networkId == null) {
			this.networkId = UUID.randomUUID();
			this.setChanged();
		}
		return this.networkId;
	}

	public List<ItemStack> getInstalledDisks() {
		return Collections.unmodifiableList(this.installedDisks);
	}

	public void addInstalledDisk(ItemStack disk) {
		this.installedDisks.add(disk);
		this.setChanged();
	}

	public @Nullable ItemStack removeLastInstalledDisk() {
		if (this.installedDisks.isEmpty()) {
			return null;
		}
		ItemStack removed = this.installedDisks.remove(this.installedDisks.size() - 1);
		this.setChanged();
		return removed;
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		if (this.level instanceof ServerLevel serverLevel) {
			DiskStore store = DiskStore.get(serverLevel);
			UUID currentNetwork = this.networkId;
			List<ItemStack> dropped = new ArrayList<>(this.installedDisks.size());
			for (ItemStack disk : this.installedDisks) {
				UUID diskId = disk.get(ModComponents.DISK_ID);
				if (currentNetwork != null && diskId != null) {
					store.removeDisk(currentNetwork, diskId);
				}
				store.refreshSummary(disk);
				dropped.add(disk.copy());
			}
			this.installedDisks.clear();
			if (currentNetwork != null) {
				store.removeNetwork(currentNetwork);
			}
			for (ItemStack disk : dropped) {
				Block.popResource(serverLevel, pos, disk);
			}
		}
		super.preRemoveSideEffects(pos, state);
	}
}
