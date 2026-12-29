package com.dekubs.dekubsstorage.network;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dekubs.dekubsstorage.TestBuffers;
import com.dekubs.dekubsstorage.TestSetup;
import com.dekubs.dekubsstorage.registry.ModComponents;
import com.dekubs.dekubsstorage.storage.DiskSummary;
import com.dekubs.dekubsstorage.storage.DiskTiers;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.WrittenBookContent;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PayloadSizeTest {
	private static final int CLIENTBOUND_PAYLOAD_LIMIT = 1_048_576;

	@BeforeAll
	static void beforeAll() {
		TestSetup.bootstrap();
	}

	private static StorageHubStatePayload stateWith(List<StorageHubStatePayload.GridEntry> entries) {
		List<StorageHubStatePayload.DiskBayEntry> disks = new ArrayList<>();
		for (int i = 0; i < StorageHubLimits.DISK_BAY_PAGE_SIZE; i++) {
			ItemStack disk = new ItemStack(DiskTiers.byId("disk_tier_4").item());
			disk.set(ModComponents.DISK_ID, new UUID(1L, i + 1L));
			disk.set(ModComponents.DISK_SUMMARY, new DiskSummary(100_000, 99_999));
			disks.add(new StorageHubStatePayload.DiskBayEntry(i, disk.get(ModComponents.DISK_ID), disk, 99_999, 100_000));
		}
		return new StorageHubStatePayload(
			UUID.randomUUID(),
			UUID.randomUUID(),
			null,
			false,
			42,
			"some query",
			StorageSort.COUNT_DESC,
			1,
			2,
			6,
			1_000,
			99_999L,
			1_000_000L,
			false,
			true,
			true,
			entries,
			disks
		);
	}

	private static List<StorageHubStatePayload.GridEntry> plainEntries() {
		List<StorageHubStatePayload.GridEntry> entries = new ArrayList<>();
		for (int i = 0; i < StorageHubLimits.GRID_PAGE_SIZE; i++) {
			entries.add(new StorageHubStatePayload.GridEntry(new ItemStack(Items.STONE), 1_000_000L + i));
		}
		return entries;
	}

	private static List<StorageHubStatePayload.GridEntry> shulkerEntries() {
		ItemStack blade = TestBuffers.enchantedStack(Items.DIAMOND_SWORD);
		blade.set(DataComponents.CUSTOM_NAME, Component.literal("Enchanted Blade"));
		List<ItemStack> contents = new ArrayList<>();
		for (int slot = 0; slot < 27; slot++) {
			contents.add(blade.copy());
		}
		ItemStack shulker = new ItemStack(Items.SHULKER_BOX);
		shulker.set(DataComponents.CUSTOM_NAME, Component.literal("Full Shulker Box"));
		shulker.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(contents));
		List<StorageHubStatePayload.GridEntry> entries = new ArrayList<>();
		for (int i = 0; i < StorageHubLimits.GRID_PAGE_SIZE; i++) {
			ItemStack key = shulker.copy();
			key.set(DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(List.of(Component.literal("Variant " + i))));
			entries.add(new StorageHubStatePayload.GridEntry(key, 64L + i));
		}
		return entries;
	}

	private static List<StorageHubStatePayload.GridEntry> bookEntries(int pages, int pageLength) {
		List<Filterable<Component>> writtenPages = new ArrayList<>();
		for (int page = 0; page < pages; page++) {
			writtenPages.add(Filterable.passThrough(Component.literal("a".repeat(pageLength))));
		}
		WrittenBookContent content = new WrittenBookContent(
			Filterable.passThrough("Field Notes"),
			"dekub",
			0,
			writtenPages,
			true
		);
		List<StorageHubStatePayload.GridEntry> entries = new ArrayList<>();
		for (int i = 0; i < StorageHubLimits.GRID_PAGE_SIZE; i++) {
			ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
			book.set(DataComponents.WRITTEN_BOOK_CONTENT, content);
			book.set(DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(List.of(Component.literal("Volume " + i))));
			entries.add(new StorageHubStatePayload.GridEntry(book, 1L));
		}
		return entries;
	}

	private static int encodedSize(StorageHubStatePayload payload) {
		return TestBuffers.encode(StorageHubStatePayload.STREAM_CODEC, payload).length;
	}

	@Test
	void representativeWorstCasePagesFitUnderClientboundLimit() {
		int plain = encodedSize(stateWith(plainEntries()));
		int shulkers = encodedSize(stateWith(shulkerEntries()));
		int writtenBooks = encodedSize(stateWith(bookEntries(16, 500)));
		System.out.printf("payload-size: plain=%d shulkers=%d writtenBooks(16x500)=%d entries=%d limit=%d%n",
			plain, shulkers, writtenBooks, StorageHubLimits.GRID_PAGE_SIZE, CLIENTBOUND_PAYLOAD_LIMIT);
		assertTrue(plain < CLIENTBOUND_PAYLOAD_LIMIT);
		assertTrue(shulkers < CLIENTBOUND_PAYLOAD_LIMIT);
		assertTrue(writtenBooks < CLIENTBOUND_PAYLOAD_LIMIT);
	}

	@Test
	void extremeBooksExceedClientboundLimitAndAreReported() {
		int heavyBooks = encodedSize(stateWith(bookEntries(100, 1_000)));
		System.out.printf("payload-size: writtenBooks(100x1000)=%d entries=%d limit=%d%n",
			heavyBooks, StorageHubLimits.GRID_PAGE_SIZE, CLIENTBOUND_PAYLOAD_LIMIT);
		assertTrue(heavyBooks > CLIENTBOUND_PAYLOAD_LIMIT);
	}
}
