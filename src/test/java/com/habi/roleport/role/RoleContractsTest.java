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
 * 锁定黑警（150 金常驻可开关消音器 + 100 金手铐/空手摘取/可见对局时间）与饕餮（仅消化 +60s、零刀杀/语音组死代码）的关键不变量。
 */
class RoleContractsTest {

    @Test
    void temporaryInstinctChecksOwnerAndUnlockBeforeGrantingLightOrOutlines() throws IOException {
        Path root = Path.of("src/main/java/com/habi/roleport");
        String support = Files.readString(root.resolve("client/PortInstinctVisionSupport.java"));
        assertTrue(support.contains("RoleViewEvents.GRANT_INSTINCT.register(grant)"));
        assertTrue(support.contains("game.isRole(self, required)") && support.contains("PlayerParticipation.isActive(self)"));
        assertTrue(support.contains("!PortComponents.isSwallowed(self)") && support.contains("hasVision.test(self)"));
        assertTrue(support.contains("!enabled") && support.contains("!grant.active(self)"));
        for (String handler : List.of("CorruptCopInstinctVisionHandler", "VampireKillerVisionHandler")) {
            String source = Files.readString(root.resolve("client/" + handler + ".java"));
            assertTrue(source.contains(".peek(viewer)") && source.contains("state.hasInstinctVision()"));
        }
        assertTrue(Files.readString(root.resolve("role/catalog/BloodServantRole.java"))
                .contains(".setCanUseInstinctAndNightVision(true)"));
    }

    @Test
    void taotieSynchronizesCaptivityBeforeCameraModeWithoutChangingGlobalSurvival() throws IOException {
        Path root = Path.of("src/main/java/com/habi/roleport/role");
        String rules = Files.readString(root.resolve("PortRoleRules.java"));
        assertTrue(rules.contains("registerSwallowed(PortComponents::isSwallowed)"));
        assertFalse(rules.contains("IS_STASHED.register(PortComponents::isSwallowed)"));
        String state = Files.readString(root.resolve("component/taotie/SwallowedPlayerComponent.java"));
        int sync = state.indexOf("SWALLOWED.syncWith(");
        assertTrue(sync >= 0 && sync < state.indexOf("setGameMode(GameType.SPECTATOR)"));
        assertTrue(state.contains("SwallowEvents.entered") && state.contains("SwallowEvents.released"));
        assertTrue(state.contains("SwallowEvents.digested"));
    }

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
        assertEquals(150, PortShops.CORRUPT_COP_SUPPRESSOR_PRICE);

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
    void corruptCopHandcuffsTimerAndMixinHygieneHold() throws IOException {
        assertEquals(100, PortShops.CORRUPT_COP_HANDCUFFS_PRICE);
        String shops = Files.readString(
                Path.of("src/main/java/com/habi/roleport/role/shop/PortShops.java"), StandardCharsets.UTF_8);
        int start = shops.indexOf("public static List<ShopEntry> corruptCop()");
        int end = shops.indexOf("public static List<ShopEntry> taotie()");
        assertTrue(start > 0 && end > start);
        String corruptCopShopBody = shops.substring(start, end);
        assertTrue(corruptCopShopBody.contains("ModItems.HANDCUFFS")
                        && corruptCopShopBody.contains("CORRUPT_COP_HANDCUFFS_PRICE"),
                "Corrupt Cop shop must sell 100g handcuffs");

        var corruptCopData = JsonParser.parseString(Files.readString(
                Path.of("src/main/resources/data/habi_role_port/sre_roles/corrupt_cop.json"),
                StandardCharsets.UTF_8)).getAsJsonObject();
        var shopEntries = corruptCopData.getAsJsonObject("components")
                .getAsJsonObject("starrailexpress:shop_catalog")
                .getAsJsonArray("entries");
        boolean hasHandcuffs100 = false;
        for (var el : shopEntries) {
            var entry = el.getAsJsonObject();
            if ("noellesroles:handcuffs".equals(entry.get("item").getAsString())
                    && entry.get("cost").getAsInt() == 100) {
                hasHandcuffs100 = true;
            }
        }
        assertTrue(hasHandcuffs100, "corrupt_cop.json shop_catalog must include noellesroles:handcuffs at cost 100");

        String events = Files.readString(
                Path.of("src/main/java/com/habi/roleport/role/event/CorruptCopEventHandler.java"), StandardCharsets.UTF_8);
        assertTrue(events.contains("registerCorruptCopHandcuffRemoval") && events.contains("removeHandcuffs("),
                "CorruptCopEventHandler must support bare-hand handcuff removal into Corrupt Cop inventory");

        String roleSrc = Files.readString(
                Path.of("src/main/java/com/habi/roleport/role/catalog/CorruptCopRole.java"), StandardCharsets.UTF_8)
                .replace("\r\n", "\n");
        assertFalse(roleSrc.contains("cantPickupItem") || roleSrc.contains("onPickUpItem") || roleSrc.contains("HANDCUFFS"),
                "CorruptCopRole must not block picking up handcuffs");
        assertTrue(roleSrc.contains("TMMRoles.CIVILIAN.getMaxSprintTime() * 2, // 体力上限为原来的两倍\n                true) {"),
                "CorruptCopRole must enable canSeeTime (true)");

        var angler = JsonParser.parseString(Files.readString(
                Path.of("src/main/resources/data/habi_role_port/sre_roles/angler.json"))).getAsJsonObject();
        var audit = angler.getAsJsonObject("components").getAsJsonObject("starrailexpress:interaction_audit");
        assertEquals("habi_role_port:angler_retrieve", audit.get("on_fishing_retrieve_handler").getAsString());
        String manifest = Files.readString(Path.of("src/main/resources/fabric.mod.json"));
        assertFalse(manifest.contains("cardinal-components"));
        assertTrue(manifest.contains("sre:role_bootstrap"));
        String rules = Files.readString(Path.of("src/main/java/com/habi/roleport/role/PortRoleRules.java"));
        assertFalse(rules.contains("ALLOW_HANDCUFFS"),
                "PortRoleRules must not block Corrupt Cop from using handcuffs");
        assertTrue(rules.contains("item == TMMItems.CROWBAR && active(player, CorruptCopRole.INSTANCE) ? 10 * 20"));
        assertTrue(rules.contains("BEFORE_GUN_FIRE.register"));
        assertTrue(rules.contains("withSuppressedAudioAndVisuals()"));
    }

