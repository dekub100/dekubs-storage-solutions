package com.dekubs.dekubsstorage;

import com.mojang.serialization.Lifecycle;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

public final class TestBuffers {
	private static RegistryAccess registries;
	private static Holder<Enchantment> testEnchantment;

	private TestBuffers() {
	}

	private static synchronized void initialize() {
		if (registries != null) {
			return;
		}
		MappedRegistry<Enchantment> enchantmentRegistry = new MappedRegistry<>(Registries.ENCHANTMENT, Lifecycle.stable());
		Enchantment dummy = new Enchantment(
			Component.literal("Test Enchantment"),
			Enchantment.definition(
				HolderSet.empty(),
				1,
				1,
				Enchantment.constantCost(1),
				Enchantment.constantCost(1),
				1
			),
			HolderSet.empty(),
			DataComponentMap.EMPTY
		);
		ResourceKey<Enchantment> key = ResourceKey.create(
			Registries.ENCHANTMENT,
			Identifier.fromNamespaceAndPath("dekubs_storage_test", "test_enchantment")
		);
		testEnchantment = Registry.registerForHolder(enchantmentRegistry, key, dummy);
		enchantmentRegistry.freeze();
		registries = new RegistryAccess.ImmutableRegistryAccess(
			List.of(BuiltInRegistries.ITEM, BuiltInRegistries.DATA_COMPONENT_TYPE, enchantmentRegistry)
		);
	}

	public static RegistryAccess registryAccess() {
		initialize();
		return registries;
	}

	public static synchronized Holder<Enchantment> testEnchantment() {
		initialize();
		return testEnchantment;
	}

	public static RegistryFriendlyByteBuf wrap(ByteBuf buffer) {
		return new RegistryFriendlyByteBuf(buffer, registryAccess());
	}

	public static <T> byte[] encode(StreamCodec<RegistryFriendlyByteBuf, T> codec, T value) {
		ByteBuf raw = Unpooled.buffer();
		try {
			RegistryFriendlyByteBuf buffer = wrap(raw);
			codec.encode(buffer, value);
			byte[] bytes = new byte[raw.readableBytes()];
			raw.getBytes(raw.readerIndex(), bytes);
			return bytes;
		} finally {
			raw.release();
		}
	}

	public static <T> T decode(StreamCodec<RegistryFriendlyByteBuf, T> codec, byte[] bytes) {
		ByteBuf raw = Unpooled.wrappedBuffer(bytes);
		try {
			RegistryFriendlyByteBuf buffer = wrap(raw);
			return codec.decode(buffer);
		} finally {
			raw.release();
		}
	}

	public static <T> T roundTrip(StreamCodec<RegistryFriendlyByteBuf, T> codec, T value) {
		return decode(codec, encode(codec, value));
	}

	public static ItemStack enchantedStack(Item item) {
		ItemStack stack = new ItemStack(item);
		ItemEnchantments.Mutable mutable = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
		mutable.set(testEnchantment(), 3);
		stack.set(DataComponents.ENCHANTMENTS, mutable.toImmutable());
		return stack;
	}
}
