package com.habi.roleport.role.component;

import com.habi.roleport.HabiRolePort;
import com.habi.roleport.role.component.ant_man.AntManPlayerComponent;
import com.habi.roleport.role.component.blood_servant.BloodServantPlayerComponent;
import com.habi.roleport.role.component.corrupt_cop.CorruptCopPlayerComponent;
import com.habi.roleport.role.component.dreamer.DreamerPlayerComponent;
import com.habi.roleport.role.component.instant_killer.InstantKillerPlayerComponent;
import com.habi.roleport.role.component.kidnapper.KidnapperPlayerComponent;
import com.habi.roleport.role.component.shadow_guard.ShadowGuardPlayerComponent;
import com.habi.roleport.role.component.silencer.SilencerPlayerComponent;
import com.habi.roleport.role.component.taotie.SwallowedPlayerComponent;
import com.habi.roleport.role.component.taotie.TaotiePlayerComponent;
import com.habi.roleport.role.component.vampire.VampirePlayerComponent;
import com.habi.roleport.role.component.werewolf.WerewolfPlayerComponent;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import io.wifi.starrailexpress.api.RoleComponent;
import net.minecraft.world.entity.player.Player;
import org.ladysnake.cca.api.v3.component.sync.AutoSyncedComponent;
import org.ladysnake.cca.api.v3.component.ComponentKey;
import org.ladysnake.cca.api.v3.component.ComponentRegistry;
import org.ladysnake.cca.api.v3.entity.EntityComponentFactoryRegistry;
import org.ladysnake.cca.api.v3.entity.EntityComponentInitializer;
import org.ladysnake.cca.api.v3.entity.RespawnCopyStrategy;

/** CCA keys for fully custom ported roles. */
public final class PortComponents implements EntityComponentInitializer {
    public static final ComponentKey<ShadowGuardPlayerComponent> SHADOW_GUARD =
            ComponentRegistry.getOrCreate(HabiRolePort.id("shadow_guard"), ShadowGuardPlayerComponent.class);
    public static final ComponentKey<VampirePlayerComponent> VAMPIRE =
            ComponentRegistry.getOrCreate(HabiRolePort.id("vampire"), VampirePlayerComponent.class);
    public static final ComponentKey<WerewolfPlayerComponent> WEREWOLF =
            ComponentRegistry.getOrCreate(HabiRolePort.id("werewolf"), WerewolfPlayerComponent.class);
    public static final ComponentKey<SilencerPlayerComponent> SILENCER =
            ComponentRegistry.getOrCreate(HabiRolePort.id("port_silencer"), SilencerPlayerComponent.class);
    public static final ComponentKey<KidnapperPlayerComponent> KIDNAPPER =
            ComponentRegistry.getOrCreate(HabiRolePort.id("kidnapper"), KidnapperPlayerComponent.class);
    public static final ComponentKey<InstantKillerPlayerComponent> INSTANT_KILLER =
            ComponentRegistry.getOrCreate(HabiRolePort.id("instant_killer"), InstantKillerPlayerComponent.class);
    public static final ComponentKey<CorruptCopPlayerComponent> CORRUPT_COP =
            ComponentRegistry.getOrCreate(HabiRolePort.id("corrupt_cop"), CorruptCopPlayerComponent.class);
    public static final ComponentKey<AntManPlayerComponent> ANT_MAN =
            ComponentRegistry.getOrCreate(HabiRolePort.id("ant_man"), AntManPlayerComponent.class);
    public static final ComponentKey<DreamerPlayerComponent> DREAMER =
            ComponentRegistry.getOrCreate(HabiRolePort.id("dreamer"), DreamerPlayerComponent.class);
    public static final ComponentKey<TaotiePlayerComponent> TAOTIE =
            ComponentRegistry.getOrCreate(HabiRolePort.id("taotie"), TaotiePlayerComponent.class);
    public static final ComponentKey<SwallowedPlayerComponent> SWALLOWED =
            ComponentRegistry.getOrCreate(HabiRolePort.id("swallowed"), SwallowedPlayerComponent.class);
    public static final ComponentKey<BloodServantPlayerComponent> BLOOD_SERVANT =
            ComponentRegistry.getOrCreate(HabiRolePort.id("blood_servant"), BloodServantPlayerComponent.class);

