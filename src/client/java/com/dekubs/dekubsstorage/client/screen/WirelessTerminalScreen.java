package com.dekubs.dekubsstorage.client.screen;

import com.dekubs.dekubsstorage.menu.WirelessTerminalMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.anti_ad.mc.ipn.api.IPNIgnore;

@IPNIgnore
public class WirelessTerminalScreen extends AbstractStorageScreen<WirelessTerminalMenu> {
	public WirelessTerminalScreen(WirelessTerminalMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
	}

	@Override
	protected int pickerSlot() {
		return this.menu.openTerminalSlot();
	}
}
