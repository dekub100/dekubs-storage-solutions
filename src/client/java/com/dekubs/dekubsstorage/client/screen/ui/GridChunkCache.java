package com.dekubs.dekubsstorage.client.screen.ui;

import com.dekubs.dekubsstorage.network.StorageHubLimits;
import com.dekubs.dekubsstorage.network.StorageHubStatePayload;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;

public final class GridChunkCache {
	private static final int MAX_CHUNKS = 6;
	private final Map<Integer, List<StorageHubStatePayload.GridEntry>> chunks = new HashMap<>();
	private final Set<Integer> stale = new HashSet<>();

	public void reset() {
		this.chunks.clear();
		this.stale.clear();
	}

	public boolean hasChunk(int startIndex) {
		return this.chunks.containsKey(startIndex);
	}

	public boolean isStale(int startIndex) {
		return this.stale.contains(startIndex);
	}

	public void markAllStale() {
		this.stale.addAll(this.chunks.keySet());
	}

	public void put(int startIndex, @Nullable List<StorageHubStatePayload.GridEntry> entries) {
		this.chunks.put(startIndex, entries == null ? List.of() : List.copyOf(entries));
		this.stale.remove(startIndex);
	}

	public StorageHubStatePayload.@Nullable GridEntry entryAt(int absoluteIndex) {
		if (absoluteIndex < 0) {
			return null;
		}
		int start = chunkStart(absoluteIndex);
		List<StorageHubStatePayload.GridEntry> entries = this.chunks.get(start);
		if (entries == null) {
			return null;
		}
		int offset = absoluteIndex - start;
		return offset >= 0 && offset < entries.size() ? entries.get(offset) : null;
	}

	public void prune(int centerIndex) {
		if (this.chunks.size() <= MAX_CHUNKS) {
			return;
		}
		int centerStart = chunkStart(Math.max(0, centerIndex));
		List<Integer> starts = new ArrayList<>(this.chunks.keySet());
		starts.sort(Comparator.comparingInt(start -> Math.abs(start - centerStart)));
		for (int index = MAX_CHUNKS; index < starts.size(); index++) {
			int removed = starts.get(index);
			this.chunks.remove(removed);
			this.stale.remove(removed);
		}
	}

	public int chunkCount() {
		return this.chunks.size();
	}

	public static int chunkStart(int absoluteIndex) {
		int size = StorageHubLimits.GRID_CHUNK_SIZE;
		return Math.max(0, absoluteIndex) / size * size;
	}
}
