package com.dekubs.dekubsstorage.menu;

import java.util.UUID;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;

public record WirelessTerminalMenuProvider(UUID networkId, Component displayName, int terminalSlot)
	implements ExtendedMenuProvider<WirelessTerminalOpenData> {
	@Override
	public Component getDisplayName() {
		return this.displayName;
	}

	@Override
	public WirelessTerminalMenu createMenu(int containerId, Inventory inventory, Player player) {
		return new WirelessTerminalMenu(containerId, inventory, this.networkId, this.terminalSlot);
	}

	@Override
	public WirelessTerminalOpenData getScreenOpeningData(ServerPlayer player) {
		return new WirelessTerminalOpenData(this.networkId, this.terminalSlot);
	}
}
