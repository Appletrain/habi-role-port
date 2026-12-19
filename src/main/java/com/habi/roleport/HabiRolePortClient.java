package com.habi.roleport;

import com.habi.roleport.client.PortRoleView;
import com.habi.roleport.client.CorruptCopInstinctVisionHandler;
import com.habi.roleport.client.PortClientAmbientSounds;
import com.habi.roleport.client.PortClientSilence;
import com.habi.roleport.client.PortClientSwallowedState;
import com.habi.roleport.client.VampireKillerVisionHandler;
import com.habi.roleport.client.hud.KidnapperHud;
import com.habi.roleport.client.hud.MoonDuelHudRenderer;
import com.habi.roleport.client.hud.VampireHud;
import io.wifi.starrailexpress.api.registry.RoleClientBootstrap;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;

public final class HabiRolePortClient implements RoleClientBootstrap {
    @Override
    public void register(Context context) {
        PortClientAmbientSounds.register();
        PortClientSilence.register();
        PortRoleView.register();
        PortClientSwallowedState.register();
        VampireHud.register();
        KidnapperHud.register();
        VampireKillerVisionHandler.register();
        CorruptCopInstinctVisionHandler.register();

        HudRenderCallback.EVENT.register((guiGraphics, tickDelta) ->
                MoonDuelHudRenderer.render(guiGraphics, tickDelta.getGameTimeDeltaTicks()));

        HabiRolePort.LOGGER.info("[habi_role_port] client initialized");
    }
}
