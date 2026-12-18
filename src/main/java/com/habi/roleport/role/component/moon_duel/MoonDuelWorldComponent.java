package com.habi.roleport.role.component.moon_duel;

import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import com.habitrain.core.api.role.v2.RoleExtensionRegistrar;
import com.habitrain.core.api.role.v2.RoleKey;
import com.habitrain.core.api.role.v2.state.RoleStateApi;
import com.habitrain.core.api.role.v2.state.RoleStateClientApi;
import com.habitrain.core.api.role.v2.state.RoleStateKey;
import com.habitrain.core.api.role.v2.state.RoleStateSpec;
import com.habitrain.core.api.role.v2.state.SyncPolicy;
import com.habitrain.core.api.role.v2.state.StateScope;
import com.habi.roleport.HabiRolePort;
import com.habi.roleport.role.catalog.BloodServantRole;
import com.habi.roleport.role.catalog.VampireRole;
import com.habi.roleport.role.catalog.WerewolfRole;
import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.util.PortKnives;
import io.wifi.starrailexpress.cca.SREArmorPlayerComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.index.TMMItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.agmas.harpymodloader.component.WorldModifierComponent;
import org.agmas.noellesroles.init.ModItems;
import org.jetbrains.annotations.NotNull;
import pro.fazeclan.river.stupid_express.constants.SEModifiers;

import java.util.UUID;

/** 月圆对决世界组件：存活 <= 总人数/3+2 且德古拉+范海辛均在场时触发（每局至多一次）。 */
public final class MoonDuelWorldComponent {
    private static RoleStateKey<MoonDuelWorldComponent> serverKey;
    private static RoleStateKey<CompoundTag> viewKey;

    public static void register(RoleExtensionRegistrar registrar) {
        RoleKey role = RoleKey.of(VampireRole.ID);
        serverKey = registrar.state(RoleStateSpec.of(HabiRolePort.id("moon_duel"), MoonDuelWorldComponent.class)
                .role(role).scope(StateScope.ROUND).build());
        viewKey = registrar.state(RoleStateSpec.of(HabiRolePort.id("moon_duel_view"), CompoundTag.class)
                .role(role).scope(StateScope.ROUND).codec(CompoundTag.CODEC).maxSerializedBytes(1024)
                .sync(SyncPolicy.ALL).build());
    }

    public static MoonDuelWorldComponent get(Level world) {
        if (world == null || serverKey == null) return null;
        var dimension = world.dimension().location();
        if (world.isClientSide) {
            var snapshot = RoleStateClientApi.instance().read(viewKey, StateScope.ROUND, dimension, null);
            // A synchronized round reset can carry a present snapshot with a null payload.
            if (!snapshot.present() || snapshot.value() == null) return null;
            var state = new MoonDuelWorldComponent(world);
            state.readFromNbt(snapshot.value(), world.registryAccess());
            return state;
        }
        return RoleStateApi.instance().getOrNull(serverKey, null, dimension);
    }

    public static void start(ServerLevel level, int totalPlayers) {
        var state = new MoonDuelWorldComponent(level);
        RoleStateApi.instance().set(serverKey, null, level.dimension().location(), state);
        state.initializeForGame(totalPlayers);
    }

    public static void end(ServerLevel level) {
        var state = get(level);
        if (state == null) return;
        state.clearDuelistGlowing();
        var dimension = level.dimension().location();
        RoleStateApi.instance().set(viewKey, null, dimension, null);
        RoleStateApi.instance().set(serverKey, null, dimension, null);
    }

    public static final int DUEL_DURATION = 3 * 60 * 20;

    public enum Result {
        WEREWOLF_WIN,
        VAMPIRE_WIN,
        TIMEOUT
    }

    private final Level world;
    private boolean moonDuelActive;
    private boolean hasTriggered;
    private int duelTimeRemaining;
    private UUID vampireUUID;
    private UUID werewolfUUID;
    private int triggerThreshold;
    private boolean initialized;
    private boolean corruptCopMomentActive;
    private boolean onlySilencerPsychoActive;

    public MoonDuelWorldComponent(Level world) {
        this.world = world;
    }

    public void initializeForGame(int totalPlayers) {
        CompoundTag before = new CompoundTag();
        writeToNbt(before, world.registryAccess());
        triggerThreshold = (totalPlayers / 3) + 2;
        moonDuelActive = false;
        hasTriggered = false;
        duelTimeRemaining = 0;
        clearDuelistGlowing();
        vampireUUID = null;
        werewolfUUID = null;
        initialized = true;
        corruptCopMomentActive = false;
        onlySilencerPsychoActive = false;
        CompoundTag after = new CompoundTag();
        writeToNbt(after, world.registryAccess());
        if (!before.equals(after)) {
            sync();
        }
    }

