package com.dekubs.dekubsstorage.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;

public record AccessPointRecord(EndpointLocation location, UUID boundNetwork) {
	public static final Codec<AccessPointRecord> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		EndpointLocation.CODEC.fieldOf("location").forGetter(AccessPointRecord::location),
		UUIDUtil.CODEC.fieldOf("bound_network").forGetter(AccessPointRecord::boundNetwork)
	).apply(instance, AccessPointRecord::new));

	public AccessPointRecord {
		Objects.requireNonNull(location, "Location must not be null");
		Objects.requireNonNull(boundNetwork, "Bound network must not be null");
	}
}
