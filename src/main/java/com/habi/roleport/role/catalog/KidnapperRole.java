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
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.agmas.harpymodloader.events.ModdedRoleAssigned;

import java.awt.Color;
import java.util.List;

/** 绑匪 — 杀手，使用迷药手帕绑架目标限制行动。 */
public final class KidnapperRole {
    public static final ResourceLocation ID = HabiRolePort.id("kidnapper");
    public static SRERole INSTANCE;

    private KidnapperRole() {}

    public static void register(RoleExtensionRegistrar registrar) {
        INSTANCE = PortRoles.add(registrar, new NormalRole(
                ID,
                new Color(139, 69, 19).getRGB(),
                false,
                true,
                SRERole.MoodType.FAKE,
                -1,
                true) {
            @Override
            public List<ShopEntry> getShopEntries() {
                return PortShops.kidnapper();
            }
        }.setComponentKey(PortComponents.KIDNAPPER)
                .setCanPickUpRevolver(false)
                .setCanSeeCoin(true)
                .setCanSeeTime(true)
                .setDefaultMax(1));

        registerStartingItemEvent();
    }

    /** 分配为绑匪时发放开局迷药手帕。 */
    private static void registerStartingItemEvent() {
        ModdedRoleAssigned.EVENT.register((player, role) -> {
            if (role.equals(INSTANCE)) {
                var sedativeHandkerchief = PortShops.createSedativeHandkerchief();
                if (!sedativeHandkerchief.isEmpty()) {
                    org.agmas.noellesroles.utils.RoleUtils.giveOrDropItem(player, sedativeHandkerchief);
                    player.displayClientMessage(
                            Component.translatable("message.habi_role_port.kidnapper.sedative_given")
                                    .withStyle(ChatFormatting.LIGHT_PURPLE),
                            true);
                }
            }
        });
    }
}