    private record DeferredTarget(ComponentKey<?> key, UUID playerId) {}

    private static final ThreadLocal<DeferredTarget> DEFERRED_CLEAR = new ThreadLocal<>();

    public static <C extends AutoSyncedComponent> void sync(ComponentKey<C> key, Player player) {
        if (player == null || player.level().isClientSide) {
            return;
        }
        DeferredTarget deferred = DEFERRED_CLEAR.get();
        if (deferred != null && deferred.key() == key && deferred.playerId().equals(player.getUUID())) {
            return;
        }
        key.sync(player);
    }

    public static <C extends AutoSyncedComponent> void clearAndSyncIfChanged(
            ComponentKey<C> key, Player player, Runnable clearAction) {
        if (player.level().isClientSide) {
            clearAction.run();
            return;
        }
        C comp = key.get(player);
        CompoundTag before = new CompoundTag();
        if (comp instanceof RoleComponent rc) { rc.writeToSyncNbt(before, player.registryAccess()); } else { comp.writeToNbt(before, player.registryAccess()); }
        DeferredTarget prev = DEFERRED_CLEAR.get();
        DEFERRED_CLEAR.set(new DeferredTarget(key, player.getUUID()));
        try {
            clearAction.run();
        } finally {
            DEFERRED_CLEAR.set(prev);
        }
        CompoundTag after = new CompoundTag();
        if (comp instanceof RoleComponent rc) { rc.writeToSyncNbt(after, player.registryAccess()); } else { comp.writeToNbt(after, player.registryAccess()); }
        if (!before.equals(after)) {
            key.sync(player);
        }
    }

    @Override
    public void registerEntityComponentFactories(EntityComponentFactoryRegistry registry) {
        registry.beginRegistration(Player.class, SHADOW_GUARD)
                .respawnStrategy(RespawnCopyStrategy.NEVER_COPY)
                .end(ShadowGuardPlayerComponent::new);
        registry.beginRegistration(Player.class, VAMPIRE)
                .respawnStrategy(RespawnCopyStrategy.NEVER_COPY)
                .end(VampirePlayerComponent::new);
        registry.beginRegistration(Player.class, WEREWOLF)
                .respawnStrategy(RespawnCopyStrategy.NEVER_COPY)
                .end(WerewolfPlayerComponent::new);
        registry.beginRegistration(Player.class, SILENCER)
                .respawnStrategy(RespawnCopyStrategy.NEVER_COPY)
                .end(SilencerPlayerComponent::new);
        registry.beginRegistration(Player.class, KIDNAPPER)
                .respawnStrategy(RespawnCopyStrategy.NEVER_COPY)
                .end(KidnapperPlayerComponent::new);
        registry.beginRegistration(Player.class, INSTANT_KILLER)
                .respawnStrategy(RespawnCopyStrategy.NEVER_COPY)
                .end(InstantKillerPlayerComponent::new);
        registry.beginRegistration(Player.class, CORRUPT_COP)
                .respawnStrategy(RespawnCopyStrategy.NEVER_COPY)
                .end(CorruptCopPlayerComponent::new);
        registry.beginRegistration(Player.class, ANT_MAN)
                .respawnStrategy(RespawnCopyStrategy.NEVER_COPY)
                .end(AntManPlayerComponent::new);
        registry.beginRegistration(Player.class, DREAMER)
                .respawnStrategy(RespawnCopyStrategy.NEVER_COPY)
                .end(DreamerPlayerComponent::new);
        registry.beginRegistration(Player.class, TAOTIE)
                .respawnStrategy(RespawnCopyStrategy.NEVER_COPY)
                .end(TaotiePlayerComponent::new);
        registry.beginRegistration(Player.class, SWALLOWED)
                .respawnStrategy(RespawnCopyStrategy.NEVER_COPY)
                .end(SwallowedPlayerComponent::new);
        registry.beginRegistration(Player.class, BLOOD_SERVANT)
                .respawnStrategy(RespawnCopyStrategy.NEVER_COPY)
                .end(BloodServantPlayerComponent::new);
    }
}
