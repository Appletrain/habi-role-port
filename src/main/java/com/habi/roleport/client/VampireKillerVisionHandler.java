package com.habi.roleport.client;

import com.habi.roleport.HabiRolePort;
import com.habi.roleport.role.catalog.VampireRole;
import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.role.component.vampire.VampirePlayerComponent;
import io.wifi.starrailexpress.event.client.CommonInstinctEvents;
import io.wifi.starrailexpress.util.TrueFalseAndCustomResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** 德古拉月圆胜利后的杀手透视处理器。 */
public final class VampireKillerVisionHandler {
    private static final int KILLER_VISION_COLOR = 0xFF0000;
    private static boolean registered = false;

    private VampireKillerVisionHandler() {}

    public static void register() {
        if (registered) {
            return;
        }
        CommonInstinctEvents.ALIVE_COMMON_AFTER_EVENT.register(VampireKillerVisionHandler::handleVision);
        HabiRolePort.LOGGER.info("[habi_role_port] Vampire killer vision handler registered");
        registered = true;
    }

    private static TrueFalseAndCustomResult<Integer> handleVision(
            Player self, Entity target, boolean isInstinctEnabled) {
        return PortInstinctVisionSupport.tryHighlight(
                self,
                target,
                VampireRole.INSTANCE,
                viewer -> {
                    VampirePlayerComponent comp = PortComponents.VAMPIRE.get(viewer);
                    return comp != null && comp.hasInstinctVision();
                },
                KILLER_VISION_COLOR);
    }
}
