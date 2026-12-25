package com.habi.roleport.client;

import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import com.habi.roleport.HabiRolePort;
import com.habi.roleport.net.payload.InstantKillerSelectC2SPacket;
import com.habi.roleport.net.payload.SilencerSelectC2SPacket;
import com.habi.roleport.role.catalog.InstantKillerRole;
import com.habi.roleport.role.catalog.SilencerRole;
import com.habi.roleport.role.catalog.WerewolfRole;
import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.role.component.moon_duel.MoonDuelWorldComponent;
import com.habitrain.core.api.client.input.ClientInputLockApi;
import com.habitrain.core.api.role.v3.EntitySoundSuppressionApi;
import com.habitrain.core.api.role.v3.client.RoleInventoryPanelSpec;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.role.RoleClient;
import io.wifi.starrailexpress.contract.client.HudVisibilityGate;
import io.wifi.starrailexpress.contract.client.RoleViewEvents;
import io.wifi.starrailexpress.event.client.OnRenderRoleName;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.rules.ChatHudRules;
import io.wifi.starrailexpress.util.TrueFalseResult;
import java.util.OptionalInt;
import java.util.UUID;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.agmas.noellesroles.init.ModEffects;

public final class PortRoleView {
    private static boolean chatHudRuleRegistered;

    private PortRoleView() {}

    public static void register() {
        EntitySoundSuppressionApi.Client.PLAYBACK.register(PortClientSilence::shouldBlock);
        ClientInputLockApi.registerInputLock(HabiRolePort.id("incapacitated"), player -> locked(player)
                ? ClientInputLockApi.LOCK_CHAT_INPUT | ClientInputLockApi.LOCK_INVENTORY_SCREEN : 0);
        RoleViewEvents.BLOCK_SCREEN.register(screen -> !PortClientScreens.isAllowedSystemScreen(screen)
                && locked(Minecraft.getInstance().player));
        if (!chatHudRuleRegistered) {
            chatHudRuleRegistered = true;
            ChatHudRules.cantUseChatHud.add(PortRoleView::shouldHideChatHud);
            ClientReceiveMessageEvents.ALLOW_CHAT.register((message, signedMessage, sender, params, receptionTimestamp) ->
                    shouldAllowIncomingChat(Minecraft.getInstance().player));
        }
        HudVisibilityGate.register(layer -> layer == HudVisibilityGate.Layer.CHAT && locked(Minecraft.getInstance().player));
        HudVisibilityGate.register(layer -> layer == HudVisibilityGate.Layer.INSTINCT
                && Minecraft.getInstance().player != null && PortComponents.isSwallowed(Minecraft.getInstance().player));
        HudRenderCallback.EVENT.register(SedativeOverlay::render);
        OnRenderRoleName.RENDER_ALL.register((player, graphics, delta, font) ->
                PortComponents.isSwallowed(player) ? TrueFalseResult.FALSE : TrueFalseResult.PASS);
        RoleViewEvents.INSTINCT.register(PortRoleView::instinct);
        RoleViewEvents.BEFORE_RENDER_LEVEL.register(delta -> {
            var client = Minecraft.getInstance();
            var player = client.player;
            if (player == null || client.getCameraEntity() != player) return;
            var state = PortComponents.INSTANT_KILLER.peek(player);
            var target = state == null ? null : state.viewTarget();
            if (target != null) player.lookAt(EntityAnchorArgument.Anchor.EYES,
                    target.getEyePosition(delta.getGameTimeDeltaPartialTick(true)));
        });
        RoleInventoryPanelSpec.Registry.register(new RoleInventoryPanelSpec.PlayerAvatarGridSpec(
                InstantKillerRole.ID, 10, Component.translatable("hud.habi_role_port.instant_killer.player_selection"),
                player -> active(player, InstantKillerRole.INSTANCE), (player, id, alive) -> !id.equals(player.getUUID()),
                RoleInventoryPanelSpec.AvatarBadgeRenderer.NONE, (player, target) -> {
                    if (player.hasEffect(ModEffects.SAFE_TIME)) {
                        player.displayClientMessage(Component.translatable("message.habi_role_port.instant_killer.safe_time")
                                .withStyle(ChatFormatting.RED), true);
                    } else ClientPlayNetworking.send(new InstantKillerSelectC2SPacket(target));
                }));
        RoleInventoryPanelSpec.Registry.register(new RoleInventoryPanelSpec.PlayerAvatarGridSpec(
                SilencerRole.ID, 10, Component.translatable("hud.habi_role_port.silencer.player_selection"),
                player -> active(player, SilencerRole.INSTANCE), (player, id, alive) -> !id.equals(player.getUUID()),
                (graphics, id, x, y, size) -> {
                    var state = PortComponents.SILENCER.peek(Minecraft.getInstance().player);
                    if (state != null && id.equals(state.getMarkedTargetUuid())) {
                        graphics.renderOutline(x, y, size, size, 0xFF3399FF);
                    }
                }, PortRoleView::selectSilencer));
    }

    private static void selectSilencer(LocalPlayer player, UUID target) {
        var state = PortComponents.SILENCER.peek(player);
        if (state == null || player.hasEffect(ModEffects.SAFE_TIME)) return;
        if (!state.isMarkCooldown() || target.equals(state.getMarkedTargetUuid())) {
            ClientPlayNetworking.send(new SilencerSelectC2SPacket(target));
        }
    }

    static boolean shouldHideChatHud(Player player) {
        return locked(player);
    }

    static boolean shouldAllowIncomingChat(Player player) {
        return !locked(player);
    }

    private static boolean locked(Player player) {
        if (player == null) return false;
        var hostage = PortComponents.KIDNAPPER.peek(player);
        return PortComponents.isSwallowed(player) || (hostage != null && hostage.isUnderSedativeEffect());
    }

    private static boolean active(Player self, SRERole role) {
        var game = RoleClient.game();
        return role != null && game != null && game.isRunning() && game.isRole(self, role)
                && PlayerParticipation.isActive(self);
    }

    private static OptionalInt instinct(Entity target, OptionalInt current) {
        var self = Minecraft.getInstance().player;
        if (self == null) return current;
        if (PortComponents.isSwallowed(self)) return OptionalInt.empty();
        var game = RoleClient.game();
        if (!(target instanceof Player other) || game == null || !game.isRunning()) return current;
        var id = other.getUUID();
        if (!GameUtils.isPlayerSpectatingOrCreative(self) && game.isInstinctHidden(id)) return OptionalInt.empty();
        if (!PlayerParticipation.isActive(other)) return current;
        var duel = MoonDuelWorldComponent.get(self.level());
        if (duel != null && duel.isDuelist(id)) return OptionalInt.of(0xFFFFFF);
        if (active(self, SilencerRole.INSTANCE)) {
            var state = PortComponents.SILENCER.peek(self);
            if (state != null && id.equals(state.getMarkedTargetUuid())) return OptionalInt.of(0x3399FF);
        }
        if (active(self, WerewolfRole.INSTANCE)) {
            var state = PortComponents.WEREWOLF.peek(self);
            if (state != null && id.equals(state.getMarkedTarget())) return OptionalInt.of(0x8B4513);
        }
        Integer color = game.getInstinctColorOverride(id);
        return color == null ? current : OptionalInt.of(color);
    }
}
