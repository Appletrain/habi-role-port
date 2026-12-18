package com.habi.roleport.role.catalog;

import com.habi.roleport.role.PortRoles;
import com.habitrain.core.api.role.v2.RoleExtensionRegistrar;
import com.habi.roleport.HabiRolePort;
import com.habi.roleport.role.component.PortComponents;
import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import net.minecraft.resources.ResourceLocation;

import java.awt.Color;

/** 德古拉 — 中立，初拥转血仆。 */
public final class VampireRole {
    public static final ResourceLocation ID = HabiRolePort.id("vampire");
    public static SRERole INSTANCE;

    private VampireRole() {}

    public static void register(RoleExtensionRegistrar registrar) {
        INSTANCE = PortRoles.add(registrar, new NormalRole(
                        ID,
                        new Color(139, 0, 0).getRGB(),
                        false,
                        false,
                        SRERole.MoodType.FAKE,
                        Integer.MAX_VALUE,
                        true)
                .setComponentKey(PortComponents.VAMPIRE)
                .setCanSeeCoin(true)
                .setCanPickUpRevolver(false)
                .setNeutrals(true)
                .setCanUseInstinct(false)
                .setDefaultMax(1)
                .setDefaultEnableNeededPlayerCount(15));
    }
}
