package com.dekubs.dekubsstorage.client.screen.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dekubs.dekubsstorage.TestSetup;
import com.dekubs.dekubsstorage.network.StorageHubLimits;
import com.dekubs.dekubsstorage.network.StorageHubStatePayload;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class GridScrollModelTest {
	private static final int TRACK_HEIGHT = 144;

	@BeforeAll
	static void beforeAll() {
		TestSetup.bootstrap();
	}

	@Test
	void scrollRangeIsRowQuantizedAndClamped() {
		GridScrollModel model = new GridScrollModel();
		assertEquals(0, model.maxTopRow());
		assertFalse(model.scrollable());
		model.setTotalEntries(StorageHubLimits.GRID_ROWS * StorageHubLimits.GRID_COLUMNS, true);
		assertEquals(0, model.maxTopRow());
		assertFalse(model.scrollable());
		model.setTotalEntries(StorageHubLimits.GRID_ROWS * StorageHubLimits.GRID_COLUMNS + 1, true);
		assertEquals(1, model.maxTopRow());
		assertTrue(model.scrollable());
		model.setTotalEntries(StorageHubLimits.GRID_COLUMNS * 20, true);
		assertEquals(12, model.maxTopRow());
		assertTrue(model.setTopRow(99));
		assertEquals(12, model.topRow());
		assertFalse(model.setTopRow(12));
		assertTrue(model.scrollByRows(-3));
		assertEquals(9, model.topRow());
		model.setTopRow(5);
		model.setTotalEntries(StorageHubLimits.GRID_COLUMNS * 9, true);
		assertEquals(1, model.topRow());
		model.setTotalEntries(0, true);
		assertEquals(0, model.topRow());
		assertFalse(model.scrollable());
	}

	@Test
	void thumbMappingMatchesTrackAndClamps() {
		GridScrollModel model = new GridScrollModel();
		model.setTotalEntries(StorageHubLimits.GRID_COLUMNS * 20, true);
		model.setTopRow(0);
		assertEquals(0, model.thumbOffset(TRACK_HEIGHT));
		model.setTopRow(model.maxTopRow());
		assertEquals(TRACK_HEIGHT - UiTheme.SCROLLBAR_THUMB_HEIGHT, model.thumbOffset(TRACK_HEIGHT));
		model.setTopRow(6);
		int offset = model.thumbOffset(TRACK_HEIGHT);
		assertEquals(6, model.topRowForThumbOffset(offset, TRACK_HEIGHT));
		assertEquals(0, model.topRowForThumbOffset(-50, TRACK_HEIGHT));
		assertEquals(model.maxTopRow(), model.topRowForThumbOffset(TRACK_HEIGHT + 50, TRACK_HEIGHT));
		assertEquals(0, model.topRowForTrackClick(0, 0, TRACK_HEIGHT));
		assertEquals(model.maxTopRow(), model.topRowForTrackClick(TRACK_HEIGHT, 0, TRACK_HEIGHT));
		model.setTotalEntries(10, true);
		assertEquals(0, model.thumbOffset(TRACK_HEIGHT));
		assertEquals(0, model.topRowForTrackClick(TRACK_HEIGHT, 0, TRACK_HEIGHT));
	}

	@Test
	void chunkCacheResolvesAbsoluteIndicesAndPrunesNearestChunks() {
		assertEquals(0, GridChunkCache.chunkStart(0));
		assertEquals(0, GridChunkCache.chunkStart(StorageHubLimits.GRID_CHUNK_SIZE - 1));
		assertEquals(StorageHubLimits.GRID_CHUNK_SIZE, GridChunkCache.chunkStart(StorageHubLimits.GRID_CHUNK_SIZE));
		assertEquals(StorageHubLimits.GRID_CHUNK_SIZE * 2, GridChunkCache.chunkStart(StorageHubLimits.GRID_CHUNK_SIZE * 2 + 5));
		GridChunkCache cache = new GridChunkCache();
		List<StorageHubStatePayload.GridEntry> entries = new ArrayList<>();
		for (int index = 0; index < StorageHubLimits.GRID_CHUNK_SIZE; index++) {
			entries.add(new StorageHubStatePayload.GridEntry(new ItemStack(Items.STONE), index + 1L));
		}
		cache.put(0, entries);
		assertTrue(cache.hasChunk(0));
		assertEquals(1L, cache.entryAt(0).count());
		assertEquals(StorageHubLimits.GRID_CHUNK_SIZE, cache.entryAt(StorageHubLimits.GRID_CHUNK_SIZE - 1).count());
		assertEquals(null, cache.entryAt(StorageHubLimits.GRID_CHUNK_SIZE));
		cache.put(StorageHubLimits.GRID_CHUNK_SIZE, List.of(new StorageHubStatePayload.GridEntry(new ItemStack(Items.DIRT), 7L)));
		assertEquals(7L, cache.entryAt(StorageHubLimits.GRID_CHUNK_SIZE).count());
		cache.markAllStale();
		assertTrue(cache.isStale(0));
		assertTrue(cache.isStale(StorageHubLimits.GRID_CHUNK_SIZE));
		assertEquals(1L, cache.entryAt(0).count());
		assertEquals(7L, cache.entryAt(StorageHubLimits.GRID_CHUNK_SIZE).count());
		cache.put(0, entries);
		assertFalse(cache.isStale(0));
		assertTrue(cache.isStale(StorageHubLimits.GRID_CHUNK_SIZE));
		for (int chunk = 2; chunk < 8; chunk++) {
			cache.put(chunk * StorageHubLimits.GRID_CHUNK_SIZE, List.of());
		}
		assertTrue(cache.chunkCount() > 6);
		cache.prune(5 * StorageHubLimits.GRID_CHUNK_SIZE);
		assertEquals(6, cache.chunkCount());
		assertTrue(cache.hasChunk(5 * StorageHubLimits.GRID_CHUNK_SIZE));
		assertFalse(cache.hasChunk(0));
		cache.reset();
		assertEquals(0, cache.chunkCount());
	}
}
