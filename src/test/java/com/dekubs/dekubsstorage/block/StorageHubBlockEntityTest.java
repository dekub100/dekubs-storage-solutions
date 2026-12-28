package com.dekubs.dekubsstorage.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.dekubs.dekubsstorage.TestSetup;
import com.dekubs.dekubsstorage.registry.ModBlocks;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class StorageHubBlockEntityTest {
	@BeforeAll
	static void beforeAll() {
		TestSetup.bootstrap();
	}

	@Test
	void saveAndLoadPersistOnlyNetworkId() {
		StorageHubBlockEntity hub = new StorageHubBlockEntity(BlockPos.ZERO, ModBlocks.STORAGE_HUB.defaultBlockState());
		assertNull(hub.getNetworkId());
		UUID networkId = hub.initializeForPlacement();
		assertEquals(networkId, hub.getNetworkId());

		TagValueOutput output = TagValueOutput.createWithoutContext(ProblemReporter.DISCARDING);
		hub.saveCustomOnly(output);
		CompoundTag tag = output.buildResult();
		assertEquals(1, tag.size());
		assertEquals(networkId, UUIDUtil.CODEC.parse(NbtOps.INSTANCE, tag.get("network_id")).getOrThrow());
		assertFalse(tag.contains("owner"));
		assertFalse(tag.contains("installed_disk_slots"));
		assertFalse(tag.contains("installed_disks"));

		CompoundTag legacy = tag.copy();
		legacy.put("owner", UUIDUtil.CODEC.encodeStart(NbtOps.INSTANCE, UUID.randomUUID()).getOrThrow());
		legacy.put("installed_disk_slots", new ListTag());
		legacy.put("installed_disks", new ListTag());
		RegistryAccess.Frozen registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
		StorageHubBlockEntity loaded = new StorageHubBlockEntity(BlockPos.ZERO, ModBlocks.STORAGE_HUB.defaultBlockState());
		loaded.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, registries, legacy));
		assertEquals(networkId, loaded.getNetworkId());
		assertEquals(networkId, loaded.ensureNetworkId());

		StorageHubBlockEntity empty = new StorageHubBlockEntity(BlockPos.ZERO, ModBlocks.STORAGE_HUB.defaultBlockState());
		empty.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, registries, new CompoundTag()));
		assertNull(empty.getNetworkId());
		UUID generated = empty.ensureNetworkId();
		assertNotNull(generated);
		assertEquals(generated, empty.getNetworkId());
	}
}
