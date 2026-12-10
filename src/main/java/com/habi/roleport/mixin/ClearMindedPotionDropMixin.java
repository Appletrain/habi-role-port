package com.habi.roleport.mixin;

import com.habi.roleport.role.shop.PortShops;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 服务端强拦截清醒试剂的丢弃：同时覆盖热键 Q（{@link ServerboundPlayerActionPacket}）
 * 以及背包窗口内按 Q / 鼠标拖出窗外（{@link ServerboundContainerClickPacket}）。
 */
@Mixin(ServerGamePacketListenerImpl.class)
public class ClearMindedPotionDropMixin {
    @Inject(method = "handlePlayerAction", at = @At("HEAD"), cancellable = true)
    private void habi$blockClearMindedPotionDrop(ServerboundPlayerActionPacket packet, CallbackInfo ci) {
        ServerboundPlayerActionPacket.Action action = packet.getAction();
        if (action != ServerboundPlayerActionPacket.Action.DROP_ITEM
                && action != ServerboundPlayerActionPacket.Action.DROP_ALL_ITEMS) {
            return;
        }
        ServerGamePacketListenerImpl connection = (ServerGamePacketListenerImpl) (Object) this;
        ServerPlayer player = connection.player;
        if (!PortShops.isClearMindedPotion(player.getMainHandItem())) {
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
}
