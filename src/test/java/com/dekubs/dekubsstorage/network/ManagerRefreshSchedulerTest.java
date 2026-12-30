package com.dekubs.dekubsstorage.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ManagerRefreshSchedulerTest {
	@Test
	void throttlesChangedTicksAndFlushesOneFinalPendingUpdate() {
		ManagerRefreshScheduler scheduler = new ManagerRefreshScheduler();
		int flushes = 0;
		for (long tick = 0; tick < 100; tick++) {
			scheduler.markChanged();
			if (scheduler.shouldFlush(tick, 5)) {
				flushes++;
			}
		}
		assertEquals(20, flushes);
		assertTrue(scheduler.shouldFlush(100, 5));
		flushes++;
		assertEquals(21, flushes);
		assertFalse(scheduler.shouldFlush(101, 5));
		assertFalse(scheduler.shouldFlush(200, 5));
	}

	@Test
	void directBroadcastClearsPendingAndResetsInterval() {
		ManagerRefreshScheduler scheduler = new ManagerRefreshScheduler();
		scheduler.markChanged();
		assertTrue(scheduler.shouldFlush(5, 5));
		assertFalse(scheduler.shouldFlush(6, 5));

		scheduler.markChanged();
		scheduler.recordBroadcast(7);
		assertFalse(scheduler.shouldFlush(11, 5));
		scheduler.markChanged();
		assertFalse(scheduler.shouldFlush(11, 5));
		assertTrue(scheduler.shouldFlush(12, 5));

		scheduler.markChanged();
		scheduler.recordBroadcast(20);
		assertFalse(scheduler.shouldFlush(25, 5));
		assertFalse(scheduler.shouldFlush(30, 5));
	}

	@Test
	void intervalOneFlushesEveryPendingTick() {
		ManagerRefreshScheduler scheduler = new ManagerRefreshScheduler();
		int flushes = 0;
		for (long tick = 0; tick < 10; tick++) {
			scheduler.markChanged();
			if (scheduler.shouldFlush(tick, 1)) {
				flushes++;
			}
		}
		assertEquals(10, flushes);
		assertFalse(scheduler.shouldFlush(10, 1));
	}
}
