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

/** 饕餮 — 中立吞噬者。 */
public final class TaotieRole {
    public static final ResourceLocation ID = HabiRolePort.id("taotie");
    public static SRERole INSTANCE;

    private TaotieRole() {}

    public static void register(RoleExtensionRegistrar registrar) {
        INSTANCE = PortRoles.add(registrar, new NormalRole(
                        ID,
                        new Color(139, 69, 19).getRGB(),
                        false,
                        false,
                        SRERole.MoodType.FAKE,
                        Integer.MAX_VALUE,
                        true) {
                    @Override
                    public List<ShopEntry> getShopEntries() {
                        return PortShops.taotie();
                    }
                }
                .setComponentKey(PortComponents.TAOTIE)
                .setCanSeeCoin(true)
                .setNeutrals(true)
                .setCanUseInstinct(false)
                .setCanHavePassiveIncome(true)
                .setDefaultMax(1));
    }
}