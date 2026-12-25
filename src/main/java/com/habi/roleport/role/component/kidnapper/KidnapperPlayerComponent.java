package com.habi.roleport.role.component.kidnapper;

import io.wifi.starrailexpress.contract.economy.EconomyEvents;
import com.habi.roleport.HabiRolePort;
import com.habi.roleport.role.catalog.KidnapperRole;
import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.role.shop.PortShops;
import io.wifi.starrailexpress.api.RoleComponent;
import io.wifi.starrailexpress.cca.SREArmorPlayerComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.agmas.noellesroles.init.ModEffects;
import org.jetbrains.annotations.NotNull;
import org.ladysnake.cca.api.v3.component.tick.ServerTickingComponent;

import java.util.List;
import java.util.UUID;

/** 绑匪组件：迷药控制、限时护盾、赎金与救人费结算。 */
public class KidnapperPlayerComponent implements RoleComponent, ServerTickingComponent {
    private static final int SEDATIVE_COOLDOWN_TICKS = 30 * 20;
    private static final int SEDATIVE_DURATION_TICKS = 60 * 20;
    private static final int SHIELD_DURATION_TICKS = 60 * 20;

    /** 人质被杀手侧击杀时的全额赎命价。 */
    public static final int RANSOM_COST = 200;
    /** 其他阵营解救人质时收取的最高救人费。 */
    public static final int RESCUE_FEE = 80;

    private static final class SedativeEffectsHolder {
        private static final List<Holder<MobEffect>> VALUES = List.of(
                ModEffects.BLACK_MONITOR,
                ModEffects.MOVE_BANED,
                ModEffects.TURN_BANED,
                ModEffects.USED_BANED,
                ModEffects.INVENTORY_BANED,
                ModEffects.SKILL_BANED,
                ModEffects.NO_COLLIDE);
    }

    private final Player player;
    private int sedativeCooldown = 0;

    private UUID sedativeSource = null;
    private int sedativeTicks = 0;

    private boolean hasShield = false;
    private int shieldTicks = 0;
    private int grantedArmorBaseline = 0;
    private int grantedTimedLayers = 0;
    private boolean lastSyncedActive = false;

    private double kidnapX;
    private double kidnapY;
    private double kidnapZ;
    private boolean hasKidnapPoint = false;
    private String kidnapDimension = "";

    public KidnapperPlayerComponent(Player player) {
        this.player = player;
    }

    @Override
    public Player getPlayer() {
        return player;
    }

    @Override
    public void init() {
        sedativeCooldown = 0;
        clearSedativeState(false, false);
        releaseShield();
        lastSyncedActive = false;
        if (!player.level().isClientSide) {
            PortComponents.sync(PortComponents.KIDNAPPER, player);
        }
    }

    @Override
    public void clear() {
        init();
    }

