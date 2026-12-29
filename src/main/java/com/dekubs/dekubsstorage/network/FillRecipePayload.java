package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

public record FillRecipePayload(
	@Nullable UUID networkId,
	Identifier recipeId,
	boolean maxCraft
) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<FillRecipePayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("fill_recipe")
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, FillRecipePayload> STREAM_CODEC = StreamCodec.of(
		(buffer, value) -> {
			PayloadCodecs.OPTIONAL_UUID.encode(buffer, Optional.ofNullable(value.networkId()));
			Identifier.STREAM_CODEC.encode(buffer, value.recipeId());
			ByteBufCodecs.BOOL.encode(buffer, value.maxCraft());
		},
		buffer -> new FillRecipePayload(
			PayloadCodecs.OPTIONAL_UUID.decode(buffer).orElse(null),
			Identifier.STREAM_CODEC.decode(buffer),
			ByteBufCodecs.BOOL.decode(buffer)
		)
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
