package com.habi.roleport.role;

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

/**
 * Registers fully custom ported roles into {@link io.wifi.starrailexpress.api.TMMRoles}.
 * Modified-vanilla roles are left to upstream (noellesroles / bouns).
 *
 * <p>自定义职业 id 一律 {@code habi_role_port:<path>}。若其它模组
 * （如 {@code railrolesadapted}）注册了同 path，会在任务书出现双份——见
 * {@link ForeignRoleCleanup}。
 */
public final class PortRoles {
    private PortRoles() {}

    public static void init() {
        // 先清一遍：应对比我们更早加载的外来模组
        ForeignRoleCleanup.stripFromRegistry();

        ShadowGuardRole.register();
        AnglerRole.register();
        InstantKillerRole.register();
        AntManRole.register();
        DreamerRole.register();
        VampireRole.register();
        WerewolfRole.register();
        // 范海辛只作为德古拉的绑定职业出现（expandWithCompanionRoles 会自动生成）。
        // 必须把随机池上限设为 0：否则范海辛既可能被平民池独立选中，又会被绑定展开再加一个，
        // 导致一局出现两个范海辛。德古拉仍走中立池（默认上限 1）。
        org.agmas.harpymodloader.Harpymodloader.setRoleMaximum(
                WerewolfRole.INSTANCE.getIdentifier(), 0);
        // 德古拉与范海辛：绑定出现（companion/occupation），不是互斥 opposing
        // addTwoWayOpposingRole 会走 removeOpposingJobs，反而让两者不能同局
        if (VampireRole.INSTANCE != null && WerewolfRole.INSTANCE != null) {
            org.agmas.harpymodloader.modded_murder.RoleAssignmentManager.addOccupationRole(
                    VampireRole.INSTANCE, WerewolfRole.INSTANCE);
        }
        BloodServantRole.register();
        CorruptCopRole.register();
        SilencerRole.register();
        KidnapperRole.register();
        TaotieRole.register();

        // 再清：应对已写入 map 的重复项；之后加载的外来注册靠 mixin 拦截
        ForeignRoleCleanup.stripFromRegistry();

        PortRoleEvents.register();
    }
}
