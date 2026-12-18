package com.habi.roleport.role.catalog;

import com.habi.roleport.role.PortRoles;
import com.habitrain.core.api.role.v2.RoleExtensionRegistrar;
import com.habi.roleport.HabiRolePort;
import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.role.shop.PortShops;
import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.resources.ResourceLocation;

import java.awt.Color;
import java.util.List;

/** 梦者 — 独立中立：随机护盾 + 同阵营转职。 */
public final class DreamerRole {
    public static final ResourceLocation ID = HabiRolePort.id("dreamer");
    public static SRERole INSTANCE;

    private DreamerRole() {}

    public static void register(RoleExtensionRegistrar registrar) {
        INSTANCE = PortRoles.add(registrar, new NormalRole(
                        ID,
                        new Color(173, 216, 230).getRGB(),
                        false,
                        false,
                        SRERole.MoodType.FAKE,
                        TMMRoles.CIVILIAN.getMaxSprintTime(),
                        true) {
                    @Override
                    public List<ShopEntry> getShopEntries() {
                        return PortShops.dreamer();
                    }
                }
                .setComponentKey(PortComponents.DREAMER)
                .setNeutrals(true)
                .setCanSeeCoin(true)
                .setOccupiedRoleCount(1)
                .setDefaultMax(1));
    }
}
