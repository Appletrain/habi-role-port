package com.habi.roleport.client;

import com.habi.roleport.role.component.PortComponents;
import io.wifi.starrailexpress.event.client.OnRenderRoleName;
import io.wifi.starrailexpress.util.TrueFalseAndCustomResult;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;

/** Client-only restrictions while the local player is inside Taotie's belly. */
public final class PortClientSwallowedState {
    private static boolean forcedFirstPerson;
    private static CameraType previousCameraType = CameraType.FIRST_PERSON;

    private PortClientSwallowedState() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(PortClientSwallowedState::onEndTick);
        OnRenderRoleName.RENDER_PLAYER_NAME.register((target, viewer, graphics, delta, font) -> {
            var client = Minecraft.getInstance();
            if (client.player != null && isSwallowed(client)) {
                return TrueFalseAndCustomResult.no();
            }
            return TrueFalseAndCustomResult.pass();
        });
        OnRenderRoleName.RENDER_PLAYER_ROLE.register((target, viewer, graphics, delta, font) -> {
            var client = Minecraft.getInstance();
            if (client.player != null && isSwallowed(client)) {
                return TrueFalseAndCustomResult.no();
            }
            return TrueFalseAndCustomResult.pass();
        });
    }

    private static void onEndTick(Minecraft client) {
        if (client.player == null) {
            forcedFirstPerson = false;
            return;
        }
        if (isSwallowed(client)) {
            if (!forcedFirstPerson) {
                previousCameraType = client.options.getCameraType();
                forcedFirstPerson = true;
            }
            client.options.setCameraType(CameraType.FIRST_PERSON);
        } else if (forcedFirstPerson) {
            client.options.setCameraType(previousCameraType);
            forcedFirstPerson = false;
        }
    }

    private static boolean isSwallowed(Minecraft client) {
        try {
            return PortComponents.SWALLOWED.get(client.player).isSwallowed();
        } catch (RuntimeException ignored) {
            return false;
        }
    }
}
