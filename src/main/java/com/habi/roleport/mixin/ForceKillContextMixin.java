package com.habi.roleport.mixin;

import com.habi.roleport.role.event.ForceKillContext;
import io.wifi.starrailexpress.api.GameMode;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 记录 GameMode.killPlayer 的 forceKill 标记，供强杀豁免检查使用。 */
@Mixin(value = GameMode.class, remap = false)
public abstract class ForceKillContextMixin {
    @Inject(method = "killPlayer", at = @At("HEAD"), remap = false)
    private void habi$enterForceKill(
            Player victim, boolean spawnBody, Player killer, ResourceLocation deathReason, boolean forceKill, CallbackInfo ci) {
        ForceKillContext.enter(forceKill);
    }

    @Inject(method = "killPlayer", at = @At("RETURN"), remap = false)
    private void habi$exitForceKill(
            Player victim, boolean spawnBody, Player killer, ResourceLocation deathReason, boolean forceKill, CallbackInfo ci) {
        ForceKillContext.exit(forceKill);
    }
}
