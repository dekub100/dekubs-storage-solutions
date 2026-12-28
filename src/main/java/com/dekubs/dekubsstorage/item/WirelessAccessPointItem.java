package com.dekubs.dekubsstorage.item;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;

public class WirelessAccessPointItem extends BlockItem {
	public WirelessAccessPointItem(Block block, Item.Properties properties) {
		super(block, properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		InteractionResult bindResult = NetworkBinding.tryBindOnHub(context);
		if (bindResult != InteractionResult.PASS) {
			return bindResult;
		}
		return super.useOn(context);
	}
}
