package com.habi.roleport.role;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.habi.roleport.role.component.corrupt_cop.CorruptCopPlayerComponent;
import com.habi.roleport.role.component.dreamer.DreamerPlayerComponent;
import com.habi.roleport.role.component.instant_killer.InstantKillerPlayerComponent;
import com.habi.roleport.role.component.taotie.TaotieHandler;
import com.habi.roleport.role.shop.PortShops;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 角色核心玩法与数值契约测试（门禁 2）：
 * 锁定黑警（250 金常驻可开关消音器 + 全链路禁手铐）与饕餮（仅消化 +60s、零刀杀/语音组死代码）的关键不变量。
 */
class RoleContractsTest {

    @Test
    void taotieAddsSixtySecondsStrictlyOnDigestionOnly() {
        assertEquals(60 * 20, TaotieHandler.DIGESTION_TIME_BONUS_TICKS);
        assertEquals(1200, TaotieHandler.resolveEliminationTimeBonusTicks(TaotieHandler.DIGESTED_REASON));

        assertEquals(0, TaotieHandler.resolveEliminationTimeBonusTicks(
                ResourceLocation.fromNamespaceAndPath("starrailexpress", "knife_stab")));
        assertEquals(0, TaotieHandler.resolveEliminationTimeBonusTicks(
                ResourceLocation.fromNamespaceAndPath("starrailexpress", "revolver_shot")));
        assertEquals(0, TaotieHandler.resolveEliminationTimeBonusTicks(
                ResourceLocation.fromNamespaceAndPath("starrailexpress", "generic")));
        assertEquals(0, TaotieHandler.resolveEliminationTimeBonusTicks(null));
    }

    @Test
    void corruptCopSuppressorIsPermanentToggleWithoutShotConsumption() {
        assertEquals(250, PortShops.CORRUPT_COP_SUPPRESSOR_PRICE);

        CorruptCopPlayerComponent comp = new CorruptCopPlayerComponent(null);
        assertFalse(comp.isSuppressorOwned());
        assertFalse(comp.isSuppressorEquipped());
        assertFalse(comp.isSuppressorActive());
        assertFalse(comp.toggleSuppressor(), "Cannot toggle suppressor before purchasing");

        assertTrue(comp.purchaseSuppressor(), "First purchase must succeed");
        assertTrue(comp.isSuppressorOwned());
        assertTrue(comp.isSuppressorEquipped());
        assertTrue(comp.isSuppressorActive());
        assertFalse(comp.purchaseSuppressor(), "Permanent suppressor cannot be purchased twice");

        assertTrue(comp.toggleSuppressor(), "Unequipping must succeed while preserving ownership");
        assertTrue(comp.isSuppressorOwned());
        assertFalse(comp.isSuppressorEquipped());
        assertFalse(comp.isSuppressorActive());

        assertTrue(comp.toggleSuppressor(), "Re-equipping must succeed for free");
        assertTrue(comp.isSuppressorOwned());
        assertTrue(comp.isSuppressorEquipped());
        assertTrue(comp.isSuppressorActive());

        CompoundTag nbt = new CompoundTag();
        comp.writeToNbt(nbt, null);
        CorruptCopPlayerComponent restored = new CorruptCopPlayerComponent(null);
        restored.readFromNbt(nbt, null);
        assertTrue(restored.isSuppressorOwned());
        assertTrue(restored.isSuppressorEquipped());

        comp.init();
        assertFalse(comp.isSuppressorOwned());
        assertFalse(comp.isSuppressorEquipped());
    }

