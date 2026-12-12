package com.habi.roleport.role.event;

import com.habi.roleport.HabiRolePort;
import com.habi.roleport.role.catalog.DreamerRole;
import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.role.component.dreamer.DreamerPlayerComponent;
import com.habi.roleport.role.event.ForceKillContext;
import com.habi.roleport.role.shop.PortShops;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.AfterShieldAllowPlayerDeathWithKiller;
import io.wifi.starrailexpress.event.OnPlayerDeath;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.agmas.noellesroles.init.ModEffects;
import org.agmas.noellesroles.utils.RoleUtils;

import java.util.ArrayList;
import java.util.List;

/** 梦者事件处理：护盾后保护免死、单一死亡继承、清醒试剂使用。 */
public final class DreamerEventHandler {
    private DreamerEventHandler() {}

    public static void register() {
        registerDreamerProtect();
        registerDreamerDeathInherit();
        registerClearMindedPotion();
    }

    private static void registerDreamerProtect() {
        // 统一挂载在 AfterShieldAllowPlayerDeathWithKiller（GameMode.killPlayer 无论有无 killer 均触发），
        // 确保排在绑匪人质救援/赎金与德古拉血仆替死之后结算，不会误吞营救与替死。
        AfterShieldAllowPlayerDeathWithKiller.EVENT.register((player, killer, deathReason) -> {
            if (ForceKillContext.isForced()) {
                return true;
            }
            if (player == null || player.level().isClientSide || DreamerRole.INSTANCE == null) {
                return true;
            }
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
            if (game == null || !game.isRunning()) {
                return true;
            }
            for (Player p : player.level().players()) {
                if (!game.isRole(p, DreamerRole.INSTANCE) || !GameUtils.isPlayerAliveAndSurvival(p)) {
                    continue;
                }
                DreamerPlayerComponent comp = PortComponents.DREAMER.get(p);
                if (comp != null && comp.triggerProtect(player)) {
                    return false;
                }
            }
            return true;
        });
    }

    private static void registerDreamerDeathInherit() {
        // 仅监听 OnPlayerDeath，避免 OnPlayerDeathWithKiller 触发双倍继承。
        OnPlayerDeath.EVENT.register((player, deathReason) -> handleDreamerDeath(player));
    }

    private static void handleDreamerDeath(Player victim) {
        if (victim == null || victim.level().isClientSide || DreamerRole.INSTANCE == null) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(victim.level());
        if (game == null || !game.isRunning() || !game.isRole(victim, DreamerRole.INSTANCE)) {
            return;
        }
        DreamerPlayerComponent comp = PortComponents.DREAMER.get(victim);
        if (comp == null) {
            return;
        }
        List<Player> protectedAlive = new ArrayList<>();
        for (Player p : victim.level().players()) {
            if (p != victim && comp.hasProtected(p) && GameUtils.isPlayerAliveAndSurvival(p)) {
                protectedAlive.add(p);
            }
        }
        if (protectedAlive.isEmpty()) {
            return;
        }
        Player target = protectedAlive.get(victim.level().random.nextInt(protectedAlive.size()));
        var inv = target.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            inv.setItem(i, ItemStack.EMPTY);
        }
        inv.setChanged();
        try {
            RoleUtils.changeRole(target, DreamerRole.INSTANCE);
            if (target instanceof ServerPlayer sp) {
                sp.containerMenu.broadcastChanges();
                RoleUtils.sendWelcomeAnnouncement(sp);
                sp.displayClientMessage(
                        Component.translatable("message.habi_role_port.dreamer.clear_minded_used")
                                .withStyle(ChatFormatting.LIGHT_PURPLE),
                        false);
            }
        } catch (RuntimeException t) {
            HabiRolePort.LOGGER.error("[dreamer] inherit failed", t);
        }
    }

    private static void registerClearMindedPotion() {
        UseItemCallback.EVENT.register((player, world, hand) -> {
            ItemStack stack = player.getItemInHand(hand);
            if (!PortShops.isClearMindedPotion(stack)) {
                return InteractionResultHolder.pass(stack);
            }
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(world);
            if (game == null
                    || !game.isRunning()
                    || DreamerRole.INSTANCE == null
                    || !GameUtils.isPlayerAliveAndSurvival(player)
                    || player.hasEffect(ModEffects.SAFE_TIME)) {
                return InteractionResultHolder.fail(stack);
            }
            if (game.isRole(player, DreamerRole.INSTANCE)) {
                if (!world.isClientSide && player instanceof ServerPlayer sp) {
                    sp.displayClientMessage(
                            Component.translatable("message.habi_role_port.dreamer.cannot_use_clear_minded")
                                    .withStyle(ChatFormatting.RED),
                            true);
                }
                return InteractionResultHolder.fail(stack);
            }
            if (world.isClientSide || !(player instanceof ServerPlayer sp)) {
                // 客户端返回 consume 以匹配服务端行为，避免无效播放饮用动画。
                return InteractionResultHolder.consume(stack);
            }

            try {
                RoleUtils.changeRole(sp, DreamerRole.INSTANCE);
            } catch (RuntimeException t) {
                HabiRolePort.LOGGER.error("[dreamer] clear-minded potion role change failed", t);
                return InteractionResultHolder.fail(stack);
            }

            var inventory = sp.getInventory();
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                inventory.setItem(slot, ItemStack.EMPTY);
            }
            inventory.setChanged();
            sp.containerMenu.broadcastChanges();
            sp.displayClientMessage(
                    Component.translatable("message.habi_role_port.dreamer.clear_minded_used")
                            .withStyle(ChatFormatting.LIGHT_PURPLE),
                    false);
            return InteractionResultHolder.success(sp.getItemInHand(hand));
        });
    }
}
