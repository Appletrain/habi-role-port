package com.habi.roleport.role.component.blood_servant;

import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import com.habi.roleport.HabiRolePort;
import com.habi.roleport.role.catalog.BloodServantRole;
import com.habi.roleport.role.component.PortComponents;
import io.wifi.starrailexpress.api.RoleComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;
import org.ladysnake.cca.api.v3.component.tick.ServerTickingComponent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** 血仆：绑定德古拉主君；仅隶属该主君的存活血仆可替死。 */
public class BloodServantPlayerComponent implements RoleComponent, ServerTickingComponent {
    private final Player player;
    private UUID masterUuid;
    private boolean sacrificeUsed;

    public BloodServantPlayerComponent(Player player) {
        this.player = player;
    }

    @Override
    public Player getPlayer() {
        return player;
    }

    @Override
    public void init() {
        masterUuid = null;
        sacrificeUsed = false;
        sync();
    }

    @Override
    public void clear() {
        init();
    }

    public void sync() {
        if (!player.level().isClientSide) {
            PortComponents.sync(PortComponents.BLOOD_SERVANT, player);
        }
    }

    public void bindMaster(Player master) {
        masterUuid = master.getUUID();
        if (player instanceof ServerPlayer sp) {
            sp.displayClientMessage(
                    Component.translatable("message.habi_role_port.blood_servant.bound", master.getDisplayName())
                            .withStyle(ChatFormatting.DARK_RED),
                    false);
        }
        sync();
    }

    public UUID getMasterUuid() {
        return masterUuid;
    }

    /**
     * 主君受穿透护盾的致命伤时：从绑定该主君且同维度的存活血仆中随机择一强杀替死。
     * 仅在替死血仆确认出局后返回 true 以取消主君死亡。
     */
    public static boolean trySacrificeFor(Player master) {
        if (master == null || master.level().isClientSide) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(master.level());
        if (game == null || !game.isRunning() || BloodServantRole.INSTANCE == null) {
            return false;
        }
        UUID masterId = master.getUUID();
        List<Player> candidates = new ArrayList<>();
        for (Player p : master.level().players()) {
            if (p == master
                    || p.level() != master.level()
                    || !game.isRole(p, BloodServantRole.INSTANCE)
                    || !PlayerParticipation.isActive(p)) {
                continue;
            }
            BloodServantPlayerComponent comp = PortComponents.BLOOD_SERVANT.get(p);
            if (comp != null && masterId.equals(comp.getMasterUuid())) {
                candidates.add(p);
            }
        }
        if (candidates.isEmpty()) {
            return false;
        }
        Player chosen = candidates.get(master.level().random.nextInt(candidates.size()));
        BloodServantPlayerComponent comp = PortComponents.BLOOD_SERVANT.get(chosen);
        comp.sacrificeUsed = true;
        comp.sync();
        GameUtils.forceKillPlayer(chosen, true, null, HabiRolePort.id("blood_servant_sacrifice"));
        if (PlayerParticipation.isActive(chosen)) {
            return false;
        }
        if (master instanceof ServerPlayer sp) {
            sp.displayClientMessage(
                    Component.translatable("message.habi_role_port.blood_servant.sacrificed")
                            .withStyle(ChatFormatting.RED),
                    true);
        }
        return true;
    }

    @Override
    public void serverTick() {}

    @Override
    public boolean shouldSyncWith(ServerPlayer viewer) {
        return viewer == player;
    }

    @Override
    public void writeToSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        if (masterUuid != null) {
            tag.putUUID("masterUuid", masterUuid);
        }
        tag.putBoolean("sacrificeUsed", sacrificeUsed);
    }

    @Override
    public void readFromSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        masterUuid = tag.contains("masterUuid") ? tag.getUUID("masterUuid") : null;
        sacrificeUsed = tag.getBoolean("sacrificeUsed");
    }
}
