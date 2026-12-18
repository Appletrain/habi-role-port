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

/** 暗卫 — 熄灯免疫黑暗/失明，获得夜视与击退木锄。白板：无商店。 */
public final class ShadowGuardRole {
    public static final ResourceLocation ID = HabiRolePort.id("shadow_guard");
    public static SRERole INSTANCE;

    private ShadowGuardRole() {}

    public static void register(RoleExtensionRegistrar registrar) {
        INSTANCE = PortRoles.add(registrar, new NormalRole(
                        ID,
                        new Color(47, 79, 79).getRGB(),
                        true,
                        false,
                        SRERole.MoodType.REAL,
                        TMMRoles.CIVILIAN.getMaxSprintTime(),
                        false) {
                    @Override
                    public List<ShopEntry> getShopEntries() {
                        return List.of(); // 设计：无法购买商店物品
                    }
                }
                .setComponentKey(PortComponents.SHADOW_GUARD)
                .setCanSeeCoin(true)
                .setDefaultMax(1));
    }
}
