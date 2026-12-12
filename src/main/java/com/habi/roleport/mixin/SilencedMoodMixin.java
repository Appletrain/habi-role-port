package com.habi.roleport.mixin;

import com.habi.roleport.role.component.silencer.SilencedPlayerTracker;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerMoodComponent;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 完全静语期间（对齐 v4.3.0 SAN 清空与锁死机制）：
 * <ul>
 *   <li>阻止一切正向情绪恢复（包括完成任务、药水再生等任何加 SAN 请求），压零返回 {@code 0.0F}；</li>
 *   <li>所有实际发生的情绪损失翻倍。</li>
 * </ul>
 */
@Mixin(value = SREPlayerMoodComponent.class, remap = false)
public abstract class SilencedMoodMixin {
    @Shadow
    @Final
    private Player player;

    @Shadow
    private float mood;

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

    @Inject(method = {"serverTick", "clientTick"}, at = @At("TAIL"), remap = false)
    private void habi$lockZeroMoodDuringSilenceTick(CallbackInfo ci) {
        if (this.player == null || !SilencedPlayerTracker.isSilenced(this.player) || this.mood <= 0.0F) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(this.player.level());
        if (game == null || !game.isRunning()) {
            return;
        }
        SRERole role = game.getRole(this.player);
        if (role != null && role.getMoodType() == SRERole.MoodType.REAL) {
            this.mood = 0.0F;
        }
    }
}
