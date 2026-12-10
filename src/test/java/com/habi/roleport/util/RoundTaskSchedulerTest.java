package com.habi.roleport.util;

import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RoundTaskSchedulerTest {
    private static final ResourceKey<Level> DIM_A = ResourceKey.create(
            ResourceKey.createRegistryKey(ResourceLocation.fromNamespaceAndPath("minecraft", "dimension")),
            ResourceLocation.fromNamespaceAndPath("habi_role_port", "dim_a"));
    private static final ResourceKey<Level> DIM_B = ResourceKey.create(
            ResourceKey.createRegistryKey(ResourceLocation.fromNamespaceAndPath("minecraft", "dimension")),
            ResourceLocation.fromNamespaceAndPath("habi_role_port", "dim_b"));

    @Test
    void runsTaskOnExactDueTick() {
        RoundTaskScheduler scheduler = new RoundTaskScheduler();
        AtomicInteger runs = new AtomicInteger(0);

        scheduler.schedule(100L, 5, DIM_A, runs::incrementAndGet);
        assertEquals(1, scheduler.pendingCount());

        scheduler.tick(104L, dim -> dim.equals(DIM_A));
        assertEquals(0, runs.get());
        assertEquals(1, scheduler.pendingCount());

        scheduler.tick(105L, dim -> dim.equals(DIM_A));
        assertEquals(1, runs.get());
        assertEquals(0, scheduler.pendingCount());
    }

    @Test
    void advanceRoundCancelsStaleGenerationTasks() {
        RoundTaskScheduler scheduler = new RoundTaskScheduler();
        AtomicInteger oldRuns = new AtomicInteger(0);
        AtomicInteger newRuns = new AtomicInteger(0);

        long gen0 = scheduler.currentGeneration();
        scheduler.schedule(10L, 20, DIM_A, oldRuns::incrementAndGet);
        assertEquals(0L, gen0);

        scheduler.advanceRound();
        assertEquals(1L, scheduler.currentGeneration());
        assertEquals(0, scheduler.pendingCount());

        scheduler.schedule(15L, 5, DIM_A, newRuns::incrementAndGet);
        scheduler.tick(50L, dim -> true);

        assertEquals(0, oldRuns.get());
        assertEquals(1, newRuns.get());
    }

    @Test
    void skipsTaskWhenDimensionNotRunning() {
        RoundTaskScheduler scheduler = new RoundTaskScheduler();
        List<String> executed = new ArrayList<>();

        scheduler.schedule(1L, 3, DIM_A, () -> executed.add("A"));
        scheduler.schedule(1L, 3, DIM_B, () -> executed.add("B"));

        scheduler.tick(10L, dim -> dim.equals(DIM_B));

        assertEquals(List.of("B"), executed);
        assertEquals(0, scheduler.pendingCount());
    }

    @Test
    void enforcesMinimumDelayOfOneTick() {
        RoundTaskScheduler scheduler = new RoundTaskScheduler();
        AtomicInteger runs = new AtomicInteger(0);

        scheduler.schedule(50L, 0, DIM_A, runs::incrementAndGet);
        scheduler.tick(50L, dim -> true);
        assertEquals(0, runs.get());

        scheduler.tick(51L, dim -> true);
        assertEquals(1, runs.get());
    }
}
