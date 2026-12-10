package com.habi.roleport.role.event;

/**
 * 追踪当前是否处于 {@code GameMode.killPlayer(..., forceKill = true)} 强杀上下文，
 * 用于阻止 {@code AfterShieldAllowPlayerDeath*} 监听器在强杀路径下触发不可逆副作用。
 */
public final class ForceKillContext {
    private static final ThreadLocal<Integer> FORCED_DEPTH = ThreadLocal.withInitial(() -> 0);

    private ForceKillContext() {}

    public static void enter(boolean forced) {
        if (forced) {
            FORCED_DEPTH.set(FORCED_DEPTH.get() + 1);
        }
    }

    public static void exit(boolean forced) {
        if (!forced) {
            return;
        }
        int next = FORCED_DEPTH.get() - 1;
        if (next <= 0) {
            FORCED_DEPTH.remove();
        } else {
            FORCED_DEPTH.set(next);
        }
    }

    public static boolean isForced() {
        return FORCED_DEPTH.get() > 0;
    }
}
