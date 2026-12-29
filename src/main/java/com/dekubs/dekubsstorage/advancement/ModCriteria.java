package com.dekubs.dekubsstorage.advancement;

import com.dekubs.dekubsstorage.DekubsStorage;
import net.minecraft.advancements.triggers.CriterionTrigger;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

public final class ModCriteria {
	public static final ModActionTrigger NETWORK_CONNECT = register("network_connect");
	public static final ModActionTrigger NETWORK_SHARE = register("network_share");
	public static final ModActionTrigger NETWORK_CRAFT = register("network_craft");
	public static final ModActionTrigger TERMINAL_BIND = register("terminal_bind");
	public static final ModActionTrigger TERMINAL_USE = register("terminal_use");
	public static final ModActionTrigger ACCESS_POINT_BIND = register("access_point_bind");
	public static final ModActionTrigger DISK_INSTALL = register("disk_install");

	private ModCriteria() {
	}

	private static ModActionTrigger register(String name) {
		return register(name, new ModActionTrigger());
	}

	private static <T extends CriterionTrigger<?>> T register(String name, T trigger) {
		return Registry.register(BuiltInRegistries.TRIGGER_TYPES, DekubsStorage.id(name), trigger);
	}

	public static void init() {
	}
}
