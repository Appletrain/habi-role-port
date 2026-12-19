package com.habi.roleport.role;

import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.role.component.moon_duel.MoonDuelWorldComponent;
import com.habitrain.core.api.role.v3.RoleBehaviorBootstrap;
import com.habitrain.core.api.role.v3.RoleBindings;
import io.wifi.starrailexpress.api.SRERole;
import com.habitrain.core.api.role.v3.definition.RoleDefinition;
import com.habitrain.core.api.role.v3.definition.RolePresentation;
import com.habitrain.core.api.role.v3.definition.RoleFactionProfile;
import com.habitrain.core.api.role.v3.definition.RoleSpawnProfile;
import com.habitrain.core.api.role.v3.definition.RoleCompatibilityProfile;
import com.habi.roleport.role.catalog.AnglerRole;
import com.habi.roleport.role.catalog.AntManRole;
import com.habi.roleport.role.catalog.BloodServantRole;
import com.habi.roleport.role.catalog.CorruptCopRole;
import com.habi.roleport.role.catalog.DreamerRole;
import com.habi.roleport.role.catalog.InstantKillerRole;
import com.habi.roleport.role.catalog.KidnapperRole;
import com.habi.roleport.role.catalog.ShadowGuardRole;
import com.habi.roleport.role.catalog.SilencerRole;
import com.habi.roleport.role.catalog.TaotieRole;
import com.habi.roleport.role.catalog.VampireRole;
import com.habi.roleport.role.catalog.WerewolfRole;
import com.habi.roleport.role.event.PortRoleEvents;

/** Core owns the registration transaction. Install the callbacks after the complete catalog is available. */
public final class PortRoles implements RoleBehaviorBootstrap {
    @Override public boolean requiresClient() { return true; }

    @Override
    public void register(io.wifi.starrailexpress.api.registry.RoleBootstrap.Context context) {
        RoleBehaviorBootstrap.super.register(context);
        context.registerFishing(com.habi.roleport.HabiRolePort.id("angler_retrieve"), AnglerFishing::restrictedRod,
                action -> AnglerFishing.retrieve(action.hook(), action.rod(), action.nibble()));
    }

    @Override
    public void register(RoleBindings registrar) {
        PortComponents.register(registrar);
        MoonDuelWorldComponent.register(registrar);
        ShadowGuardRole.register(registrar);
        AnglerRole.register(registrar);
        InstantKillerRole.register(registrar);
        AntManRole.register(registrar);
        DreamerRole.register(registrar);
        VampireRole.register(registrar);
        WerewolfRole.register(registrar);
        BloodServantRole.register(registrar);
        CorruptCopRole.register(registrar);
        SilencerRole.register(registrar);
        KidnapperRole.register(registrar);
        TaotieRole.register(registrar);
    }

    /** Preserve the subclass callbacks as well as its declared faction and spawn defaults. */
    public static SRERole add(RoleBindings registrar, SRERole role) {
        return registrar.bind(RoleDefinition.builder(role.identifier())
                .presentation(RolePresentation.builder().color(role.getColor()).moodType(role.getMoodType()).build())
                .faction(RoleFactionProfile.builder().innocent(role.isInnocent()).killer(role.canUseKiller())
                        .neutral(role.isNeutrals()).build())
                .spawn(RoleSpawnProfile.builder().defaultMax(role.defaultMaxCount)
                        .enableChance(role.defaultEnableChance).needPlayerCount(role.defaultEnableNeedPlayerCount)
                        .maxPlayerCount(role.defaultEnableMaxPlayerCount).build())
                .compatibility(RoleCompatibilityProfile.builder().build())
                .maxSprintTime(Math.max(0, role.getMaxSprintTime())).canSeeTime(role.canSeeTime())
                .roleFactory(def -> role).build());
    }

    @Override
    public void onCommitted() {
        VampireRole.INSTANCE.addOccupationRoleOnce(WerewolfRole.INSTANCE);
        com.habi.roleport.role.event.PortInstinctVisibility.register();
        PortRoleRules.register();
        PortRoleEvents.register();
    }
}
