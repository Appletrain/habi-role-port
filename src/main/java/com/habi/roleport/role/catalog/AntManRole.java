package com.habi.roleport.role.catalog;

import com.habi.roleport.role.PortRoles;
import com.habitrain.core.api.role.v2.RoleExtensionRegistrar;
import com.habi.roleport.HabiRolePort;
import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.role.component.ant_man.AntManPlayerComponent;
import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.agmas.noellesroles.init.ModEffects;

import java.awt.Color;

/**
 * 蚁人 — 平民，可捡枪。
 * G：释放当前技能（巨大化/缩小化）；Shift+G：切换技能模式。
 */
public final class AntManRole {
    public static final ResourceLocation ID = HabiRolePort.id("ant_man");
    public static SRERole INSTANCE;

    private AntManRole() {}

    public static void register(RoleExtensionRegistrar registrar) {
        INSTANCE = PortRoles.add(registrar, new NormalRole(
                        ID,
                        new Color(139, 69, 19).getRGB(),
                        true,
                        false,
                        SRERole.MoodType.REAL,
                        TMMRoles.CIVILIAN.getMaxSprintTime(),
                        false)
                .setComponentKey(PortComponents.ANT_MAN)
                .setCanSeeCoin(true)
                .setCanPickUpRevolver(true)
                .setDefaultMax(1)
                .setDefaultEnableChance(1500)
                .setDefaultEnableNeededPlayerCount(8));

        RoleSkill.register(
                INSTANCE,
                RoleSkill.skill(
                                HabiRolePort.id("ant_man_use"),
                                "skill.habi_role_port.ant_man.use",
                                ctx -> {
                                    ServerPlayer p = ctx.player();
                                    SREGameWorldComponent game = SREGameWorldComponent.KEY.get(p.level());
                                    if (game == null
                                            || !game.isRunning()
                                            || !PlayerParticipation.isActive(p)) {
                                        return false;
                                    }
                                    if (p.hasEffect(ModEffects.SAFE_TIME)) {
                                        p.displayClientMessage(
                                                Component.translatable("message.habi_role_port.ant_man.safe_time")
                                                        .withStyle(ChatFormatting.RED),
                                                true);
                                        return false;
                                    }
                                    return PortComponents.ANT_MAN.get(p).useSkill();
                                })
                        .cooldownSeconds(AntManPlayerComponent.SKILL_COOLDOWN_SECONDS)
                        .showOnHud(true)
                        .announceToSelf(false)
                        .build(),
                RoleSkill.skill(
                                HabiRolePort.id("ant_man_toggle"),
                                "skill.habi_role_port.ant_man.toggle",
                                ctx -> {
                                    ServerPlayer p = ctx.player();
                                    if (!PlayerParticipation.isActive(p)) {
                                        return false;
                                    }
                                    PortComponents.ANT_MAN.get(p).toggleSkill();
                                    return true;
                                })
                        .shifted(true)
                        .modeSwitch(true)
                        .cooldownSeconds(0)
                        .showOnHud(false)
                        .announceToSelf(false)
                        .build());
    }
}
