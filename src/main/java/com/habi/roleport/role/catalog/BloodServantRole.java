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

/** 血仆 — 绑定德古拉，可替死。 */
public final class BloodServantRole {
    public static final ResourceLocation ID = HabiRolePort.id("blood_servant");
    public static SRERole INSTANCE;

    private BloodServantRole() {}

    public static void register(RoleExtensionRegistrar registrar) {
        INSTANCE = PortRoles.add(registrar, new NormalRole(
                        ID,
                        new Color(100, 0, 0).getRGB(),
                        false,
                        false,
                        SRERole.MoodType.FAKE,
                        Integer.MAX_VALUE,
                        true) {
                    @Override
                    public List<ShopEntry> getShopEntries() {
                        return PortShops.bloodServant();
                    }
                }
                .setComponentKey(PortComponents.BLOOD_SERVANT)
                .setCanSeeCoin(true)
                .setCanPickUpRevolver(false)
                .setNeutrals(true)
                .setCanUseInstinct(true)
                // 仅由德古拉初拥生成，禁止随机池与其他角色随机到
                .setDefaultMax(0)
                .setCanBeRandomedByOtherRoles(false));
    }
}