    @Test
    void corruptCopHandcuffBanAndMixinHygieneHold() throws IOException {
        String shops = Files.readString(
                Path.of("src/main/java/com/habi/roleport/role/shop/PortShops.java"), StandardCharsets.UTF_8);
        int start = shops.indexOf("public static List<ShopEntry> corruptCop()");
        int end = shops.indexOf("public static List<ShopEntry> taotie()");
        assertTrue(start > 0 && end > start);
        String corruptCopShopBody = shops.substring(start, end);
        assertFalse(corruptCopShopBody.contains("HANDCUFFS"),
                "Corrupt Cop shop must not sell handcuffs");

        String events = Files.readString(
                Path.of("src/main/java/com/habi/roleport/role/event/CorruptCopEventHandler.java"), StandardCharsets.UTF_8);
        assertFalse(events.contains("HandCuffsItem") || events.toLowerCase().contains("handcuffremoval"),
                "CorruptCopEventHandler must not allow removing handcuffs into Corrupt Cop inventory");

        String roleSrc = Files.readString(
                Path.of("src/main/java/com/habi/roleport/role/catalog/CorruptCopRole.java"), StandardCharsets.UTF_8);
        assertTrue(roleSrc.contains("cantPickupItem") && roleSrc.contains("HANDCUFFS"),
                "CorruptCopRole must block picking up handcuffs");

        String mixinsJson = Files.readString(
                Path.of("src/main/resources/habi_role_port.mixins.json"), StandardCharsets.UTF_8);
        var mixins = JsonParser.parseString(mixinsJson).getAsJsonObject();
        assertEquals(1, mixins.getAsJsonArray("mixins").size());
        assertEquals("AnglerFishingMixin", mixins.getAsJsonArray("mixins").get(0).getAsString());
        assertFalse(mixins.has("client"));
        String manifest = Files.readString(Path.of("src/main/resources/fabric.mod.json"));
        assertFalse(manifest.contains("cardinal-components"));
        assertTrue(manifest.contains("habitrain:role_extensions"));
        String rules = Files.readString(Path.of("src/main/java/com/habi/roleport/role/PortRoleRules.java"));
        assertTrue(rules.contains("ALLOW_HANDCUFFS.register"));
        assertTrue(rules.contains("item == TMMItems.CROWBAR && active(player, CorruptCopRole.INSTANCE) ? 10 * 20"));
        assertTrue(rules.contains("BEFORE_GUN_FIRE.register"));
        assertTrue(rules.contains("withSuppressedAudioAndVisuals()"));
    }

    @Test
    void silencedMoodCannotRecoverAndLossIsDoubled() {
        assertEquals(0f, PortRoleRules.silencedMood(0f, 1f));
        assertEquals(0f, PortRoleRules.silencedMood(0.25f, 0.25f));
        assertEquals(0f, PortRoleRules.silencedMood(0.5f, -0.5f));
        assertEquals(0.25f, PortRoleRules.silencedMood(0.75f, 0.5f));
    }

    @Test
    void taotieDeadCodeAndMisleadingLangKeysAreCleaned() throws IOException {
        String taotieComp = Files.readString(
                Path.of("src/main/java/com/habi/roleport/role/component/taotie/TaotiePlayerComponent.java"),
                StandardCharsets.UTF_8);
        assertFalse(taotieComp.contains("VOICE_GROUP_BONUS_TICKS"));
        assertFalse(taotieComp.contains("checkVoiceGroupSize"));
        assertFalse(taotieComp.contains("TrainVoicePlugin"));

        String taotieHandler = Files.readString(
                Path.of("src/main/java/com/habi/roleport/role/component/taotie/TaotieHandler.java"),
                StandardCharsets.UTF_8);
        assertFalse(taotieHandler.contains("eliminated.knife"));
        assertFalse(taotieHandler.contains("eliminated.direct"));

        List<String> deadKeys = List.of(
                "message.habi_role_port.taotie.eliminated.direct",
                "message.habi_role_port.taotie.eliminated.knife",
                "message.habi_role_port.taotie.not_adventure_mode",
                "message.habi_role_port.taotie.not_alive",
                "message.habi_role_port.taotie.player_removed",
                "message.habi_role_port.taotie.voice_group_reduced",
                "message.habi_role_port.taotie.voice_group_time_added");

        for (String langFile : List.of("zh_cn.json", "en_us.json")) {
            JsonObject json = JsonParser.parseString(Files.readString(
                    Path.of("src/main/resources/assets/habi_role_port/lang/" + langFile),
                    StandardCharsets.UTF_8)).getAsJsonObject();
            for (String dead : deadKeys) {
                assertFalse(json.has(dead), langFile + " must not keep dead Taotie key: " + dead);
            }
            String taotieInfo = json.get("info.screen.roleid.taotie").getAsString();
            assertTrue(taotieInfo.contains("60"), langFile + " Taotie intro must document +60s digestion bonus");
            assertFalse(taotieInfo.contains("增加30秒")
                            || taotieInfo.contains("by 30 seconds")
                            || taotieInfo.contains("用刀")
                            || taotieInfo.toLowerCase().contains("knife"),
                    langFile + " Taotie intro must not state stale +30s or knife-kill bonus");
            String corruptCopInfo = json.get("info.screen.roleid.corrupt_cop").getAsString();
            assertTrue(corruptCopInfo.contains("250"), langFile + " Corrupt Cop intro must state 250g suppressor");
        }
    }

