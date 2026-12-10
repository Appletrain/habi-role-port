package com.habi.roleport.mixin.client;

import com.habi.roleport.client.PortClientSilence;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 完全静语时阻止新游戏声音进入客户端声音引擎。 */
@Mixin(SoundManager.class)
public abstract class SilencedSoundManagerMixin {
    @Inject(method = "play", at = @At("HEAD"), cancellable = true)
    private void habi$blockSoundWhileFullySilenced(SoundInstance sound, CallbackInfo ci) {
        if (PortClientSilence.shouldBlock(sound)) {
            ci.cancel();
        }
    }
}
