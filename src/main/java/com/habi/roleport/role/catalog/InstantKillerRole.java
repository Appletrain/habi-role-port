package com.habi.roleport.role.catalog;

import com.habi.roleport.role.PortRoles;
import com.habitrain.core.api.role.v2.RoleExtensionRegistrar;
import com.habi.roleport.HabiRolePort;
import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.role.shop.PortShops;
import com.habi.roleport.util.PortKnives;
import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.OnPlayerDeathWithKiller;
import io.wifi.starrailexpress.game.GameConstants;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.rules.ArmorRules;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.awt.Color;
import java.util.List;

/** 瞬杀师 — 杀手，5 tick 快蓄巫毒刀（无视普通护盾），背包选人瞬移背后 + 隐身。 */
public final class InstantKillerRole {
    public static final ResourceLocation ID = HabiRolePort.id("instant_killer");
    public static SRERole INSTANCE;
    private static boolean rulesRegistered = false;

    private InstantKillerRole() {}

    public static void register(RoleExtensionRegistrar registrar) {
        INSTANCE = PortRoles.add(registrar, new NormalRole(
                ID,
                new Color(128, 0, 128).getRGB(),
                false,
                true,
                SRERole.MoodType.FAKE,
                -1,
                true) {
            @Override
            public List<ShopEntry> getShopEntries() {
                return PortShops.instantKiller();
            }

            /** 耗尽刀禁止蓄力；冷却仅在真正命中时施加，避免提前打断 KnifeStabPayload。 */
            @Override
            public boolean onUseKnife(Player player) {
                if (PortKnives.isMainHandDepleted(player)) {
                    if (player instanceof ServerPlayer sp) {
                        sp.displayClientMessage(
                                Component.translatable("message.sre.knife.depleted")
                                        .withStyle(ChatFormatting.DARK_RED),
                                true);
                    }
                    return false;
                }
                return true;
            }

            /** 命中后发起巫毒击杀与 10s 刀 CD；真实死亡计数与耐久消耗在 OnPlayerDeathWithKiller 确认死亡后结算。 */
            @Override
            public boolean onUseKnifeHit(Player killer, Player victim) {
                if (PortKnives.isMainHandDepleted(killer)) {
                    if (killer instanceof ServerPlayer sp) {
                        sp.displayClientMessage(
                                Component.translatable("message.sre.knife.depleted")
                                        .withStyle(ChatFormatting.DARK_RED),
                                true);
                    }
                    return false;
                }
                if (killer instanceof ServerPlayer sp) {
                    sp.getCooldowns().addCooldown(TMMItems.KNIFE, 10 * 20);
                }
                GameUtils.killPlayer(victim, true, killer, GameConstants.DeathReasons.VOODOO);
                victim.playSound(io.wifi.starrailexpress.index.TMMSounds.ITEM_KNIFE_STAB, 1.0F, 1.0F);
                killer.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                return false;
            }
        }.setComponentKey(PortComponents.INSTANT_KILLER)
                .setCanSeeCoin(true)
                .setDefaultMax(1));

        registerVoodooRules();
    }

    private static void registerVoodooRules() {
        if (rulesRegistered) {
            return;
        }
        rulesRegistered = true;

        // 巫毒刀穿透普通护盾：ArmorRules.canStickArmor 在普通盾判定时检查。
        ArmorRules.canStickArmor.add(info -> {
            if (info == null || info.killer() == null || INSTANCE == null) {
                return false;
            }
            if (!GameConstants.DeathReasons.VOODOO.equals(info.deathReason())) {
                return false;
            }
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(info.killer().level());
            return game != null && game.isRole(info.killer(), INSTANCE);
        });

        // 确认真实死亡后结算：巫毒刀扣耐久 + 每击杀 2 人增加 1 次瞬移次数。
        OnPlayerDeathWithKiller.EVENT.register((victim, killer, deathReason) -> {
            if (victim == null || victim.level().isClientSide || INSTANCE == null || victim == killer) {
                return;
            }
            if (!(killer instanceof ServerPlayer sp)) {
                return;
            }
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(sp.level());
            if (game == null || !GameUtils.isGameRunning(sp) || !game.isRole(sp, INSTANCE)) {
                return;
            }
            if (GameConstants.DeathReasons.VOODOO.equals(deathReason)) {
                PortKnives.consumeAfterHit(sp);
                sp.displayClientMessage(
                        Component.translatable("message.habi_role_port.instant_killer.voodoo")
                                .withStyle(ChatFormatting.DARK_PURPLE),
                        true);
            }
            var comp = PortComponents.INSTANT_KILLER.get(sp);
            if (comp != null) {
                comp.addKill();
                sp.displayClientMessage(
                        Component.translatable(
                                        "message.habi_role_port.instant_killer.kill_added",
                                        victim.getName(),
                                        comp.getRemainingUses())
                                .withStyle(ChatFormatting.GREEN),
                        false);
            }
        });
    }
}
