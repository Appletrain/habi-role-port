package com.habi.roleport.client;

import com.habi.roleport.HabiRolePort;
import com.habi.roleport.role.catalog.CorruptCopRole;
import com.habi.roleport.role.component.PortComponents;

/** 黑警时刻杀手透视处理器。 */
public final class CorruptCopInstinctVisionHandler {
    private static final int CORRUPT_COP_VISION_COLOR = 0x8B0000;
    private static boolean registered = false;

    private CorruptCopInstinctVisionHandler() {}

    public static void register() {
        if (registered) {
            return;
        }
        PortInstinctVisionSupport.register(() -> CorruptCopRole.INSTANCE, viewer -> {
            var state = PortComponents.CORRUPT_COP.peek(viewer);
            return state != null && state.hasInstinctVision();
        }, CORRUPT_COP_VISION_COLOR);
        HabiRolePort.LOGGER.info("[habi_role_port] CorruptCop instinct vision handler registered");
        registered = true;
    }

}
