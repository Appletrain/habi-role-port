package com.habi.roleport.mixin;

import com.habi.roleport.role.catalog.CorruptCopRole;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.content.item.CrowbarItem;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** 黑警撬棍冷却固定为 10 秒（同时覆盖普通门与工程师加固门，双端一致）。 */
@Mixin(value = CrowbarItem.class, remap = false)
public abstract class CorruptCopCrowbarCooldownMixin {
    private static final int CORRUPT_COP_CROWBAR_COOLDOWN_TICKS = 10 * 20;

    @ModifyReturnValue(method = "getCooldownTicks", at = @At("RETURN"), remap = false)
    private static int habi$corruptCopCrowbarCooldown(int original, Player player) {
        if (player == null || CorruptCopRole.INSTANCE == null) {
            return original;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.getNullable(player.level());
        if (game != null && game.isRole(player, CorruptCopRole.INSTANCE)) {
            return CORRUPT_COP_CROWBAR_COOLDOWN_TICKS;
        }
        return original;
    }
}
