package com.habi.roleport.role.catalog;

import com.habi.roleport.role.PortRoles;
import com.habitrain.core.api.role.v2.RoleExtensionRegistrar;
import com.habi.roleport.HabiRolePort;
import com.habi.roleport.role.component.PortComponents;
import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.resources.ResourceLocation;

import java.awt.Color;
import java.util.List;

/** 静语者 — 杀手，标记+沉默。 */
public final class SilencerRole {
    public static final ResourceLocation ID = HabiRolePort.id("port_silencer");
    public static SRERole INSTANCE;

    private SilencerRole() {}

    public static void register(RoleExtensionRegistrar registrar) {
        INSTANCE = PortRoles.add(registrar, new NormalRole(
                ID,
                new Color(75, 0, 130).getRGB(),
                false,
                true,
                SRERole.MoodType.FAKE,
                -1,
                true) {
            @Override
            public List<ShopEntry> getShopEntries() {
                return TMMRoles.KILLER.getShopEntries();
            }
        }.setComponentKey(PortComponents.SILENCER)
                .setCanPickUpRevolver(false)
                .setCanSeeCoin(true)
                .setCanSeeTime(true)
                .setDefaultMax(1));
    }
}
