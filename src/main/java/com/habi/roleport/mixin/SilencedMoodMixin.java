package com.habi.roleport.mixin;

import com.habi.roleport.role.component.silencer.SilencedPlayerTracker;
import io.wifi.starrailexpress.cca.SREPlayerMoodComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * 完全静语期间：
 * <ul>
 *   <li>阻止一切正向情绪恢复（包括完成任务等任何加 SAN 请求），压零返回 {@code 0.0F}；</li>
 *   <li>所有实际发生的情绪损失翻倍。</li>
 * </ul>
 */
@Mixin(value = SREPlayerMoodComponent.class, remap = false)
public abstract class SilencedMoodMixin {
    @ModifyVariable(method = "setMood", at = @At("HEAD"), argsOnly = true, remap = false)
    private float habi$adjustMoodWhileSilenced(float requestedMood) {
        SREPlayerMoodComponent component = (SREPlayerMoodComponent) (Object) this;
        if (!SilencedPlayerTracker.isSilenced(component.getPlayer())) {
            return requestedMood;
        }
        float currentMood = component.getMood();
        if (requestedMood > currentMood) {
            return Math.min(currentMood, 0.0F);
        }
        if (requestedMood > 0.0F && requestedMood == currentMood) {
            return 0.0F;
        }
        return Math.max(0.0F, currentMood - (currentMood - requestedMood) * 2.0F);
    }
}