    /** 统一迷药手帕服务端入口（左键与右键共用，强校验角色/对局/存活/安全时间/同维度）。 */
    public static boolean tryUseSedativeHandkerchief(
            ServerPlayer attacker, ServerPlayer target, ItemStack stack) {
        if (attacker == null || target == null || attacker.level().isClientSide) {
            return false;
        }
        if (attacker.level() != target.level() || !PortShops.isSedativeHandkerchief(stack)) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(attacker.level());
        if (game == null
                || !game.isRunning()
                || KidnapperRole.INSTANCE == null
                || !game.isRole(attacker, KidnapperRole.INSTANCE)) {
            return false;
        }
        if (!PlayerParticipation.isActive(attacker)) {
            return false;
        }
        if (attacker.hasEffect(ModEffects.SAFE_TIME)) {
            return false;
        }
        KidnapperPlayerComponent attackerComp = PortComponents.KIDNAPPER.get(attacker);
        if (attackerComp == null) {
            return false;
        }
        if (attackerComp.sedativeCooldown > 0) {
            attacker.displayClientMessage(
                    Component.translatable(
                                    "message.habi_role_port.sedative_handkerchief.cooldown",
                                    (attackerComp.sedativeCooldown + 19) / 20)
                            .withStyle(ChatFormatting.RED),
                    true);
            return false;
        }
        if (target == attacker) {
            attacker.displayClientMessage(
                    Component.translatable("message.habi_role_port.sedative_handkerchief.self_target")
                            .withStyle(ChatFormatting.RED),
                    true);
            return false;
        }
        if (!PlayerParticipation.isActive(target)
                || PortComponents.isSwallowed(target)
                || !com.habi.roleport.role.event.PortTargetFinders.isTargetAllowed(attacker, target)
                || !io.wifi.starrailexpress.event.AllowPlayerControlled.EVENT.invoker().allowControlled(attacker, target)) {
            attacker.displayClientMessage(
                    Component.translatable("message.habi_role_port.sedative_handkerchief.invalid_target")
                            .withStyle(ChatFormatting.RED),
                    true);
            return false;
        }
        if (attacker.distanceTo(target) > 3.0) {
            attacker.displayClientMessage(
                    Component.translatable("message.habi_role_port.sedative_handkerchief.no_target")
                            .withStyle(ChatFormatting.RED),
                    true);
            return false;
        }
        KidnapperPlayerComponent targetComp = PortComponents.KIDNAPPER.get(target);
        if (targetComp == null || targetComp.isUnderSedativeEffect()) {
            attacker.displayClientMessage(
                    Component.translatable("message.habi_role_port.sedative_handkerchief.already_sedated")
                            .withStyle(ChatFormatting.RED),
                    true);
            return false;
        }

        targetComp.applySedativeEffect(attacker.getUUID());
        targetComp.applyShortTermEffects();
        PortComponents.sync(PortComponents.KIDNAPPER, target);

        if (!attacker.getAbilities().instabuild) {
            stack.shrink(1);
        }

        attackerComp.giveTemporaryShield();
        attackerComp.sedativeCooldown = SEDATIVE_COOLDOWN_TICKS;
        attackerComp.lastSyncedActive = true;
        PortComponents.sync(PortComponents.KIDNAPPER, attacker);

        attacker.displayClientMessage(
                Component.translatable(
                                "message.habi_role_port.sedative_handkerchief.used",
                                target.getName().getString())
                        .withStyle(ChatFormatting.LIGHT_PURPLE),
                true);
        attacker.displayClientMessage(
                Component.translatable("message.habi_role_port.sedative_handkerchief.shield_gained")
                        .withStyle(ChatFormatting.GOLD),
                false);
        return true;
    }

    private void giveTemporaryShield() {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        SREArmorPlayerComponent armorComp = SREArmorPlayerComponent.KEY.get(serverPlayer);
        if (armorComp == null) {
            return;
        }
        if (!hasShield) {
            grantedArmorBaseline = Math.max(0, armorComp.getArmor());
            grantedTimedLayers = 1;
            hasShield = true;
            shieldTicks = SHIELD_DURATION_TICKS;
            // 多给 2 tick 给 SRE 限时组件，保证本组件的 60s 到期先触发，不连带清掉原有护盾。
            armorComp.addTimedArmor(1, SHIELD_DURATION_TICKS + 2, true);
        } else {
            shieldTicks = SHIELD_DURATION_TICKS;
            armorComp.timedArmorTicks = Math.max(armorComp.timedArmorTicks, SHIELD_DURATION_TICKS + 2);
            armorComp.sync();
        }
    }

