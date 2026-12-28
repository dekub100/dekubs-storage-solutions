package com.dekubs.dekubsstorage.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.item.ItemStack;

public record InstalledDisk(int slot, ItemStack disk) {
	public static final Codec<InstalledDisk> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		Codec.intRange(0, Integer.MAX_VALUE).fieldOf("slot").forGetter(InstalledDisk::slot),
		ItemStack.CODEC.fieldOf("disk").forGetter(InstalledDisk::disk)
	).apply(instance, InstalledDisk::new));
}
