package com.dekubs.dekubsstorage.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

public record EndpointLocation(Identifier dimension, BlockPos pos) {
	public static final Codec<EndpointLocation> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		Identifier.CODEC.fieldOf("dimension").forGetter(EndpointLocation::dimension),
		BlockPos.CODEC.fieldOf("position").forGetter(EndpointLocation::pos)
	).apply(instance, EndpointLocation::new));

	public EndpointLocation {
		Objects.requireNonNull(dimension, "Dimension must not be null");
		Objects.requireNonNull(pos, "Position must not be null");
		pos = pos.immutable();
	}
}
