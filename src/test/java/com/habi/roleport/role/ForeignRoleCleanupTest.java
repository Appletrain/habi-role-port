package com.habi.roleport.role;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ForeignRoleCleanupTest {
    @Test
    void blocksOnlyForeignLegacyNamespace() {
        assertTrue(ForeignRoleCleanup.shouldBlockId(
                ResourceLocation.fromNamespaceAndPath("railrolesadapted", "silencer")));
        assertTrue(ForeignRoleCleanup.shouldBlockId(
                ResourceLocation.fromNamespaceAndPath("railrolesadapted", "custom_any")));

        assertFalse(ForeignRoleCleanup.shouldBlockId(
                ResourceLocation.fromNamespaceAndPath("noellesroles", "silencer")));
        assertFalse(ForeignRoleCleanup.shouldBlockId(
                ResourceLocation.fromNamespaceAndPath("habi_role_port", "port_silencer")));
        assertFalse(ForeignRoleCleanup.shouldBlockId(
                ResourceLocation.fromNamespaceAndPath("starrailexpress", "civilian")));
        assertFalse(ForeignRoleCleanup.shouldBlockId(null));
        assertFalse(ForeignRoleCleanup.shouldBlockRegistration(null));
    }
}
