package com.dekubs.dekubsstorage.advancement;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dekubs.dekubsstorage.DekubsStorage;
import com.dekubs.dekubsstorage.TestSetup;
import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ModCriteriaTest {
	@BeforeAll
	static void beforeAll() {
		TestSetup.bootstrap();
	}

	@Test
	void customCriteriaAreRegisteredUnderModNamespace() {
		List<ModActionTrigger> triggers = List.of(
			ModCriteria.NETWORK_CONNECT,
			ModCriteria.NETWORK_SHARE,
			ModCriteria.NETWORK_CRAFT,
			ModCriteria.TERMINAL_BIND,
			ModCriteria.TERMINAL_USE,
			ModCriteria.ACCESS_POINT_BIND,
			ModCriteria.DISK_INSTALL
		);
		List<String> paths = List.of(
			"network_connect",
			"network_share",
			"network_craft",
			"terminal_bind",
			"terminal_use",
			"access_point_bind",
			"disk_install"
		);
		for (int index = 0; index < triggers.size(); index++) {
			ModActionTrigger expected = triggers.get(index);
			boolean found = BuiltInRegistries.TRIGGER_TYPES.get(DekubsStorage.id(paths.get(index)))
				.map(reference -> reference.value() == expected)
				.orElse(false);
			assertTrue(found, "Trigger " + paths.get(index) + " should be registered");
		}
	}

	@Test
	void emptyConditionsDecodeToNoPlayerPredicate() {
		for (ModActionTrigger trigger : List.of(
			ModCriteria.NETWORK_CONNECT,
			ModCriteria.NETWORK_SHARE,
			ModCriteria.NETWORK_CRAFT,
			ModCriteria.TERMINAL_BIND,
			ModCriteria.TERMINAL_USE,
			ModCriteria.ACCESS_POINT_BIND,
			ModCriteria.DISK_INSTALL
		)) {
			DataResult<ModActionTrigger.Conditions> decoded = trigger.codec().parse(JsonOps.INSTANCE, new JsonObject());
			assertTrue(decoded.result().isPresent(), "Empty conditions should decode");
			assertTrue(decoded.result().get().player().isEmpty());
		}
	}
}
