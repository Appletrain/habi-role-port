package com.habi.roleport.client;

import com.habi.roleport.HabiRolePort;
import com.habi.roleport.role.catalog.CorruptCopRole;
import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.role.component.corrupt_cop.CorruptCopPlayerComponent;
import io.wifi.starrailexpress.event.client.CommonInstinctEvents;
import io.wifi.starrailexpress.util.TrueFalseAndCustomResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** 黑警时刻杀手透视处理器。 */
public final class CorruptCopInstinctVisionHandler {
    private static final int CORRUPT_COP_VISION_COLOR = 0x8B0000;
    private static boolean registered = false;

    private CorruptCopInstinctVisionHandler() {}

    public static void register() {
        if (registered) {
            return;
        }
        CommonInstinctEvents.ALIVE_COMMON_AFTER_EVENT.register(CorruptCopInstinctVisionHandler::handleVision);
        HabiRolePort.LOGGER.info("[habi_role_port] CorruptCop instinct vision handler registered");
        registered = true;
    }

    private static TrueFalseAndCustomResult<Integer> handleVision(
            Player self, Entity target, boolean isInstinctEnabled) {
        return PortInstinctVisionSupport.tryHighlight(
                self,
                target,
                CorruptCopRole.INSTANCE,
                viewer -> {
                    CorruptCopPlayerComponent comp = PortComponents.CORRUPT_COP.get(viewer);
                    return comp != null && comp.hasInstinctVision();
                },
                CORRUPT_COP_VISION_COLOR);
    }
}
