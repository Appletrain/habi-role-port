package com.habi.roleport;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResourceAndTranslationTest {
    private static final Pattern PLACEHOLDER = Pattern.compile("%(?:\\d+\\$)?[sd]");
    private static final String MOJIBAKE_CHARS = "蠑蜷蛻諱蜈臥蟷蝗謌諤譏髢隲閧髟驍頑隸";

    @Test
    void langFilesHaveMatchingKeysPlaceholdersAndCleanFormatting() throws IOException {
        JsonObject zh = readJson(Path.of("src/main/resources/assets/habi_role_port/lang/zh_cn.json"));
        JsonObject en = readJson(Path.of("src/main/resources/assets/habi_role_port/lang/en_us.json"));

        assertEquals(zh.keySet(), en.keySet(), "zh_cn and en_us key sets must match");

        for (Map.Entry<String, JsonElement> entry : zh.entrySet()) {
            String key = entry.getKey();
            String zhVal = entry.getValue().getAsString();
            String enVal = en.get(key).getAsString();

            assertFalse(zhVal.contains("\\n"), () -> "Double-escaped newline in zh_cn: " + key);
            assertFalse(enVal.contains("\\n"), () -> "Double-escaped newline in en_us: " + key);
            for (int i = 0; i < MOJIBAKE_CHARS.length(); i++) {
                char bad = MOJIBAKE_CHARS.charAt(i);
                assertFalse(zhVal.indexOf(bad) >= 0, () -> "Suspected mojibake in zh_cn: " + key);
            }

            assertEquals(
                    placeholders(zhVal),
                    placeholders(enVal),
                    () -> "Placeholder mismatch for key: " + key);
        }
    }

    @Test
    void roleBootstrapIsTheOnlyRoleEntrypoint() throws IOException {
        JsonObject manifest = readJson(Path.of("src/main/resources/fabric.mod.json"));
        assertFalse(manifest.has("mixins"));
        var entrypoints = manifest.getAsJsonObject("entrypoints");
        assertEquals(java.util.Set.of("sre:role_bootstrap", "sre:role_client_bootstrap"),
                entrypoints.keySet().stream().filter(key -> key.contains("role"))
                        .collect(java.util.stream.Collectors.toSet()));
        assertEquals(1, entrypoints.getAsJsonArray("sre:role_bootstrap").size());
        assertEquals("com.habi.roleport.HabiRolePortClient",
                entrypoints.getAsJsonArray("sre:role_client_bootstrap").get(0).getAsString());
        assertFalse(Files.exists(Path.of("src/main/resources/habi_role_port.mixins.json")));

        String modJsonText = Files.readString(Path.of("src/main/resources/fabric.mod.json"), StandardCharsets.UTF_8);
        assertFalse(modJsonText.contains("HabiRolePortV2"));
        assertTrue(modJsonText.contains("\"wathe\""));
    }

    private static JsonObject readJson(Path path) throws IOException {
        byte[] raw = Files.readAllBytes(path);
        assertFalse(
                raw.length >= 3
                        && raw[0] == (byte) 0xEF
                        && raw[1] == (byte) 0xBB
                        && raw[2] == (byte) 0xBF,
                () -> "Unexpected UTF-8 BOM in " + path);
        return JsonParser.parseString(new String(raw, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static List<String> placeholders(String input) {
        List<String> list = new ArrayList<>();
        Matcher m = PLACEHOLDER.matcher(input);
        while (m.find()) {
            list.add(m.group());
        }
        return list;
    }
}
