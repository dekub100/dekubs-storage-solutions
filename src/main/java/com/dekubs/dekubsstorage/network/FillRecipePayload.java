package com.dekubs.dekubsstorage.network;

import com.dekubs.dekubsstorage.DekubsStorage;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record FillRecipePayload(UUID networkId, Identifier recipeId, boolean maxCraft) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<FillRecipePayload> TYPE = new CustomPacketPayload.Type<>(
		DekubsStorage.id("fill_recipe")
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, FillRecipePayload> STREAM_CODEC = StreamCodec.composite(
		UUIDUtil.STREAM_CODEC,
		FillRecipePayload::networkId,
		Identifier.STREAM_CODEC,
		FillRecipePayload::recipeId,
		ByteBufCodecs.BOOL,
		FillRecipePayload::maxCraft,
		FillRecipePayload::new
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
