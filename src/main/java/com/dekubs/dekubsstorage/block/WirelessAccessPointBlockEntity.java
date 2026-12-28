package com.dekubs.dekubsstorage.block;

import com.dekubs.dekubsstorage.menu.WirelessAccessPointMenu;
import com.dekubs.dekubsstorage.menu.WirelessAccessPointOpenData;
import com.dekubs.dekubsstorage.registry.ModBlockEntities;
import com.dekubs.dekubsstorage.registry.ModComponents;
import com.dekubs.dekubsstorage.storage.DiskStore;
import com.mojang.serialization.Codec;
import java.util.UUID;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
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
	private @Nullable String boundNetworkName;
	private final SimpleContainer insertSlot = new SimpleContainer(CONTAINER_SIZE) {
		@Override
		public void setChanged() {
			WirelessAccessPointBlockEntity.this.setChanged();
		}
	};
	private final WirelessAccessPointItemStorage itemStorage = new WirelessAccessPointItemStorage(
		this::resolveStore,
		this::getBoundNetwork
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

	public @Nullable String getBoundNetworkName() {
		return this.boundNetworkName;
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		this.boundNetwork = input.read("bound_network", UUIDUtil.CODEC).orElse(null);
		this.boundNetworkName = input.read("bound_network_name", Codec.STRING).orElse(null);
		ItemStack loaded = input.read("insert_item", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
		ItemStack insert = loaded.isEmpty() ? ItemStack.EMPTY : loaded.copyWithCount(Math.min(loaded.getCount(), loaded.getMaxStackSize()));
		this.insertSlot.items.set(INSERT_SLOT, insert);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.storeNullable("bound_network", UUIDUtil.CODEC, this.boundNetwork);
		output.storeNullable("bound_network_name", Codec.STRING, this.boundNetworkName);
		ItemStack insert = this.insertSlot.getItem(INSERT_SLOT);
		if (!insert.isEmpty()) {
			output.storeNullable("insert_item", ItemStack.OPTIONAL_CODEC, insert);
		}
	}

	@Override
	protected void applyImplicitComponents(DataComponentGetter components) {
		super.applyImplicitComponents(components);
		this.boundNetwork = components.get(ModComponents.BOUND_NETWORK);
		this.boundNetworkName = components.get(ModComponents.BOUND_NETWORK_NAME);
	}

	@Override
	protected void collectImplicitComponents(DataComponentMap.Builder components) {
		super.collectImplicitComponents(components);
		components.set(ModComponents.BOUND_NETWORK, this.boundNetwork);
		components.set(ModComponents.BOUND_NETWORK_NAME, this.boundNetworkName);
	}

	@Override
	public Component getDisplayName() {
		return Component.translatable("container.dekubs_storage.wireless_access_point");
	}

	@Override
	public @Nullable AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
		return new WirelessAccessPointMenu(containerId, inventory, this);
	}

	@Override
	public WirelessAccessPointOpenData getScreenOpeningData(ServerPlayer player) {
		return new WirelessAccessPointOpenData(this.boundNetwork, this.boundNetworkName);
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
			ItemStack leftover = this.insertSlot.removeItemNoUpdate(INSERT_SLOT);
			if (!leftover.isEmpty()) {
				Block.popResource(serverLevel, pos, leftover);
			}
		}
		super.preRemoveSideEffects(pos, state);
	}
}
