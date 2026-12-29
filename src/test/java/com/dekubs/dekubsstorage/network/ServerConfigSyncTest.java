package com.dekubs.dekubsstorage.network;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ServerConfigSyncTest {
	@Test
	void hostOrLevelTwoCanEditServerConfig() {
		assertTrue(ServerConfigSync.canEditServerConfig(true, false));
		assertTrue(ServerConfigSync.canEditServerConfig(true, true));
		assertTrue(ServerConfigSync.canEditServerConfig(false, true));
		assertFalse(ServerConfigSync.canEditServerConfig(false, false));
	}
}
