package com.dekubs.dekubsstorage.network;

final class ManagerRefreshScheduler {
	private long lastFlushTick;
	private boolean hasFlushed;
	private boolean pending;

	void markChanged() {
		this.pending = true;
	}

	boolean shouldFlush(long tick, long interval) {
		if (!this.pending) {
			return false;
		}
		if (this.hasFlushed && tick >= this.lastFlushTick && tick - this.lastFlushTick < interval) {
			return false;
		}
		this.pending = false;
		this.lastFlushTick = tick;
		this.hasFlushed = true;
		return true;
	}

	void recordBroadcast(long tick) {
		this.pending = false;
		this.lastFlushTick = tick;
		this.hasFlushed = true;
	}
}
