package com.habi.roleport.role.catalog;

import com.habi.roleport.role.PortRoles;
import com.habitrain.core.api.role.v2.RoleExtensionRegistrar;
import com.habi.roleport.HabiRolePort;
import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.role.component.werewolf.WerewolfPlayerComponent;
import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

import java.awt.Color;

/** 范海辛 — 平民，标记 + 感知德古拉 + 开局护盾。 */
public final class WerewolfRole {
    public static final ResourceLocation ID = HabiRolePort.id("werewolf");
    public static SRERole INSTANCE;

    private WerewolfRole() {}

    public static void register(RoleExtensionRegistrar registrar) {
        INSTANCE = PortRoles.add(registrar, new NormalRole(
                        ID,
                        new Color(139, 69, 19).getRGB(),
                        true,
                        false,
                        SRERole.MoodType.REAL,
                        TMMRoles.CIVILIAN.getMaxSprintTime(),
                        false) {
                    @Override
                    public int getMaxSprintTime(Player player) {
                        if (player != null
                                && PortComponents.WEREWOLF.get(player).hasEnhancedPerception) {
                            return Integer.MAX_VALUE;
                        }
                        return super.getMaxSprintTime(player);
                    }
                }
                .setComponentKey(PortComponents.WEREWOLF)
                .setCanSeeCoin(true)
                .setCanPickUpRevolver(false)
                .setDefaultMax(1));
    }
}
