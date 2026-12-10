package com.habi.roleport.util;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Predicate;

/**
 * 服务端真实 tick 延迟队列（带对局递增版本号 roundGeneration）。
 *
 * <p>用于替代 {@code MinecraftServer.tell(TickTask)}（其在有富余 tick 时间时会 0 刻立即执行），
 * 并在跨局/停服时通过递增代数令牌自动作废所有未到期旧任务。</p>
 */
public final class RoundTaskScheduler {
    private static final class ScheduledEntry {
        final long generation;
        final long dueTick;
        final ResourceKey<Level> dimension;
        final Runnable action;

        ScheduledEntry(long generation, long dueTick, ResourceKey<Level> dimension, Runnable action) {
            this.generation = generation;
            this.dueTick = dueTick;
            this.dimension = dimension;
            this.action = action;
        }
    }

    private final AtomicLong roundGeneration = new AtomicLong(0L);
    private final List<ScheduledEntry> queue = new ArrayList<>();

    public long currentGeneration() {
        return roundGeneration.get();
    }

    /** 开启新一局或结束当前局时递增代数并清空待执行队列。 */
    public synchronized void advanceRound() {
        roundGeneration.incrementAndGet();
        queue.clear();
    }

    /** 调度一个至少延迟 1 tick 的任务，绑定当前对局代数与维度。 */
    public synchronized long schedule(
            long currentTick, int delayTicks, ResourceKey<Level> dimension, Runnable action) {
        Objects.requireNonNull(dimension, "dimension");
        Objects.requireNonNull(action, "action");
        int effectiveDelay = Math.max(1, delayTicks);
        long gen = roundGeneration.get();
        queue.add(new ScheduledEntry(gen, currentTick + effectiveDelay, dimension, action));
        return gen;
    }

    /** 推进一次服务端 tick，仅执行归属当前代数且维度仍在运行的到期任务。 */
    public void tick(long currentTick, Predicate<ResourceKey<Level>> isDimensionRunning) {
        Objects.requireNonNull(isDimensionRunning, "isDimensionRunning");
        long activeGen = roundGeneration.get();
        List<ScheduledEntry> due = null;
        synchronized (this) {
            if (queue.isEmpty()) {
                return;
            }
            due = new ArrayList<>();
            Iterator<ScheduledEntry> it = queue.iterator();
            while (it.hasNext()) {
                ScheduledEntry entry = it.next();
                if (entry.generation != activeGen) {
                    it.remove();
                } else if (entry.dueTick <= currentTick) {
                    it.remove();
                    due.add(entry);
                }
            }
        }
        for (ScheduledEntry entry : due) {
            if (entry.generation == roundGeneration.get() && isDimensionRunning.test(entry.dimension)) {
                entry.action.run();
            }
        }
    }

    public synchronized int pendingCount() {
        return queue.size();
    }
}