    private void updateShield() {
        if (!hasShield) {
            return;
        }
        if (shieldTicks > 0) {
            shieldTicks--;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        SREArmorPlayerComponent armorComp = SREArmorPlayerComponent.KEY.get(serverPlayer);
        int currentArmor = armorComp != null ? armorComp.getArmor() : 0;

        // 当总护盾跌破发放前的基线层数时，说明绑匪这层护盾已被击破或自然耗尽。
        if (currentArmor <= grantedArmorBaseline) {
            breakShield(false);
            return;
        }
        if (shieldTicks <= 0) {
            breakShield(true);
        }
    }

    /**
     * 护盾被击破或到期：立即释放该绑匪控制的全部人质。
     *
     * @param subtractOwnLayer true 表示计时到期未挨打，需扣回 1 层自身护盾；false 表示已被伤害消耗。
     */
    private void breakShield(boolean subtractOwnLayer) {
        if (!hasShield && shieldTicks <= 0) {
            return;
        }
        hasShield = false;
        shieldTicks = 0;

        if (!(player instanceof ServerPlayer kidnapper)) {
            return;
        }
        if (subtractOwnLayer) {
            removeSingleShieldLayer(kidnapper);
        } else {
            clearRemainingTimedArmorTicks(kidnapper);
        }
        grantedTimedLayers = 0;
        grantedArmorBaseline = 0;

        kidnapper.displayClientMessage(
                Component.translatable("message.habi_role_port.sedative_handkerchief.shield_broken")
                        .withStyle(ChatFormatting.RED),
                true);

        if (kidnapper.level().getServer() == null) {
            return;
        }
        for (ServerPlayer online : kidnapper.level().getServer().getPlayerList().getPlayers()) {
            KidnapperPlayerComponent targetComponent = PortComponents.KIDNAPPER.get(online);
            if (targetComponent == null || !targetComponent.isUnderSedativeEffect()) {
                continue;
            }
            if (!kidnapper.getUUID().equals(targetComponent.getSedativeSource())) {
                continue;
            }
            targetComponent.clearSedativeState(false, false);
            PortComponents.sync(PortComponents.KIDNAPPER, online);
            online.displayClientMessage(
                    Component.translatable("message.habi_role_port.sedative_handkerchief.released_by_shield")
                            .withStyle(ChatFormatting.GREEN),
                    true);
        }
    }

    private void removeSingleShieldLayer(ServerPlayer serverPlayer) {
        SREArmorPlayerComponent armorComp = SREArmorPlayerComponent.KEY.get(serverPlayer);
        if (armorComp == null) {
            return;
        }
        int toRemove = Math.max(0, grantedTimedLayers);
        int remaining = Math.max(0, armorComp.getArmor() - toRemove);
        // 归零 timedArmorTicks，防止 2 tick 后 SREArmorPlayerComponent.serverTick() 将剩余永久护甲清零
        armorComp.setTimedArmor(remaining, 0);
        grantedTimedLayers = 0;
    }

    private void clearRemainingTimedArmorTicks(ServerPlayer serverPlayer) {
        // 临时护盾被外部击杀行为打掉后，必须清空遗留的 timedArmorTicks，
        // 否则 SREArmorPlayerComponent 在倒计时归 0 时会把剩余永久护甲一并归零。
        SREArmorPlayerComponent armorComp = SREArmorPlayerComponent.KEY.get(serverPlayer);
        if (armorComp != null && armorComp.timedArmorTicks > 0) {
            armorComp.setTimedArmor(armorComp.getArmor(), 0);
        }
    }

    @Override
    public void serverTick() {
        if (player.level().isClientSide) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        if (game == null || !game.isRunning()) {
            if (isUnderSedativeEffect()) {
                clearSedativeState(false, false);
            }
            if (hasShield || shieldTicks > 0) {
                releaseShield();
            }
            sedativeCooldown = 0;
            syncIfNeeded();
            return;
        }

        if (sedativeCooldown > 0) {
            sedativeCooldown--;
        }

        if (sedativeTicks > 0 && sedativeSource != null) {
            sedativeTicks--;
            if (!isHostageAlive() || !isKidnapperAvailable() || sedativeTicks <= 0) {
                clearSedativeEffect(true);
            } else {
                applyShortTermEffects();
                enforceFollowPlayer();
            }
        }

        updateShield();
        syncIfNeeded();
    }

    private boolean isHostageAlive() {
        return player instanceof ServerPlayer sp && PlayerParticipation.isActive(sp);
    }

    /** 解析当前控制者；对局未运行、角色变更、死亡、旁观或跨维度都返回 null。 */
    private ServerPlayer resolveKidnapper() {
        if (sedativeSource == null || !(player.level() instanceof ServerLevel level)) {
            return null;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
        if (game == null || !game.isRunning() || KidnapperRole.INSTANCE == null) {
            return null;
        }
        if (!(level.getPlayerByUUID(sedativeSource) instanceof ServerPlayer kidnapper)) {
            return null;
        }
        if (kidnapper.level() != player.level()
                || !PlayerParticipation.isActive(kidnapper)
                || !game.isRole(kidnapper, KidnapperRole.INSTANCE)) {
            return null;
        }
        return kidnapper;
    }

    private boolean isKidnapperAvailable() {
        return resolveKidnapper() != null;
    }

    private void syncIfNeeded() {
        if (player.level().isClientSide) {
            return;
        }
        boolean active = sedativeTicks > 0 || hasShield;
        boolean changed = active != lastSyncedActive;
        lastSyncedActive = active;
        if (changed || (active && player.tickCount % 10 == 0)) {
            PortComponents.sync(PortComponents.KIDNAPPER, player);
        }
    }

    public void applySedativeEffect(UUID sourceUuid) {
        this.sedativeSource = sourceUuid;
        this.sedativeTicks = SEDATIVE_DURATION_TICKS;
        this.kidnapX = player.getX();
        this.kidnapY = player.getY();
        this.kidnapZ = player.getZ();
        this.kidnapDimension = player.level().dimension().location().toString();
        this.hasKidnapPoint = true;
    }

    /** 跨模块查询绑匪是否仍在线、同局、同维度且存活。 */
    private ServerPlayer onlineKidnapper() {
        if (!(player instanceof ServerPlayer hostage) || sedativeSource == null || hostage.getServer() == null) {
            return null;
        }
        ServerPlayer kidnapper = hostage.getServer().getPlayerList().getPlayer(sedativeSource);
        if (kidnapper == null || kidnapper.level() != hostage.level()) {
            return null;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(kidnapper.level());
        if (game == null
                || !game.isRunning()
                || KidnapperRole.INSTANCE == null
                || !game.isRole(kidnapper, KidnapperRole.INSTANCE)) {
            return null;
        }
        if (!PlayerParticipation.isActive(kidnapper)) {
            return null;
        }
        return kidnapper;
    }

    /** 杀手侧击杀人质：余额 >= 200 付赎金送回被绑点并存活，否则正常判死。 */
    public boolean tryPayRansom(ServerPlayer killer) {
        if (!(player instanceof ServerPlayer hostage)) {
            return false;
        }
        ServerPlayer kidnapper = onlineKidnapper();
        if (kidnapper == null || !hasKidnapPoint) {
            return false;
        }
        SREPlayerShopComponent hostageShop = SREPlayerShopComponent.KEY.get(hostage);
        if (hostageShop.balance < RANSOM_COST) {
            hostage.displayClientMessage(
                    Component.translatable("message.habi_role_port.kidnapper.ransom_too_poor", RANSOM_COST)
                            .withStyle(ChatFormatting.RED),
                    false);
            return false;
        }
        hostageShop.mutateBalance(-RANSOM_COST, EconomyEvents.LedgerCategory.ROLE_SKILL_COST,
                EconomyEvents.REPLACEMENT, kidnapper);
        SREPlayerShopComponent.KEY.get(kidnapper).mutateBalance(RANSOM_COST, EconomyEvents.LedgerCategory.ROLE_PASSIVE_INCOME,
                EconomyEvents.ADDITION, hostage);

        teleportBackToKidnapPoint(hostage);
        clearSedativeEffect(true);

        hostage.displayClientMessage(
                Component.translatable("message.habi_role_port.kidnapper.ransom_paid_self", RANSOM_COST)
                        .withStyle(ChatFormatting.GOLD),
                false);
        kidnapper.displayClientMessage(
                Component.translatable(
                                "message.habi_role_port.kidnapper.ransom_paid_kidnapper",
                                hostage.getName().getString(),
                                RANSOM_COST)
                        .withStyle(ChatFormatting.GOLD),
                false);
        return true;
    }

    /** 其他阵营救下人质时扣取最多 80 金币救人费给绑匪。 */
    public int chargeRescueFee() {
        if (!(player instanceof ServerPlayer hostage)) {
            return 0;
        }
        ServerPlayer kidnapper = onlineKidnapper();
        if (kidnapper == null) {
            return 0;
        }
        SREPlayerShopComponent shop = SREPlayerShopComponent.KEY.get(hostage);
        int fee = Math.min(RESCUE_FEE, Math.max(0, shop.balance));
        if (fee <= 0) {
            hostage.displayClientMessage(
                    Component.translatable("message.habi_role_port.kidnapper.rescue_fee_free")
                            .withStyle(ChatFormatting.GRAY),
                    true);
            return 0;
        }
        shop.mutateBalance(-fee, EconomyEvents.LedgerCategory.ROLE_SKILL_COST,
                EconomyEvents.REPLACEMENT, kidnapper);
        SREPlayerShopComponent.KEY.get(kidnapper).mutateBalance(fee, EconomyEvents.LedgerCategory.ROLE_PASSIVE_INCOME,
                EconomyEvents.ADDITION, hostage);
        hostage.displayClientMessage(
                Component.translatable("message.habi_role_port.kidnapper.rescue_fee_self", fee)
                        .withStyle(ChatFormatting.YELLOW),
                false);
        kidnapper.displayClientMessage(
                Component.translatable(
                                "message.habi_role_port.kidnapper.rescue_fee_kidnapper",
                                hostage.getName().getString(),
                                fee)
                        .withStyle(ChatFormatting.YELLOW),
                false);
        return fee;
    }

    /** 送回被手帕命中时的原坐标（不进行落点碰撞检查，保持被绑时处境）。 */
    private void teleportBackToKidnapPoint(ServerPlayer hostage) {
        if (!hasKidnapPoint || hostage.getServer() == null) {
            return;
        }
        ServerLevel target = hostage.serverLevel();
        try {
            var key = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(kidnapDimension));
            ServerLevel other = hostage.getServer().getLevel(key);
            if (other != null) {
                target = other;
            }
        } catch (RuntimeException e) {
            HabiRolePort.LOGGER.warn("[kidnapper] failed to parse kidnap dimension {}", kidnapDimension, e);
        }
        hostage.setDeltaMovement(Vec3.ZERO);
        hostage.fallDistance = 0.0F;
        hostage.teleportTo(target, kidnapX, kidnapY, kidnapZ, hostage.getYRot(), hostage.getXRot());
    }

    private void enforceFollowPlayer() {
        if (sedativeTicks <= 0 || sedativeSource == null) {
            return;
        }
        ServerPlayer kidnapper = resolveKidnapper();
        if (kidnapper == null) {
            clearSedativeEffect(true);
            return;
        }
        if (!(player instanceof ServerPlayer victim)) {
            return;
        }
        victim.setDeltaMovement(Vec3.ZERO);
        victim.fallDistance = 0.0F;
        victim.teleportTo(
                (ServerLevel) kidnapper.level(),
                kidnapper.getX(),
                kidnapper.getY(),
                kidnapper.getZ(),
                kidnapper.getYRot(),
                kidnapper.getXRot());
    }

    private void applyShortTermEffects() {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        for (Holder<MobEffect> effect : SedativeEffectsHolder.VALUES) {
            serverPlayer.addEffect(new MobEffectInstance(effect, 10, 0, false, false, false));
        }
    }

    public void clearSedativeEffect() {
        clearSedativeEffect(true);
    }

    public void clearSedativeEffect(boolean notify) {
        clearSedativeState(notify, true);
        if (!player.level().isClientSide) {
            PortComponents.sync(PortComponents.KIDNAPPER, player);
        }
    }

    private void clearSedativeState(boolean notify, boolean releaseHostOwnerShieldIfEmpty) {
        ServerPlayer kidnapper = resolveKidnapper();
        sedativeSource = null;
        sedativeTicks = 0;
        hasKidnapPoint = false;
        kidnapDimension = "";
        kidnapX = 0.0;
        kidnapY = 0.0;
        kidnapZ = 0.0;

        if (player instanceof ServerPlayer serverPlayer) {
            for (Holder<MobEffect> effect : SedativeEffectsHolder.VALUES) {
                serverPlayer.removeEffect(effect);
            }
            serverPlayer.setDeltaMovement(Vec3.ZERO);
            serverPlayer.fallDistance = 0.0F;
            if (notify) {
                serverPlayer.displayClientMessage(
                        Component.translatable("message.habi_role_port.sedative_handkerchief.ended")
                                .withStyle(ChatFormatting.GREEN),
                        true);
            }
        }

        if (releaseHostOwnerShieldIfEmpty && kidnapper != null && !hasAnyActiveHostage(kidnapper)) {
            KidnapperPlayerComponent kidnapperComponent = PortComponents.KIDNAPPER.get(kidnapper);
            if (kidnapperComponent != null) {
                kidnapperComponent.releaseShield();
            }
        }
    }

    private static boolean hasAnyActiveHostage(ServerPlayer kidnapper) {
        if (kidnapper.getServer() == null) {
            return false;
        }
        UUID kidnapperId = kidnapper.getUUID();
        for (ServerPlayer online : kidnapper.getServer().getPlayerList().getPlayers()) {
            KidnapperPlayerComponent comp = PortComponents.KIDNAPPER.get(online);
            if (comp != null
                    && comp.isUnderSedativeEffect()
                    && kidnapperId.equals(comp.getSedativeSource())) {
                return true;
            }
        }
        return false;
    }

    public void rescueBy(ServerPlayer rescuer) {
        String rescuerName = rescuer != null ? rescuer.getGameProfile().getName() : "?";
        ServerPlayer kidnapper = resolveKidnapper();
        clearSedativeEffect(false);
        if (player instanceof ServerPlayer hostage) {
            hostage.displayClientMessage(
                    Component.translatable("message.habi_role_port.kidnapper.rescued", rescuerName)
                            .withStyle(ChatFormatting.GREEN),
                    false);
        }
        if (rescuer != null) {
            rescuer.displayClientMessage(
                    Component.translatable("message.habi_role_port.kidnapper.rescuer", player.getName())
                            .withStyle(ChatFormatting.GREEN),
                    false);
        }
        if (kidnapper != null) {
            kidnapper.displayClientMessage(
                    Component.translatable("message.habi_role_port.kidnapper.rescue_notice", player.getName())
                            .withStyle(ChatFormatting.YELLOW),
                    false);
        }
    }

    public void killedByEnemy(ServerPlayer killer) {
        ServerPlayer kidnapper = resolveKidnapper();
        if (kidnapper != null) {
            kidnapper.displayClientMessage(
                    Component.translatable("message.habi_role_port.kidnapper.hostage_killed", player.getName())
                            .withStyle(ChatFormatting.RED),
                    false);
        }
    }

    /** 仅收回本组件授予的 1 层临时护盾，不破坏第三方护盾。 */
    public void releaseShield() {
        if (!hasShield && shieldTicks <= 0) {
            return;
        }
        hasShield = false;
        shieldTicks = 0;
        grantedArmorBaseline = 0;
        if (player instanceof ServerPlayer serverPlayer) {
            removeSingleShieldLayer(serverPlayer);
        }
        grantedTimedLayers = 0;
        syncIfNeeded();
    }

    /**
     * 外部击杀行为已消耗绑匪一层护盾（如 {@code OnShieldBroken}）：
     * 仅清理本组件临时护盾状态与残留 {@code timedArmorTicks}，不再二次扣减 {@code SREArmorPlayerComponent}，
     * 避免绑匪原有永久护盾被重复扣除。
     */
    public void consumeTemporaryShieldOnExternalBreak() {
        if (!hasShield && shieldTicks <= 0 && grantedTimedLayers <= 0) {
            return;
        }
        hasShield = false;
        shieldTicks = 0;
        grantedArmorBaseline = 0;
        grantedTimedLayers = 0;
        if (player instanceof ServerPlayer serverPlayer) {
            clearRemainingTimedArmorTicks(serverPlayer);
        }
        if (player != null) {
            syncIfNeeded();
        }
    }

    public boolean isUnderSedativeEffect() {
        return sedativeTicks > 0 && sedativeSource != null;
    }

    public UUID getSedativeSource() {
        return sedativeSource;
    }

    public int getSedativeRemainingSeconds() {
        return sedativeTicks / 20;
    }

    public boolean hasTemporaryShield() {
        return hasShield;
    }

    public int getShieldRemainingSeconds() {
        return shieldTicks / 20;
    }

    public int getSedativeRemainingTicks() {
        return sedativeTicks;
    }

    public boolean isSedativeOnCooldown() {
        return sedativeCooldown > 0;
    }

    public int getSedativeCooldownSeconds() {
        return sedativeCooldown / 20;
    }

    @Override
    public boolean shouldSyncWith(ServerPlayer viewer) {
        return viewer == player;
    }

    @Override
    public void writeToSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        tag.putInt("SedativeCooldown", sedativeCooldown);
        if (sedativeSource != null) {
            tag.putUUID("SedativeSource", sedativeSource);
        }
        tag.putInt("SedativeTicks", sedativeTicks);
        tag.putBoolean("HasShield", hasShield);
        tag.putInt("ShieldTicks", shieldTicks);
    }

    @Override
    public void readFromSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        sedativeCooldown = tag.getInt("SedativeCooldown");
        sedativeSource = tag.hasUUID("SedativeSource") ? tag.getUUID("SedativeSource") : null;
        sedativeTicks = tag.getInt("SedativeTicks");
        hasShield = tag.getBoolean("HasShield");
        shieldTicks = tag.getInt("ShieldTicks");
    }
}
