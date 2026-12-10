package com.habi.roleport.mixin;

import com.habi.roleport.role.component.silencer.SilencedPlayerTracker;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 阻止完全静语玩家发出游戏内实体声音；静语者疯魔期间也走同一规则。
 */
@Mixin(Entity.class)
public abstract class SilencedEntitySoundMixin {
    @Inject(method = "playSound(Lnet/minecraft/sounds/SoundEvent;FF)V", at = @At("HEAD"), cancellable = true)
    private void habi$suppressPlayerSound(SoundEvent sound, float volume, float pitch, CallbackInfo ci) {
        if ((Object) this instanceof Player player
                && SilencedPlayerTracker.shouldSuppressEmittedSound(player)) {
            ci.cancel();
        }
    }
}
