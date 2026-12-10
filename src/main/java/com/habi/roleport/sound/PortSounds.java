package com.habi.roleport.sound;

import com.habi.roleport.HabiRolePort;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;

/** Sound registrations for state-driven background music. */
public final class PortSounds {
    public static final SoundEvent CORRUPT_COP_MOMENT_MUSIC =
            SoundEvent.createVariableRangeEvent(HabiRolePort.id("corrupt_cop_moment_music"));
    public static final SoundEvent MOON_DUEL_MUSIC =
            SoundEvent.createVariableRangeEvent(HabiRolePort.id("moon_duel_music"));

    private PortSounds() {}

    public static void register() {
        Registry.register(
                BuiltInRegistries.SOUND_EVENT,
                HabiRolePort.id("corrupt_cop_moment_music"),
                CORRUPT_COP_MOMENT_MUSIC);
        Registry.register(BuiltInRegistries.SOUND_EVENT, HabiRolePort.id("moon_duel_music"), MOON_DUEL_MUSIC);
    }
}