    @Test
    void corruptCopClearsAllDarknessAndBlindnessWithoutReapplying() throws IOException {
        String comp = Files.readString(
                Path.of("src/main/java/com/habi/roleport/role/component/corrupt_cop/CorruptCopPlayerComponent.java"),
                StandardCharsets.UTF_8);
        int start = comp.indexOf("private void handleDarknessAndBlindnessEffects()");
        int end = comp.indexOf("@Override", start);
        assertTrue(start > 0 && end > start);
        String body = comp.substring(start, end);
        assertTrue(body.contains("removeEffect(MobEffects.DARKNESS)"));
        assertTrue(body.contains("removeEffect(MobEffects.BLINDNESS)"));
        assertFalse(body.contains("addEffect("),
                "CorruptCop darkness/blindness clearance must not reapply Darkness or Blindness");
        for (String langFile : List.of("zh_cn.json", "en_us.json")) {
            JsonObject json = JsonParser.parseString(Files.readString(
                    Path.of("src/main/resources/assets/habi_role_port/lang/" + langFile),
                    StandardCharsets.UTF_8)).getAsJsonObject();
            String clearedMsg = json.get("message.habi_role_port.corrupt_cop.darkness_cleared").getAsString();
            assertFalse(clearedMsg.contains("5秒") || clearedMsg.contains("5s"),
                    langFile + " darkness_cleared message should match full removal");
            for (String key : List.of("info.screen.roleid.corrupt_cop", "role.habi_role_port.corrupt_cop.intro")) {
                String intro = json.get(key).getAsString();
                assertFalse(intro.contains("超过5秒") || intro.contains("exceeding 5 seconds"),
                        langFile + " " + key + " must not keep stale 5-second cap wording");
            }
        }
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
            assertFalse(json.has("message.habi_role_port.corrupt_cop.cannot_use_handcuffs"),
                    langFile + " must not keep dead Corrupt Cop handcuff ban key");
            String corruptCopInfo = json.get("info.screen.roleid.corrupt_cop").getAsString();
            assertTrue(corruptCopInfo.contains("100") && corruptCopInfo.contains("150"),
                    langFile + " Corrupt Cop intro must state 100g handcuffs and 150g suppressor");
            assertFalse(corruptCopInfo.contains("不可见顶部剩余时间")
                            || corruptCopInfo.contains("cannot see round timer")
                            || corruptCopInfo.contains("无法购买")
                            || corruptCopInfo.contains("cannot buy"),
                    langFile + " Corrupt Cop intro must reflect visible round timer and handcuff support");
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

        String drink = Files.readString(Path.of(
                "src/main/java/com/habi/roleport/role/event/DreamerEventHandler.java"));
        drink = drink.substring(drink.indexOf("private static void registerClearMindedPotion"));
        assertTrue(drink.contains("InteractionResultHolder.success(stack)"));
        assertTrue(drink.indexOf("world.isClientSide") < drink.indexOf("game.isRunning()"));
        assertTrue(drink.contains("RoleChangeApi.instance().transform("));
        assertTrue(drink.contains("!result.success()"));
        assertTrue(drink.indexOf("!result.success()") < drink.indexOf("stack.shrink(1)"));
        assertFalse(drink.contains("inventory.setItem") || drink.contains("clearContent()"));

        // 3) 钓鱼佬：需等待鱼咬钩（nibble > 0）；验证最新木(15)/银(10)/金(6)三档全部 31 项奖池契约
        String fishing = Files.readString(
                Path.of("src/main/java/com/habi/roleport/role/AnglerFishing.java"), StandardCharsets.UTF_8);
        assertTrue(fishing.contains("nibble <= 0"),
                "AnglerFishing must require vanilla nibble > 0 fish bite before awarding loot");
        int woodenIdx = fishing.indexOf("WOODEN_POOL = List.of(");
        int silverIdx = fishing.indexOf("SILVER_POOL = List.of(");
        int goldenIdx = fishing.indexOf("GOLDEN_POOL = List.of(");
        int ctorIdx = fishing.indexOf("private AnglerFishing()");
        assertTrue(woodenIdx > 0 && silverIdx > woodenIdx && goldenIdx > silverIdx && ctorIdx > goldenIdx);
        String woodenPool = fishing.substring(woodenIdx, silverIdx);
        String silverPool = fishing.substring(silverIdx, goldenIdx);
        String goldenPool = fishing.substring(goldenIdx, ctorIdx);
        List<String> expectedWooden = List.of(
                "ModItems.NIGHT_VISION_GLASSES",
                "byId(\"noellesroles\", \"sp_knife\")",
                "ModItems.FIRE_AXE",
                "TMMItems.IRON_DOOR_KEY",
                "ModItems.MASTER_KEY_P",
                "byId(\"starrailexpress\", \"drawing_board\")",
                "byId(\"noellesroles\", \"noell_paperclip\")",
                "TMMItems.CROWBAR",
                "ModItems.BOXING_GLOVE",
                "ModItems.LOCK_ITEM",
                "ModItems.REINFORCEMENT",
                "ModItems.HEDINGHONG",
                "ModItems.ROPE",
                "ModItems.PASSBOOK",
                "byId(\"noellesroles\", \"problem_set\")");
        List<String> expectedSilver = List.of(
                "TMMItems.LOCKPICK",
                "ModItems.WREATH",
                "ModItems.SHORT_SHOTGUN",
                "TMMItems.DEFENSE_VIAL",
                "byId(\"noellesroles\", \"mini_bagualu\")",
                "ModItems.DIVING_BOOTS",
                "byId(\"noellesroles\", \"danmuku\")",
                "byId(\"noellesroles\", \"delivery_box\")",
                "PortKnives::freshKnife",
                "byId(\"noellesroles\", \"bucket_of_h2so4\")");
        List<String> expectedGolden = List.of(
                "byId(\"noellesroles\", \"scarlet_perception_sword\")",
                "ModItems.NINJA_KNIFE",
                "byId(\"noellesroles\", \"throwing_axe\")",
                "TMMItems.NUNCHUCK",
                "TMMItems.REVOLVER",
                "byId(\"noellesroles\", \"hallucination_bottle\")");
        assertEquals(15, expectedWooden.size());
        assertEquals(10, expectedSilver.size());
        assertEquals(6, expectedGolden.size());
        for (String token : expectedWooden) {
            assertTrue(woodenPool.contains(token), "Wooden rod pool missing " + token);
        }
        for (String token : expectedSilver) {
            assertTrue(silverPool.contains(token), "Silver rod pool missing " + token);
        }
        for (String token : expectedGolden) {
            assertTrue(goldenPool.contains(token), "Golden rod pool missing " + token);
        }
        assertEquals(15, woodenPool.lines().filter(l -> l.contains("() -> ") || l.contains("byId(") || l.contains("PortKnives::")).count(),
                "Wooden rod pool must have exactly 15 entries");
        assertEquals(10, silverPool.lines().filter(l -> l.contains("() -> ") || l.contains("byId(") || l.contains("PortKnives::")).count(),
                "Silver rod pool must have exactly 10 entries");
        assertEquals(6, goldenPool.lines().filter(l -> l.contains("() -> ") || l.contains("byId(") || l.contains("PortKnives::")).count(),
                "Golden rod pool must have exactly 6 entries");

        // 4) 服务端权威本能透视与时刻状态同步注册校验
        String serverBindings = Files.readString(
                Path.of("src/main/java/com/habi/roleport/role/PortRoles.java"), StandardCharsets.UTF_8);
        assertTrue(serverBindings.substring(serverBindings.indexOf("void onCommitted()"))
                .contains("PortInstinctVisibility.register()"));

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

    @Test
    void taotieSwallowedChatAndDeathVoiceChannelIsolationHold() throws IOException {
        Path root = Path.of("src/main/java/com/habi/roleport");
        String roleView = Files.readString(root.resolve("client/PortRoleView.java"), StandardCharsets.UTF_8);
        assertTrue(roleView.contains("ChatHudRules.cantUseChatHud.add(PortRoleView::shouldHideChatHud)"),
                "PortRoleView must register swallowed/sedated players in ChatHudRules.cantUseChatHud");
        assertTrue(roleView.contains("HudVisibilityGate.Layer.CHAT"),
                "PortRoleView must retain HudVisibilityGate.Layer.CHAT suppression");
        assertTrue(roleView.contains("ClientReceiveMessageEvents.ALLOW_CHAT.register"),
                "PortRoleView must drop incoming player chat while swallowed/sedated to prevent history leak");

        String rules = Files.readString(root.resolve("role/PortRoleRules.java"), StandardCharsets.UTF_8);
        assertTrue(rules.contains("WorldInteractionRules.registerDeathChannelOptOut(SwallowedPlayerComponent::isSwallowedById)"),
                "PortRoleRules must opt swallowed players out of the spectator death voice channel");

        String swallowed = Files.readString(
                root.resolve("role/component/taotie/SwallowedPlayerComponent.java"), StandardCharsets.UTF_8);
        int setStart = swallowed.indexOf("public void setSwallowed(");
        int setEnd = swallowed.indexOf("public void release(");
        assertTrue(setStart > 0 && setEnd > setStart);
        String setBody = swallowed.substring(setStart, setEnd);
        assertTrue(setBody.indexOf("syncServerTracking();") > 0
                        && setBody.indexOf("sync();") < setBody.indexOf("GameType.SPECTATOR"),
                "setSwallowed must update tracking and sync swallowed state before switching to SPECTATOR");
        assertTrue(setBody.contains("leaveSpectatorVoice("),
                "setSwallowed must leave spectator voice channel immediately");

        int digestIdx = swallowed.indexOf("if (digestible && swallowedTicks >= DIGESTION_TIME)");
        assertTrue(digestIdx > 0);
        String digestBody = swallowed.substring(digestIdx);
        assertTrue(digestBody.indexOf("syncServerTracking();") > 0
                        && digestBody.indexOf("syncServerTracking();") < digestBody.indexOf("GameUtils.forceKillPlayer("),
                "Digestion death must clear swallowed tracking before forceKillPlayer so true death joins spectator voice");

        String lifecycle = Files.readString(
                root.resolve("role/event/PortRoundLifecycleEvents.java"), StandardCharsets.UTF_8);
        assertTrue(lifecycle.contains("SwallowedPlayerComponent.clearAllSwallowedTracking()")
                && lifecycle.contains("SwallowedPlayerComponent.clearSwallowedTracking("));
    }

    @Test
    void kidnapperRescueRequiresKillActionAndExemptsRevolverDrop() throws IOException {
        Path root = Path.of("src/main/java/com/habi/roleport");
        String handler = Files.readString(root.resolve("role/event/KidnapperEventHandler.java"), StandardCharsets.UTF_8);
        String codeOnly = handler
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//.*", "");
        assertFalse(codeOnly.contains("ServerLivingEntityEvents") || codeOnly.contains("ALLOW_DAMAGE"),
                "KidnapperEventHandler must not rescue hostages on non-lethal ALLOW_DAMAGE left-click hits");
        assertTrue(codeOnly.contains("OnShieldBroken.EVENT.register"),
                "KidnapperEventHandler must rescue hostages when a non-killer lethal attack breaks the kidnapper's shield");
        assertTrue(codeOnly.contains("AfterShieldAllowPlayerDeathWithKiller.EVENT.register"),
                "KidnapperEventHandler must rescue hostages on unshielded/shield-piercing kill attacks against the kidnapper");
        assertTrue(codeOnly.contains("AllowShootRevolverDrop.EVENT.register")
                        && codeOnly.contains("isUnderSedativeEffect()")
                        && codeOnly.contains("TrueFalseResult.FALSE"),
                "KidnapperEventHandler must exempt non-killer gun rescues hitting a sedated hostage from revolver drop");

        int rescueMethodIdx = codeOnly.indexOf("private static void rescueHostagesFromKidnapper(");
        assertTrue(rescueMethodIdx > 0);
        String rescueMethod = codeOnly.substring(rescueMethodIdx);
        assertTrue(rescueMethod.indexOf("consumeTemporaryShieldOnExternalBreak()") > 0
                        && rescueMethod.indexOf("consumeTemporaryShieldOnExternalBreak()") < rescueMethod.indexOf("rescueBy(attacker)"),
                "External shield-break rescue must clear temporary shield state before rescueBy to prevent double armor subtraction");

        // 无玩家对象时验证同步 NBT 恢复的临时护盾状态可被 consumeTemporaryShieldOnExternalBreak 安全清零
        com.habi.roleport.role.component.kidnapper.KidnapperPlayerComponent comp =
                new com.habi.roleport.role.component.kidnapper.KidnapperPlayerComponent(null);
        CompoundTag shieldTag = new CompoundTag();
        shieldTag.putBoolean("HasShield", true);
        shieldTag.putInt("ShieldTicks", 1200);
        comp.readFromSyncNbt(shieldTag, null);
        assertTrue(comp.hasTemporaryShield());
        assertEquals(60, comp.getShieldRemainingSeconds());
        comp.consumeTemporaryShieldOnExternalBreak();
        assertFalse(comp.hasTemporaryShield());
        assertEquals(0, comp.getShieldRemainingSeconds());
    }
}
