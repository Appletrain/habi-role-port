package com.habi.roleport.modifier;

import com.habi.roleport.HabiRolePort;
import net.fabricmc.loader.api.FabricLoader;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Properties;

/** The insurgent reveal and retaliation run on the next tick by default. */
public record PortModifiersConfig(int modifierRevealDelayTicks) {
    static PortModifiersConfig load() {
        var file = FabricLoader.getInstance().getConfigDir().resolve("habi-role-port.properties");
        if (!Files.exists(file)) return new PortModifiersConfig(1);
        var properties = new Properties();
        try (var reader = Files.newBufferedReader(file)) {
            properties.load(reader);
            return new PortModifiersConfig(Integer.parseInt(properties.getProperty("modifierRevealDelayTicks", "1").trim()));
        } catch (IOException | IllegalArgumentException ex) {
            HabiRolePort.LOGGER.warn("Cannot read modifierRevealDelayTicks, using one tick", ex);
            return new PortModifiersConfig(1);
        }
    }

    public PortModifiersConfig {
        if (modifierRevealDelayTicks < 1 || modifierRevealDelayTicks >= 60) {
            throw new IllegalArgumentException("Reveal must precede the 60-tick insurgent revival");
        }
    }
}
