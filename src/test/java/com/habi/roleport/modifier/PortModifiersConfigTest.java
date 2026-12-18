package com.habi.roleport.modifier;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PortModifiersConfigTest {
    @Test void retaliationIsAfterDeathAndBeforeRevival() {
        assertThrows(IllegalArgumentException.class, () -> new PortModifiersConfig(0));
        assertEquals(1, new PortModifiersConfig(1).modifierRevealDelayTicks());
        assertEquals(59, new PortModifiersConfig(59).modifierRevealDelayTicks());
        assertThrows(IllegalArgumentException.class, () -> new PortModifiersConfig(60));
    }
}
