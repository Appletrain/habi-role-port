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
import com.habitrain.core.api.role.v3.RoleBindings;
import com.habitrain.core.api.role.v3.RoleKey;
import com.habitrain.core.api.role.v3.state.RoleStateSpec;
import io.wifi.starrailexpress.api.RoleComponent;
import io.wifi.starrailexpress.api.SparseRoleSlotKey;
import java.util.List;
import net.minecraft.world.entity.player.Player;

/** The Core schemas and SRE sparse slots share one ID and value type. Only SRE owns ticks and sync. */
public final class PortComponents {
    private PortComponents() {}

    public static final SparseRoleSlotKey<ShadowGuardPlayerComponent> SHADOW_GUARD =
            SparseRoleSlotKey.getOrCreate(HabiRolePort.id("shadow_guard"), ShadowGuardPlayerComponent.class, ShadowGuardPlayerComponent::new);
    public static final SparseRoleSlotKey<VampirePlayerComponent> VAMPIRE =
            SparseRoleSlotKey.getOrCreate(HabiRolePort.id("vampire"), VampirePlayerComponent.class, VampirePlayerComponent::new);
    public static final SparseRoleSlotKey<WerewolfPlayerComponent> WEREWOLF =
            SparseRoleSlotKey.getOrCreate(HabiRolePort.id("werewolf"), WerewolfPlayerComponent.class, WerewolfPlayerComponent::new);
    public static final SparseRoleSlotKey<SilencerPlayerComponent> SILENCER =
            SparseRoleSlotKey.getOrCreate(HabiRolePort.id("port_silencer"), SilencerPlayerComponent.class, SilencerPlayerComponent::new);
    public static final SparseRoleSlotKey<KidnapperPlayerComponent> KIDNAPPER =
            SparseRoleSlotKey.getOrCreate(HabiRolePort.id("kidnapper"), KidnapperPlayerComponent.class, KidnapperPlayerComponent::new);
    public static final SparseRoleSlotKey<InstantKillerPlayerComponent> INSTANT_KILLER =
            SparseRoleSlotKey.getOrCreate(HabiRolePort.id("instant_killer"), InstantKillerPlayerComponent.class, InstantKillerPlayerComponent::new);
    public static final SparseRoleSlotKey<CorruptCopPlayerComponent> CORRUPT_COP =
            SparseRoleSlotKey.getOrCreate(HabiRolePort.id("corrupt_cop"), CorruptCopPlayerComponent.class, CorruptCopPlayerComponent::new);
    public static final SparseRoleSlotKey<AntManPlayerComponent> ANT_MAN =
            SparseRoleSlotKey.getOrCreate(HabiRolePort.id("ant_man"), AntManPlayerComponent.class, AntManPlayerComponent::new);
    public static final SparseRoleSlotKey<DreamerPlayerComponent> DREAMER =
            SparseRoleSlotKey.getOrCreate(HabiRolePort.id("dreamer"), DreamerPlayerComponent.class, DreamerPlayerComponent::new);
    public static final SparseRoleSlotKey<TaotiePlayerComponent> TAOTIE =
            SparseRoleSlotKey.getOrCreate(HabiRolePort.id("taotie"), TaotiePlayerComponent.class, TaotiePlayerComponent::new);
    public static final SparseRoleSlotKey<SwallowedPlayerComponent> SWALLOWED =
            SparseRoleSlotKey.getOrCreate(HabiRolePort.id("swallowed"), SwallowedPlayerComponent.class, SwallowedPlayerComponent::new);
    public static final SparseRoleSlotKey<BloodServantPlayerComponent> BLOOD_SERVANT =
            SparseRoleSlotKey.getOrCreate(HabiRolePort.id("blood_servant"), BloodServantPlayerComponent.class, BloodServantPlayerComponent::new);

    private static final List<SparseRoleSlotKey<? extends RoleComponent>> SLOTS = List.of(
            SHADOW_GUARD, VAMPIRE, WEREWOLF, SILENCER, KIDNAPPER, INSTANT_KILLER,
            CORRUPT_COP, ANT_MAN, DREAMER, TAOTIE, SWALLOWED, BLOOD_SERVANT);

    public static void register(RoleBindings registrar) {
        for (var slot : SLOTS) {
            var owner = slot == SWALLOWED ? TAOTIE.getId() : slot.getId();
            registrar.state(RoleStateSpec.of(slot.getId(), slot.getComponentClass())
                    .role(RoleKey.of(owner)).build());
        }
    }

    public static boolean isSwallowed(Player player) {
        var state = SWALLOWED.peek(player);
        return state != null && state.isSwallowed();
    }

    public static void sync(SparseRoleSlotKey<?> key, Player player) {
        if (player != null && !player.level().isClientSide && key.peek(player) != null) key.sync(player);
    }

    public static void clear(Player player) {
        if (player != null && player.level() != null && !player.level().isClientSide) {
            SwallowedPlayerComponent.clearSwallowedTracking(player.getUUID());
        }
        for (var slot : SLOTS) {
            if (slot.peek(player) != null) slot.remove(player);
        }
    }
}
