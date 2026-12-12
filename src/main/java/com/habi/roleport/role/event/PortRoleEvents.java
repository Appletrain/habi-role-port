package com.habi.roleport.role.event;

import com.habi.roleport.role.component.shadow_guard.ShadowGuardHoeHandler;
import com.habi.roleport.role.component.taotie.TaotieHandler;

/** 移植职业事件统一入口：已按职业与生命周期分拆至独立 Handler。 */
public final class PortRoleEvents {
    private PortRoleEvents() {}

    public static void register() {
        // 1) AllowGameEnd 自定义胜利与起义军复活守卫、月圆对决隔离最先注册
        PortWinEvents.register();
        // 2) 护盾后死亡钩子严格按优先级顺序注册：绑匪人质救援/赎金 -> 德古拉血仆替死 -> 梦者随机护盾（其后由 PortModifiers 注册起义军 -> 脑震荡）
        KidnapperEventHandler.register();
        VampireEventHandler.register();
        DreamerEventHandler.register();
        // 3) 其余角色与回合生命周期事件
        TaotieHandler.register();
        ShadowGuardHoeHandler.register();
        SilencerEventHandler.register();
        CorruptCopEventHandler.register();
        PortRoundLifecycleEvents.register();
    }
}
