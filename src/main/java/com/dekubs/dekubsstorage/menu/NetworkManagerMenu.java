package com.dekubs.dekubsstorage.menu;

import com.dekubs.dekubsstorage.registry.ModBlocks;
import com.dekubs.dekubsstorage.registry.ModMenus;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;

public class NetworkManagerMenu extends AbstractContainerMenu {
	private final ContainerLevelAccess access;
	private int page;

	public NetworkManagerMenu(int containerId, Inventory inventory) {
		this(containerId, inventory, ContainerLevelAccess.NULL);
	}

	public NetworkManagerMenu(int containerId, Inventory inventory, ContainerLevelAccess access) {
		super(ModMenus.NETWORK_MANAGER, containerId);
		this.access = access;
	}

	public int page() {
		return this.page;
	}

	public void setPage(int page) {
		this.page = Math.max(0, page);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		return ItemStack.EMPTY;
	}

	@Override
	public boolean stillValid(Player player) {
		if (player.level().isClientSide()) {
			return true;
		}
		if (this.access == ContainerLevelAccess.NULL) {
			return false;
		}
		return stillValid(this.access, player, ModBlocks.NETWORK_MANAGER);
	}
}
