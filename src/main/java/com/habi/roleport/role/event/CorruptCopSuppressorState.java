package com.habi.roleport.role.event;

import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

/**
 * 黑警消音器跨 Mixin 线程上下文（替代原本直接写在 @Mixin 中的 public static 方法，避免 Sponge Mixin InvalidMixinException）。
 */
public final class CorruptCopSuppressorState {
    private static final ThreadLocal<ShotState> SHOT_STATE = new ThreadLocal<>();

    private CorruptCopSuppressorState() {}

    public static final class ShotState {
        public final UUID shooterId;
        public boolean suppressed;

        public ShotState(UUID shooterId) {
            this.shooterId = shooterId;
        }
    }

    public static void begin(UUID shooterId) {
        SHOT_STATE.remove();
        if (shooterId != null) {
            SHOT_STATE.set(new ShotState(shooterId));
        }
    }

    public static ShotState current() {
        return SHOT_STATE.get();
    }

    public static void clear() {
        SHOT_STATE.remove();
    }

    public static boolean isCurrentShotSuppressed(ServerPlayer shooter) {
        if (shooter == null) {
            return false;
        }
        ShotState state = SHOT_STATE.get();
        return state != null && state.suppressed && shooter.getUUID().equals(state.shooterId);
    }

    public static boolean isInGunShootReceive() {
        return SHOT_STATE.get() != null;
    }
}
