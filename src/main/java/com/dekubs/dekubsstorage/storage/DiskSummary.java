package com.dekubs.dekubsstorage.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipProvider;

public record DiskSummary(int capacity, int stored, int types) implements TooltipProvider {
	public static final Codec<DiskSummary> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		Codec.intRange(0, Integer.MAX_VALUE).fieldOf("capacity").forGetter(DiskSummary::capacity),
		Codec.intRange(0, Integer.MAX_VALUE).fieldOf("stored").forGetter(DiskSummary::stored),
		Codec.intRange(0, Integer.MAX_VALUE).fieldOf("types").forGetter(DiskSummary::types)
	).apply(instance, DiskSummary::new));

	public static final StreamCodec<ByteBuf, DiskSummary> STREAM_CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, DiskSummary::capacity,
		ByteBufCodecs.VAR_INT, DiskSummary::stored,
		ByteBufCodecs.VAR_INT, DiskSummary::types,
		DiskSummary::new
	);

	public DiskSummary {
		capacity = Math.max(0, capacity);
		stored = Math.max(0, stored);
		types = Math.max(0, types);
	}

	@Override
	public void addToTooltip(
		Item.TooltipContext context,
		Consumer<Component> consumer,
		TooltipFlag flag,
		DataComponentGetter components
	) {
		consumer.accept(Component.translatable("tooltip.dekubs_storage.disk.capacity", format(this.capacity))
			.withStyle(ChatFormatting.GRAY));
		consumer.accept(Component.translatable("tooltip.dekubs_storage.disk.stored", format(this.stored))
			.withStyle(ChatFormatting.GRAY));
		consumer.accept(Component.translatable("tooltip.dekubs_storage.disk.types", format(this.types))
			.withStyle(ChatFormatting.GRAY));
	}

	private static String format(int value) {
		return String.format(Locale.ROOT, "%,d", value);
	}
}
