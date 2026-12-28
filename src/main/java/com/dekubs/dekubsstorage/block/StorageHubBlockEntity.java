package com.dekubs.dekubsstorage.block;

import com.dekubs.dekubsstorage.menu.StorageHubMenu;
import com.dekubs.dekubsstorage.menu.StorageHubOpenData;
import com.dekubs.dekubsstorage.registry.ModBlockEntities;
import com.dekubs.dekubsstorage.storage.DiskStore;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

public class StorageHubBlockEntity extends BlockEntity implements ExtendedMenuProvider<StorageHubOpenData> {
	private @Nullable UUID networkId;

	public StorageHubBlockEntity(BlockPos worldPosition, BlockState blockState) {
		super(ModBlockEntities.STORAGE_HUB, worldPosition, blockState);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		this.networkId = input.read("network_id", UUIDUtil.CODEC).orElse(null);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.storeNullable("network_id", UUIDUtil.CODEC, this.networkId);
	}

	public @Nullable UUID getNetworkId() {
		return this.networkId;
	}

	public UUID initializeForPlacement() {
		this.networkId = UUID.randomUUID();
		this.setChanged();
		return this.networkId;
	}

	public UUID ensureNetworkId() {
		if (this.networkId == null) {
			this.networkId = UUID.randomUUID();
			this.setChanged();
		}
		return this.networkId;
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
		return new StorageHubOpenData(this.worldPosition, this.ensureNetworkId());
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		if (this.level instanceof ServerLevel serverLevel && this.networkId != null) {
			DiskStore store = DiskStore.get(serverLevel);
			for (ItemStack disk : store.removeNetwork(this.networkId)) {
				Block.popResource(serverLevel, pos, disk);
			}
		}
		super.preRemoveSideEffects(pos, state);
	}
}
