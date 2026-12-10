package com.habi.roleport.role.event;

import com.habi.roleport.role.component.shadow_guard.ShadowGuardHoeHandler;
import com.habi.roleport.role.component.taotie.TaotieHandler;

/** 移植职业事件统一入口：已按职业与生命周期分拆至独立 Handler。 */
public final class PortRoleEvents {
    private PortRoleEvents() {}

    public static void register() {
        ShadowGuardHoeHandler.register();
        TaotieHandler.register();
        DreamerEventHandler.register();
        VampireEventHandler.register();
        SilencerEventHandler.register();
        CorruptCopEventHandler.register();
        KidnapperEventHandler.register();
        PortWinEvents.register();
        PortRoundLifecycleEvents.register();
    }
}
