package com.habi.roleport.role;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RoleCatalogIsolationTest {
    @Test
    void publishesOnlyOwnRolesAndKeepsWerewolfCompanionOnly() throws IOException {
        Path data = Path.of("src/main/resources/data");
        Path roles = data.resolve("habi_role_port/sre_roles");
        try (var files = Files.walk(data)) {
            var declarations = files.filter(file -> file.endsWith("sre_roles")).toList();
            assertEquals(java.util.List.of(roles), declarations);
        }
        try (var files = Files.list(roles)) {
            assertEquals(12, files.filter(file -> file.toString().endsWith(".json")).count());
        }
        var wolf = JsonParser.parseString(Files.readString(roles.resolve("werewolf.json"))).getAsJsonObject();
        assertEquals(0, wolf.getAsJsonObject("spawn").get("max_count").getAsInt());
    }
}
