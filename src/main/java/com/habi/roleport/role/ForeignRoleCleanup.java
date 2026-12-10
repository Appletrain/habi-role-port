package com.habi.roleport.role;

import com.habi.roleport.HabiRolePort;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * 清理任务书/角色表里的已知旧移植遗留命名空间 {@value #FOREIGN_NAMESPACE}。
 *
 * <p>仅拦截明确来源命名空间 {@code railrolesadapted}，绝不按通用 path 越界拦截上游
 * {@code starrailexpress} / {@code noellesroles}（如 {@code noellesroles:silencer}）或第三方扩展职业。</p>
 */
public final class ForeignRoleCleanup {
    /** 已知旧移植命名空间：整包剔除。 */
    public static final String FOREIGN_NAMESPACE = "railrolesadapted";

    private ForeignRoleCleanup() {}

    /** 是否应阻止该角色进入 {@link TMMRoles#ROLES}。 */
    public static boolean shouldBlockRegistration(SRERole role) {
        if (role == null) {
            return false;
        }
        return shouldBlockId(role.identifier());
    }

    public static boolean shouldBlockId(ResourceLocation id) {
        if (id == null) {
            return false;
        }
        return FOREIGN_NAMESPACE.equals(id.getNamespace());
    }

    /**
     * 从 {@link TMMRoles#ROLES} 移除 {@value #FOREIGN_NAMESPACE} 遗留项，并同步清理
     * {@link TMMRoles#COMPONENT_KEYS}。
     */
    public static List<ResourceLocation> stripFromRegistry() {
        List<ResourceLocation> removed = new ArrayList<>();
        Map<ResourceLocation, SRERole> roles = TMMRoles.ROLES;
        if (roles == null || roles.isEmpty()) {
            return removed;
        }

        Iterator<Map.Entry<ResourceLocation, SRERole>> it = roles.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<ResourceLocation, SRERole> e = it.next();
            ResourceLocation id = e.getKey();
            SRERole role = e.getValue();
            ResourceLocation roleId = role != null ? role.identifier() : id;
            if (shouldBlockId(id) || shouldBlockId(roleId)) {
                it.remove();
                removed.add(id != null ? id : roleId);
                try {
                    if (role != null && role.getComponentKey() != null) {
                        TMMRoles.COMPONENT_KEYS.remove(role.getComponentKey());
                    }
                } catch (RuntimeException ex) {
                    HabiRolePort.LOGGER.warn(
                            "[habi_role_port] failed to remove component key for legacy role {}",
                            roleId,
                            ex);
                }
            }
        }

        if (!removed.isEmpty()) {
            HabiRolePort.LOGGER.info(
                    "[habi_role_port] stripped {} legacy role(s) from TMMRoles: {}",
                    removed.size(),
                    removed);
        }
        return removed;
    }
}
