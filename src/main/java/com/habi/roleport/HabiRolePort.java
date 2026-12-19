package com.habi.roleport;

import com.habi.roleport.modifier.PortModifiers;
import com.habi.roleport.net.PortPackets;
import com.habi.roleport.sound.PortSounds;
import net.fabricmc.api.ModInitializer;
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
        PortModifiers.init();
        LOGGER.info("[habi_role_port] initialized (custom roles + modifiers only)");
    }
}