    public boolean isMoonDuelActive() {
        return moonDuelActive;
    }

    public boolean isCorruptCopMomentActive() {
        return corruptCopMomentActive;
    }

    public boolean isOnlySilencerPsychoActive() {
        return onlySilencerPsychoActive;
    }

    public int getDuelTimeRemaining() {
        return duelTimeRemaining;
    }

    public int getDuelDuration() {
        return DUEL_DURATION;
    }

    public UUID getVampireUUID() {
        return vampireUUID;
    }

    public UUID getWerewolfUUID() {
        return werewolfUUID;
    }

    public boolean isDuelist(UUID uuid) {
        return moonDuelActive
                && uuid != null
                && (uuid.equals(vampireUUID) || uuid.equals(werewolfUUID));
    }

    public boolean allowDamageBetween(Player victim, Player killer) {
        if (!moonDuelActive || victim == null) {
            return true;
        }
        boolean victimDuelist = isDuelist(victim.getUUID());
        if (killer == null) {
            return !victimDuelist;
        }
        boolean killerDuelist = isDuelist(killer.getUUID());
        if (victimDuelist && killerDuelist) {
            return true;
        }
        if (victimDuelist || killerDuelist) {
            return false;
        }
        return true;
    }

    public boolean allowDeathBetween(Player victim, Player killer) {
        return allowDamageBetween(victim, killer);
    }

    public void checkAndTriggerMoonDuel() {
        if (hasTriggered || moonDuelActive || !(world instanceof ServerLevel serverLevel)) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(world);
        if (game == null || !game.isRunning()) {
            return;
        }
        if (!initialized) {
            int activeCount = 0;
            for (ServerPlayer p : serverLevel.players()) {
                if (PlayerParticipation.isActive(p)) {
                    activeCount++;
                }
            }
            initializeForGame(Math.max(activeCount, 1));
        }
        int alive = 0;
        ServerPlayer vampire = null;
        ServerPlayer werewolf = null;
        for (ServerPlayer p : serverLevel.players()) {
            if (!PlayerParticipation.isActive(p)) {
                continue;
            }
            alive++;
            if (game.isRole(p, VampireRole.INSTANCE)) {
                vampire = p;
            }
            if (game.isRole(p, WerewolfRole.INSTANCE)) {
                werewolf = p;
            }
        }
        if (alive <= triggerThreshold && vampire != null && werewolf != null) {
            trigger(serverLevel, vampire, werewolf, game);
        }
    }

