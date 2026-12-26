package com.dekubs.dekubsstorage;

import com.mojang.serialization.Lifecycle;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderOwner;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.TagKey;

public final class TestSetup {
	private static final List<ResourceKey<? extends Registry<?>>> DYNAMIC_REGISTRIES = List.of(
		Registries.DAMAGE_TYPE,
		Registries.JUKEBOX_SONG,
		Registries.DECORATED_POT_PATTERN,
		Registries.TRIM_MATERIAL,
		Registries.BLOCK_TRANSFORMER,
		Registries.CHICKEN_VARIANT,
		Registries.BANNER_PATTERN,
		Registries.INSTRUMENT
	);

	private static boolean initialized;

	private TestSetup() {
	}

	public static synchronized void bootstrap() {
		if (initialized) {
			return;
		}
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		DekubsStorage.initializeContent();
		HolderLookup.Provider registries = testRegistries();
		for (DataComponentInitializers.PendingComponents<?> pending : BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(registries)) {
			pending.apply();
		}
		initialized = true;
	}

	private static HolderLookup.Provider testRegistries() {
		RegistryAccess.Frozen builtIn = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
		return new HolderLookup.Provider() {
			@Override
			public Stream<ResourceKey<? extends Registry<?>>> listRegistryKeys() {
				return Stream.concat(builtIn.listRegistryKeys(), DYNAMIC_REGISTRIES.stream());
			}

			@Override
			public <T> Optional<? extends HolderLookup.RegistryLookup<T>> lookup(ResourceKey<? extends Registry<? extends T>> key) {
				Optional<? extends Registry<T>> base = builtIn.lookup(key);
				if (base.isPresent()) {
					return base.map(registry -> tagFillingLookup(registry));
				}
				if (!DYNAMIC_REGISTRIES.contains(key)) {
					return Optional.empty();
				}
				return Optional.of(dynamicLookup(key));
			}
		};
	}

	private static <T> HolderLookup.RegistryLookup<T> dynamicLookup(ResourceKey<? extends Registry<? extends T>> registryKey) {
		HolderOwner<T> owner = new HolderOwner<T>() {
		};
		return new HolderLookup.RegistryLookup<T>() {
			@Override
			public ResourceKey<? extends Registry<? extends T>> key() {
				return registryKey;
			}

			@Override
			public Lifecycle registryLifecycle() {
				return Lifecycle.stable();
			}

			@Override
			public Optional<Holder.Reference<T>> get(ResourceKey<T> id) {
				return Optional.of(Holder.Reference.createStandAlone(owner, id));
			}

			@Override
			public Optional<HolderSet.Named<T>> get(TagKey<T> id) {
				return Optional.of(HolderSet.emptyNamed(owner, id));
			}

			@Override
			public Stream<Holder.Reference<T>> listElements() {
				return Stream.empty();
			}

			@Override
			public Stream<HolderSet.Named<T>> listTags() {
				return Stream.empty();
			}
		};
	}

	private static <T> HolderLookup.RegistryLookup<T> tagFillingLookup(Registry<T> parent) {
		return new HolderLookup.RegistryLookup.Delegate<T>() {
			@Override
			public HolderLookup.RegistryLookup<T> parent() {
				return parent;
			}

			@Override
			public Optional<HolderSet.Named<T>> get(TagKey<T> id) {
				return Optional.of(parent.get(id).orElseGet(() -> HolderSet.emptyNamed(parent, id)));
			}
		};
	}
}
