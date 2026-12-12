package com.habi.roleport.mixin;

import com.habi.roleport.modifier.PortModifiers;
import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.role.shop.PortShops;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundTeleportToEntityPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 服务端强拦截：
 * 1) 清醒试剂丢弃与德古拉初拥定身期间按 Q / 拖出窗口丢弃物品；
 * 2) 饕餮腹中或起义军 3s 待复活旁观态下的原版旁观传送包（{@link ServerboundTeleportToEntityPacket}）。
 */
@Mixin(ServerGamePacketListenerImpl.class)
public class ClearMindedPotionDropMixin {
    @Unique
    private static boolean habi$isEmbraceImmobilized(ServerPlayer player) {
        var comp = PortComponents.VAMPIRE.maybeGet(player).orElse(null);
        return comp != null && comp.isImmobilized();
    }

    @Inject(method = "handlePlayerAction", at = @At("HEAD"), cancellable = true)
    private void habi$blockClearMindedPotionDrop(ServerboundPlayerActionPacket packet, CallbackInfo ci) {
        ServerboundPlayerActionPacket.Action action = packet.getAction();
        if (action != ServerboundPlayerActionPacket.Action.DROP_ITEM
                && action != ServerboundPlayerActionPacket.Action.DROP_ALL_ITEMS) {
            return;
        }
        ServerGamePacketListenerImpl connection = (ServerGamePacketListenerImpl) (Object) this;
        ServerPlayer player = connection.player;
        if (!PortShops.isClearMindedPotion(player.getMainHandItem()) && !habi$isEmbraceImmobilized(player)) {
            return;
        }
        ci.cancel();
        player.containerMenu.sendAllDataToRemote();
    }

    @Inject(method = "handleContainerClick", at = @At("HEAD"), cancellable = true)
    private void habi$blockClearMindedPotionContainerDrop(
            ServerboundContainerClickPacket packet, CallbackInfo ci) {
        ServerGamePacketListenerImpl connection = (ServerGamePacketListenerImpl) (Object) this;
        ServerPlayer player = connection.player;
        AbstractContainerMenu menu = player.containerMenu;
        if (menu == null) {
            return;
        }
        if (habi$isEmbraceImmobilized(player)) {
            ci.cancel();
            menu.sendAllDataToRemote();
            return;
        }
        ClickType clickType = packet.getClickType();
        int slotNum = packet.getSlotNum();
        boolean blocked = false;
        if (clickType == ClickType.THROW && slotNum >= 0 && slotNum < menu.slots.size()) {
            blocked = PortShops.isClearMindedPotion(menu.getSlot(slotNum).getItem());
        } else if ((slotNum == -999 || clickType == ClickType.THROW)
                && PortShops.isClearMindedPotion(menu.getCarried())) {
            blocked = true;
        }
        if (blocked) {
            ci.cancel();
            menu.sendAllDataToRemote();
        }
    }

    @Inject(method = "handleTeleportToEntityPacket", at = @At("HEAD"), cancellable = true)
    private void habi$blockControlledSpectatorTeleport(
            ServerboundTeleportToEntityPacket packet, CallbackInfo ci) {
        ServerGamePacketListenerImpl connection = (ServerGamePacketListenerImpl) (Object) this;
        ServerPlayer player = connection.player;
        var swallowed = PortComponents.SWALLOWED.maybeGet(player).orElse(null);
        if ((swallowed != null && swallowed.isSwallowed())
                || PortModifiers.isPlayerPendingInsurgentRevive(player.getUUID())) {
            ci.cancel();
        }
    }
}