    private void trigger(
            ServerLevel level, ServerPlayer vampire, ServerPlayer werewolf, SREGameWorldComponent game) {
        hasTriggered = true;
        moonDuelActive = true;
        duelTimeRemaining = DUEL_DURATION;
        vampireUUID = vampire.getUUID();
        werewolfUUID = werewolf.getUUID();

        vampire.addEffect(new MobEffectInstance(MobEffects.GLOWING, DUEL_DURATION, 0, false, false, true));
        werewolf.addEffect(new MobEffectInstance(MobEffects.GLOWING, DUEL_DURATION, 0, false, false, true));

        for (ServerPlayer p : level.players()) {
            if (PlayerParticipation.isActive(p) && game.isRole(p, BloodServantRole.INSTANCE)) {
                GameUtils.forceKillPlayer(p, true, null, HabiRolePort.id("moon_duel_sacrifice"));
            }
        }

        SREArmorPlayerComponent.KEY.get(vampire).giveArmor();
        PortKnives.giveFreshKnife(vampire);
        org.agmas.noellesroles.utils.RoleUtils.giveOrDropItem(vampire, TMMItems.LOCKPICK.getDefaultInstance());

        PortKnives.giveFreshKnife(werewolf);
        org.agmas.noellesroles.utils.RoleUtils.giveOrDropItem(werewolf, TMMItems.LOCKPICK.getDefaultInstance());
        org.agmas.noellesroles.utils.RoleUtils.giveOrDropItem(werewolf, ModItems.ONCE_REVOLVER.getDefaultInstance());

        WorldModifierComponent modifiers = WorldModifierComponent.KEY.get(level);
        if (modifiers != null && SEModifiers.FEATHER != null) {
            modifiers.addModifier(vampire.getUUID(), SEModifiers.FEATHER);
            modifiers.addModifier(werewolf.getUUID(), SEModifiers.FEATHER);
        }

        Component title = Component.translatable("message.habi_role_port.moon_duel.title")
                .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
        for (ServerPlayer p : level.players()) {
            p.sendSystemMessage(title, true);
            p.connection.send(new ClientboundSetTitleTextPacket(title));
            p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 100, 10));
        }
        sync();
    }

    public void endMoonDuel(ServerLevel level, Result result) {
        if (!moonDuelActive) {
            return;
        }
        moonDuelActive = false;
        duelTimeRemaining = 0;
        ServerPlayer vampire = vampireUUID == null ? null : level.getServer().getPlayerList().getPlayer(vampireUUID);
        ServerPlayer werewolf = werewolfUUID == null ? null : level.getServer().getPlayerList().getPlayer(werewolfUUID);

        WorldModifierComponent modifiers = WorldModifierComponent.KEY.get(level);
        if (modifiers != null && SEModifiers.FEATHER != null) {
            if (vampire != null) {
                modifiers.removeModifier(vampire.getUUID(), SEModifiers.FEATHER);
            }
            if (werewolf != null) {
                modifiers.removeModifier(werewolf.getUUID(), SEModifiers.FEATHER);
            }
        }
        if (vampire != null) {
            vampire.removeEffect(MobEffects.GLOWING);
        }
        if (werewolf != null) {
            werewolf.removeEffect(MobEffects.GLOWING);
        }

        switch (result) {
            case WEREWOLF_WIN -> {
                if (werewolf != null) {
                    PortComponents.WEREWOLF.get(werewolf).upgradePerception();
                    werewolf.sendSystemMessage(
                            Component.translatable("message.habi_role_port.moon_duel.werewolf_win")
                                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                            false);
                }
            }
            case VAMPIRE_WIN -> {
                if (vampire != null) {
                    SREArmorPlayerComponent.KEY.get(vampire).addArmor();
                    vampire.addEffect(new MobEffectInstance(
                            MobEffects.MOVEMENT_SPEED, Integer.MAX_VALUE, 0, false, false, true));
                    PortComponents.VAMPIRE.get(vampire).enableInstinctVision();
                    vampire.sendSystemMessage(
                            Component.translatable("message.habi_role_port.moon_duel.vampire_win")
                                    .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                            false);
                }
            }
            case TIMEOUT -> {
                // 超时强杀穿透护盾，避免双方持盾反复重触发月圆对决。
                if (vampire != null && PlayerParticipation.isActive(vampire)) {
                    GameUtils.forceKillPlayer(vampire, true, null, HabiRolePort.id("moon_duel_timeout"));
                }
                if (werewolf != null && PlayerParticipation.isActive(werewolf)) {
                    GameUtils.forceKillPlayer(werewolf, true, null, HabiRolePort.id("moon_duel_timeout"));
                }
                for (ServerPlayer p : level.players()) {
                    p.sendSystemMessage(
                            Component.translatable("message.habi_role_port.moon_duel.timeout")
                                    .withStyle(ChatFormatting.DARK_RED),
                            false);
                }
            }
        }
        vampireUUID = null;
        werewolfUUID = null;
        sync();
    }

    public void serverTick() {
        if (!(world instanceof ServerLevel level)) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(world);
        if (game == null || !game.isRunning()) {
            boolean audioChanged = corruptCopMomentActive || onlySilencerPsychoActive;
            corruptCopMomentActive = false;
            onlySilencerPsychoActive = false;
            if (moonDuelActive) {
                clearDuelState();
            } else if (audioChanged) {
                sync();
            }
            return;
        }
        refreshWorldAudioFlags(level, game);
        checkAndTriggerMoonDuel();
        if (!moonDuelActive) {
            return;
        }
        duelTimeRemaining--;
        if (duelTimeRemaining % 20 == 0) {
            sync();
        }
        ServerPlayer vampire = vampireUUID == null ? null : level.getServer().getPlayerList().getPlayer(vampireUUID);
        ServerPlayer werewolf = werewolfUUID == null ? null : level.getServer().getPlayerList().getPlayer(werewolfUUID);
        boolean vampireEligible = vampire != null
                && PlayerParticipation.isActive(vampire)
                && VampireRole.INSTANCE != null
                && game.isRole(vampire, VampireRole.INSTANCE);
        boolean werewolfEligible = werewolf != null
                && PlayerParticipation.isActive(werewolf)
                && WerewolfRole.INSTANCE != null
                && game.isRole(werewolf, WerewolfRole.INSTANCE);
        if (!vampireEligible && !werewolfEligible) {
            clearDuelState();
            return;
        }
        if (!werewolfEligible) {
            endMoonDuel(level, Result.VAMPIRE_WIN);
            return;
        }
        if (!vampireEligible) {
            endMoonDuel(level, Result.WEREWOLF_WIN);
            return;
        }
        if (duelTimeRemaining <= 0) {
            endMoonDuel(level, Result.TIMEOUT);
        }
    }

    private void clearDuelistGlowing() {
        if (!(world instanceof ServerLevel level) || level.getServer() == null) {
            return;
        }
        if (vampireUUID != null) {
            ServerPlayer v = level.getServer().getPlayerList().getPlayer(vampireUUID);
            if (v != null) {
                v.removeEffect(MobEffects.GLOWING);
            }
        }
        if (werewolfUUID != null) {
            ServerPlayer w = level.getServer().getPlayerList().getPlayer(werewolfUUID);
            if (w != null) {
                w.removeEffect(MobEffects.GLOWING);
            }
        }
        WorldModifierComponent modifiers = WorldModifierComponent.KEY.get(level);
        if (modifiers != null && SEModifiers.FEATHER != null) {
            if (vampireUUID != null) {
                modifiers.removeModifier(vampireUUID, SEModifiers.FEATHER);
            }
            if (werewolfUUID != null) {
                modifiers.removeModifier(werewolfUUID, SEModifiers.FEATHER);
            }
        }
    }

    private void refreshWorldAudioFlags(ServerLevel level, SREGameWorldComponent game) {
        boolean nextCorruptCop = false;
        boolean foundSilencerPsycho = false;
        boolean foundOtherPsycho = false;
        for (ServerPlayer p : level.players()) {
            if (!PlayerParticipation.isActive(p)) {
                continue;
            }
            if (!nextCorruptCop
                    && com.habi.roleport.role.catalog.CorruptCopRole.INSTANCE != null
                    && game.isRole(p, com.habi.roleport.role.catalog.CorruptCopRole.INSTANCE)
                    && PortComponents.CORRUPT_COP.get(p).isCorruptCopMomentActive()) {
                nextCorruptCop = true;
            }
            var psycho = io.wifi.starrailexpress.cca.SREPlayerPsychoComponent.KEY.maybeGet(p).orElse(null);
            if (psycho != null && psycho.getPsychoTicks() > 0) {
                if (com.habi.roleport.role.catalog.SilencerRole.INSTANCE != null
                        && game.isRole(p, com.habi.roleport.role.catalog.SilencerRole.INSTANCE)) {
                    foundSilencerPsycho = true;
                } else {
                    foundOtherPsycho = true;
                }
            }
        }
        boolean nextOnlySilencer = foundSilencerPsycho && !foundOtherPsycho;
        if (nextCorruptCop != corruptCopMomentActive || nextOnlySilencer != onlySilencerPsychoActive) {
            corruptCopMomentActive = nextCorruptCop;
            onlySilencerPsychoActive = nextOnlySilencer;
            sync();
        }
    }

    private void clearDuelState() {
        clearDuelistGlowing();
        moonDuelActive = false;
        duelTimeRemaining = 0;
        vampireUUID = null;
        werewolfUUID = null;
        sync();
    }

    public void sync() {
        if (!world.isClientSide) {
            CompoundTag tag = new CompoundTag();
            writeToNbt(tag, world.registryAccess());
            RoleStateApi.instance().set(viewKey, null, world.dimension().location(), tag);
        }
    }

    public void readFromNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        moonDuelActive = tag.getBoolean("moonDuelActive");
        hasTriggered = tag.getBoolean("hasTriggered");
        duelTimeRemaining = tag.getInt("duelTimeRemaining");
        triggerThreshold = tag.getInt("triggerThreshold");
        initialized = tag.getBoolean("initialized");
        vampireUUID = tag.contains("vampireUUID") ? tag.getUUID("vampireUUID") : null;
        werewolfUUID = tag.contains("werewolfUUID") ? tag.getUUID("werewolfUUID") : null;
        corruptCopMomentActive = tag.getBoolean("corruptCopMomentActive");
        onlySilencerPsychoActive = tag.getBoolean("onlySilencerPsychoActive");
    }

    public void writeToNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        tag.putBoolean("moonDuelActive", moonDuelActive);
        tag.putBoolean("hasTriggered", hasTriggered);
        tag.putInt("duelTimeRemaining", duelTimeRemaining);
        tag.putInt("triggerThreshold", triggerThreshold);
        tag.putBoolean("initialized", initialized);
        if (vampireUUID != null) {
            tag.putUUID("vampireUUID", vampireUUID);
        }
        if (werewolfUUID != null) {
            tag.putUUID("werewolfUUID", werewolfUUID);
        }
        if (corruptCopMomentActive) {
            tag.putBoolean("corruptCopMomentActive", true);
        }
        if (onlySilencerPsychoActive) {
            tag.putBoolean("onlySilencerPsychoActive", true);
        }
    }
}
