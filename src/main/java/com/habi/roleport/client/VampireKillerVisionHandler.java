package com.habi.roleport.client;

import com.habi.roleport.HabiRolePort;
import com.habi.roleport.role.catalog.VampireRole;
import com.habi.roleport.role.component.PortComponents;

/** 德古拉月圆胜利后的杀手透视处理器。 */
public final class VampireKillerVisionHandler {
    private static final int KILLER_VISION_COLOR = 0xFF0000;
    private static boolean registered = false;

    private VampireKillerVisionHandler() {}

    public static void register() {
        if (registered) {
            return;
        }
        PortInstinctVisionSupport.register(() -> VampireRole.INSTANCE, viewer -> {
            var state = PortComponents.VAMPIRE.peek(viewer);
            return state != null && state.hasInstinctVision();
        }, KILLER_VISION_COLOR);
        HabiRolePort.LOGGER.info("[habi_role_port] Vampire killer vision handler registered");
        registered = true;
    }

}
