package com.dekubs.dekubsstorage.block;

import com.dekubs.dekubsstorage.menu.WirelessAccessPointMenu;
import com.dekubs.dekubsstorage.registry.ModBlockEntities;
import com.dekubs.dekubsstorage.registry.ModComponents;
import com.mojang.serialization.Codec;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

public class WirelessAccessPointBlockEntity extends BlockEntity implements Container, MenuProvider {
	public static final int INSERT_SLOT = 0;
	private static final int CONTAINER_SIZE = 1;

	private @Nullable UUID boundNetwork;
	private @Nullable String boundNetworkName;
	private ItemStack insertStack = ItemStack.EMPTY;

	public WirelessAccessPointBlockEntity(BlockPos worldPosition, BlockState blockState) {
		super(ModBlockEntities.WIRELESS_ACCESS_POINT, worldPosition, blockState);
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
		this.insertStack = loaded.isEmpty() ? ItemStack.EMPTY : loaded.copyWithCount(Math.min(loaded.getCount(), loaded.getMaxStackSize()));
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.storeNullable("bound_network", UUIDUtil.CODEC, this.boundNetwork);
		output.storeNullable("bound_network_name", Codec.STRING, this.boundNetworkName);
		if (!this.insertStack.isEmpty()) {
			output.storeNullable("insert_item", ItemStack.OPTIONAL_CODEC, this.insertStack);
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
	public int getContainerSize() {
		return CONTAINER_SIZE;
	}

	@Override
	public boolean isEmpty() {
		return this.insertStack.isEmpty();
	}

	@Override
	public ItemStack getItem(int slot) {
		return slot == INSERT_SLOT ? this.insertStack : ItemStack.EMPTY;
	}

	@Override
	public ItemStack removeItem(int slot, int count) {
		if (slot != INSERT_SLOT || this.insertStack.isEmpty() || count <= 0) {
			return ItemStack.EMPTY;
		}
		ItemStack removed = this.insertStack.split(count);
		if (!removed.isEmpty()) {
			this.setChanged();
		}
		return removed;
	}

	@Override
	public ItemStack removeItemNoUpdate(int slot) {
		if (slot != INSERT_SLOT) {
			return ItemStack.EMPTY;
		}
		ItemStack removed = this.insertStack;
		this.insertStack = ItemStack.EMPTY;
		return removed;
	}

	@Override
	public void setItem(int slot, ItemStack stack) {
		if (slot != INSERT_SLOT) {
			return;
		}
		this.insertStack = stack;
		if (!stack.isEmpty()) {
			stack.limitSize(this.getMaxStackSize(stack));
		}
		this.setChanged();
	}

	@Override
	public boolean stillValid(Player player) {
		return Container.stillValidBlockEntity(this, player);
	}

	@Override
	public void clearContent() {
		this.insertStack = ItemStack.EMPTY;
		this.setChanged();
	}
}