    @Test
    void v430GameplayContractsAndRuntimeBugGuardsHold() throws IOException {
        // 1) 瞬杀者：50g/次，初始 3 次，每击杀 2 人 +1 次，无 1s 锁视角；兼容训练场 isGameRunning 且不静默吞包
        assertEquals(3, InstantKillerPlayerComponent.MAX_USES);
        assertEquals(50, InstantKillerPlayerComponent.COST_PER_USE);
        assertEquals(2, InstantKillerPlayerComponent.KILLS_PER_EXTRA_USE);
        InstantKillerPlayerComponent ikInstance = new InstantKillerPlayerComponent(null);
        assertEquals(3, ikInstance.getRemainingUses());
        ikInstance.addKill();
        assertEquals(3, ikInstance.getRemainingUses());
        ikInstance.addKill();
        assertEquals(4, ikInstance.getRemainingUses());

        String ikComp = Files.readString(
                Path.of("src/main/java/com/habi/roleport/role/component/instant_killer/InstantKillerPlayerComponent.java"),
                StandardCharsets.UTF_8);
        assertFalse(ikComp.contains("LOCK_VIEW_TICKS") || ikComp.contains("lockViewTicks"),
                "InstantKillerPlayerComponent must not lock camera for 1s after blink");
        assertTrue(ikComp.contains("GameUtils.isGameRunning("),
                "InstantKillerPlayerComponent must use GameUtils.isGameRunning so simulated/training matches work");
        assertTrue(ikComp.contains("serverPlayer.closeContainer()"),
                "InstantKillerPlayerComponent should close inventory after successful blink");

        String packets = Files.readString(
                Path.of("src/main/java/com/habi/roleport/net/PortPackets.java"),
                StandardCharsets.UTF_8);
        int ikHandlerStart = packets.indexOf("handleInstantKillerSelect(");
        assertTrue(ikHandlerStart > 0);
        String ikHandlerBody = packets.substring(ikHandlerStart);
        assertTrue(ikHandlerBody.contains("GameUtils.isGameRunning("),
                "handleInstantKillerSelect must check GameUtils.isGameRunning");
        assertTrue(ikHandlerBody.contains("message.habi_role_port.instant_killer.target_invalid"),
                "handleInstantKillerSelect must provide player feedback when target is blocked");

        // 2) 梦者：商店含随机护盾 + 清醒试剂 + 200g 痊愈试剂，7 格清醒试剂光环常驻
        assertEquals(7.0, DreamerPlayerComponent.POTION_AURA_RADIUS);
        assertEquals(40, DreamerPlayerComponent.POTION_AURA_INTERVAL_TICKS);
        assertEquals(200, PortShops.DREAMER_HEALING_REAGENT_PRICE);
        String shops = Files.readString(
                Path.of("src/main/java/com/habi/roleport/role/shop/PortShops.java"), StandardCharsets.UTF_8);
        assertTrue(shops.contains("healingReagent()") && shops.contains("item.habi_role_port.healing_reagent"),
                "Dreamer shop must include 200g healing reagent");

        // 3) 钓鱼佬：需等待鱼咬钩（nibble > 0）；木竿为 7 项纯辅助池，银竿含真刀/消防斧，金竿含短管霰弹枪
        String fishing = Files.readString(
                Path.of("src/main/java/com/habi/roleport/role/AnglerFishing.java"), StandardCharsets.UTF_8);
        assertTrue(fishing.contains("nibble <= 0"),
                "AnglerFishing must require vanilla nibble > 0 fish bite before awarding loot");
        assertFalse(fishing.contains("BUCKET_OF_H2SO4"), "Wooden rod must not drop sulfuric acid bucket");
        int defaultIdx = fishing.indexOf("default -> pick(");
        assertTrue(defaultIdx > 0);
        String woodenPool = fishing.substring(defaultIdx);
        assertFalse(woodenPool.contains("freshKnife") || woodenPool.contains("FIRE_AXE"),
                "Wooden rod pool must remain utility-only per v4.3.0");
        assertTrue(fishing.contains("SHORT_SHOTGUN") && fishing.contains("DIVING_HELMET"),
                "Angler pools must match v4.3.0 silver/golden tiers");

        // 4) 服务端权威本能透视与时刻状态同步注册校验
        String mainInit = Files.readString(
                Path.of("src/main/java/com/habi/roleport/HabiRolePort.java"), StandardCharsets.UTF_8);
        assertTrue(mainInit.contains("PortInstinctVisibility.register()"),
                "HabiRolePort must register server-side PortInstinctVisibility");

        // 5) P0 运行时守卫：初拥不使用 1.21.1 超高跳 JUMP 250，视线目标带 hasLineOfSight，胜利事件尊重起义军复活
        String vampireComp = Files.readString(
                Path.of("src/main/java/com/habi/roleport/role/component/vampire/VampirePlayerComponent.java"),
                StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//.*", "");
        assertFalse(vampireComp.contains("MobEffects.JUMP"),
                "Vampire Embrace must not use MobEffects.JUMP amplifier 250 in MC 1.21.1");
        assertTrue(vampireComp.contains("MOVE_BANED") && vampireComp.contains("USED_BANED"));

        String finders = Files.readString(
                Path.of("src/main/java/com/habi/roleport/role/event/PortTargetFinders.java"), StandardCharsets.UTF_8);
        assertTrue(finders.contains("hasLineOfSight"), "Target finders must enforce line-of-sight");

        String winEvents = Files.readString(
                Path.of("src/main/java/com/habi/roleport/role/event/PortWinEvents.java"), StandardCharsets.UTF_8);
        assertTrue(winEvents.contains("hasPendingInsurgentRevive") && winEvents.contains("AllowPlayerDevoured"));

        // 6) 翻译键完整性校验
        List<String> requiredKeys = List.of(
                "item.habi_role_port.healing_reagent",
                "message.habi_role_port.dreamer.healing_reagent_used",
                "message.habi_role_port.dreamer.healing_reagent_failed",
                "message.habi_role_port.dreamer.no_protected_player",
                "message.habi_role_port.instant_killer.extra_use_gained",
                "message.habi_role_port.instant_killer.kill_added");
        for (String langFile : List.of("zh_cn.json", "en_us.json")) {
            JsonObject json = JsonParser.parseString(Files.readString(
                    Path.of("src/main/resources/assets/habi_role_port/lang/" + langFile),
                    StandardCharsets.UTF_8)).getAsJsonObject();
            for (String required : requiredKeys) {
                assertTrue(json.has(required), langFile + " must define key: " + required);
            }
            assertTrue(json.get("hud.habi_role_port.instant_killer.player_selection").getAsString().contains("50"));
        }
    }
}
