package com.habi.roleport;

import com.habi.roleport.modifier.PortModifiers;
import com.habi.roleport.net.PortPackets;
import com.habi.roleport.role.ForeignRoleCleanup;
import com.habi.roleport.role.PortRoles;
import com.habi.roleport.sound.PortSounds;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class HabiRolePort implements ModInitializer {
    public static final String MOD_ID = "habi_role_port";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        PortSounds.register();
        PortPackets.register();
        PortRoles.init();
        PortModifiers.init();
        com.habi.roleport.role.event.PortInstinctVisibility.register();
        // 其它模组可能在我们之后才 registerRole；进服前再扫一遍 ROLES
        ServerLifecycleEvents.SERVER_STARTING.register(server -> ForeignRoleCleanup.stripFromRegistry());
        LOGGER.info("[habi_role_port] initialized (custom roles + modifiers only)");
    }
}
