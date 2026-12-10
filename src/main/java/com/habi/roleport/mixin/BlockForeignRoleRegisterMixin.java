package com.habi.roleport.mixin;

import com.habi.roleport.HabiRolePort;
import com.habi.roleport.role.ForeignRoleCleanup;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 拦截 {@link TMMRoles#registerRole(SRERole)}，仅阻止 {@code railrolesadapted} 旧移植遗留命名空间，
 * 并记录清晰日志，不干涉宿主 {@code noellesroles} 或第三方模组职业。
 */
@Mixin(value = TMMRoles.class, remap = false)
public class BlockForeignRoleRegisterMixin {
    @Inject(
            method = "registerRole(Lio/wifi/starrailexpress/api/SRERole;)Lio/wifi/starrailexpress/api/SRERole;",
            at = @At("HEAD"),
            cancellable = true,
            remap = false)
    private static void habi$blockForeignRoles(SRERole role, CallbackInfoReturnable<SRERole> cir) {
        if (ForeignRoleCleanup.shouldBlockRegistration(role)) {
            HabiRolePort.LOGGER.info(
                    "[habi_role_port] blocked legacy duplicate role registration: {}",
                    role.identifier());
            cir.setReturnValue(role);
        }
    }
}
