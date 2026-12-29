package com.dekubs.dekubsstorage.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.dekubs.dekubsstorage.TestBuffers;
import com.dekubs.dekubsstorage.TestSetup;
import com.dekubs.dekubsstorage.registry.ModBlocks;
import com.dekubs.dekubsstorage.storage.DiskStore;
import java.util.UUID;
import net.minecraft.core.BlockPos;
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
	void saveAndLoadPersistOnlyHubId() {
		StorageHubBlockEntity hub = new StorageHubBlockEntity(BlockPos.ZERO, ModBlocks.STORAGE_HUB.defaultBlockState());
		assertNull(hub.getHubId());
		UUID hubId = hub.ensureHubId();
		assertEquals(hubId, hub.getHubId());

		TagValueOutput output = TagValueOutput.createWithoutContext(ProblemReporter.DISCARDING);
		hub.saveCustomOnly(output);
		CompoundTag tag = output.buildResult();
		assertEquals(1, tag.size());
		assertEquals(hubId, net.minecraft.core.UUIDUtil.CODEC.parse(NbtOps.INSTANCE, tag.get("hub_id")).getOrThrow());
		assertFalse(tag.contains("network_id"));
		assertFalse(tag.contains("owner"));
		assertFalse(tag.contains("installed_disk_slots"));
		assertFalse(tag.contains("installed_disks"));

		CompoundTag legacy = tag.copy();
		legacy.put("network_id", net.minecraft.core.UUIDUtil.CODEC.encodeStart(NbtOps.INSTANCE, UUID.randomUUID()).getOrThrow());
		legacy.put("owner", net.minecraft.core.UUIDUtil.CODEC.encodeStart(NbtOps.INSTANCE, UUID.randomUUID()).getOrThrow());
		legacy.put("installed_disk_slots", new ListTag());
		legacy.put("installed_disks", new ListTag());
		StorageHubBlockEntity loaded = new StorageHubBlockEntity(BlockPos.ZERO, ModBlocks.STORAGE_HUB.defaultBlockState());
		loaded.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, TestBuffers.registryAccess(), legacy));
		assertEquals(hubId, loaded.getHubId());
		assertEquals(hubId, loaded.ensureHubId());

		StorageHubBlockEntity empty = new StorageHubBlockEntity(BlockPos.ZERO, ModBlocks.STORAGE_HUB.defaultBlockState());
		empty.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, TestBuffers.registryAccess(), new CompoundTag()));
		assertNull(empty.getHubId());
		UUID generated = empty.ensureHubId();
		assertNotNull(generated);
		assertEquals(generated, empty.getHubId());
	}

	@Test
	void ensureHubRecordCreatesUnboundRecordLazily() {
		DiskStore store = new DiskStore();
		StorageHubBlockEntity hub = new StorageHubBlockEntity(BlockPos.ZERO, ModBlocks.STORAGE_HUB.defaultBlockState());
		UUID hubId = hub.ensureHubRecord(store);
		assertNotNull(store.getHub(hubId));
		assertNull(store.getHub(hubId).boundNetwork());
		assertEquals(hubId, hub.ensureHubRecord(store));
		assertEquals(1, store.hubCount());
	}
}
