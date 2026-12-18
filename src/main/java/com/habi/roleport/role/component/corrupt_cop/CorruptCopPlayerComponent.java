package com.habi.roleport.role.component.corrupt_cop;

import com.habi.roleport.HabiRolePort;
import com.habi.roleport.role.catalog.CorruptCopRole;
import com.habi.roleport.role.component.PortComponents;
import io.wifi.starrailexpress.api.RoleComponent;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.util.PlayerStaminaGetter;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.ladysnake.cca.api.v3.component.tick.ServerTickingComponent;

/** 黑警：存活 <= 总人数/5 时进入黑警时刻。 */
public class CorruptCopPlayerComponent implements RoleComponent, ServerTickingComponent {
    private static final int MAX_DARKNESS_BLINDNESS_TICKS = 5 * 20;

    private final Player player;
    private boolean corruptCopMomentActive;
    private int triggerThreshold;
    private int visionCycleTimer;
    private boolean thresholdInitialized;
    private boolean infiniteStaminaActive;
    private int darknessBlindnessCheckTimer;
    private boolean suppressorOwned;
    private boolean suppressorEquipped;
    private boolean hasInstinctVision;
    /** 黑警时刻结束时瞬态允许向旁观/其他客户端同步一次关闭标志，避免一直向所有人同步私密字段。 */
    private transient boolean broadcastMomentEnd;

    public CorruptCopPlayerComponent(Player player) {
        this.player = player;
    }

    @Override
    public Player getPlayer() {
        return player;
    }

    @Override
    public void init() {
        boolean wasMomentActive = corruptCopMomentActive;
        corruptCopMomentActive = false;
        triggerThreshold = 0;
        visionCycleTimer = 0;
        thresholdInitialized = false;
        infiniteStaminaActive = false;
        darknessBlindnessCheckTimer = 0;
        suppressorOwned = false;
        suppressorEquipped = false;
        hasInstinctVision = false;
        broadcastMomentEnd = wasMomentActive;
        sync();
        broadcastMomentEnd = false;
    }

    public void sync() {
        if (player != null && player.level() != null && !player.level().isClientSide) {
            PortComponents.sync(PortComponents.CORRUPT_COP, player);
        }
    }

    public void initializeForGame(int totalPlayers) {
        boolean wasMomentActive = corruptCopMomentActive;
        triggerThreshold = totalPlayers / 5;
        corruptCopMomentActive = false;
        visionCycleTimer = 0;
        infiniteStaminaActive = false;
        darknessBlindnessCheckTimer = 0;
        suppressorOwned = false;
        suppressorEquipped = false;
        hasInstinctVision = false;
        thresholdInitialized = true;
        broadcastMomentEnd = wasMomentActive;
        sync();
        broadcastMomentEnd = false;
    }

    public boolean isCorruptCopMomentActive() {
        return corruptCopMomentActive;
    }

    public boolean hasInstinctVision() {
        return hasInstinctVision;
    }

    /** 一次购买永久持有并默认装上消音器；已持有时拒绝重复购买。 */
    public boolean purchaseSuppressor() {
        if (suppressorOwned) {
            return false;
        }
        suppressorOwned = true;
        suppressorEquipped = true;
        sync();
        return true;
    }

    /** 已购买消音器时免费切换装上/卸下状态（不销毁持有权）。 */
    public boolean toggleSuppressor() {
        if (!suppressorOwned) {
            return false;
        }
        suppressorEquipped = !suppressorEquipped;
        sync();
        return true;
    }

    public boolean isSuppressorOwned() {
        return suppressorOwned;
    }

    public boolean isSuppressorEquipped() {
        return suppressorOwned && suppressorEquipped;
    }

    public boolean isSuppressorActive() {
        return isSuppressorEquipped();
    }

    public void checkAndTriggerMoment(int currentAliveCount) {
        if (corruptCopMomentActive) {
            return;
        }
        if (currentAliveCount <= triggerThreshold && triggerThreshold >= 2) {
            triggerCorruptCopMoment();
        }
    }

    private void triggerCorruptCopMoment() {
        corruptCopMomentActive = true;
        infiniteStaminaActive = true;
        hasInstinctVision = true;
        visionCycleTimer = 0;
        darknessBlindnessCheckTimer = 0;

        if (!(player.level() instanceof ServerLevel serverWorld)) {
            return;
        }

        giveIfMissing(TMMItems.CROWBAR);
        giveIfMissing(TMMItems.DERRINGER);

        if (player instanceof ServerPlayer sp) {
            sp.sendSystemMessage(
                    Component.translatable("message.habi_role_port.corrupt_cop.moment_triggered")
                            .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
            sp.sendSystemMessage(
                    Component.translatable("message.habi_role_port.corrupt_cop.infinite_stamina")
                            .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        }

        Component title = Component.translatable("message.habi_role_port.corrupt_cop.moment_title")
                .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
        for (ServerPlayer p : serverWorld.players()) {
            p.sendSystemMessage(title, true);
            p.connection.send(new ClientboundSetTitleTextPacket(title));
            p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 100, 10));
        }

        sync();
    }

    private void giveIfMissing(Item item) {
        for (int i = 0; i < 9; i++) {
            if (player.getInventory().getItem(i).is(item)) {
                return;
            }
        }
        ItemStack existing = ItemStack.EMPTY;
        for (int i = 9; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.is(item)) {
                player.getInventory().setItem(i, ItemStack.EMPTY);
                if (existing.isEmpty()) {
                    existing = s;
                }
            }
        }
        org.agmas.noellesroles.utils.RoleUtils.giveOrDropItem(
                player, existing.isEmpty() ? new ItemStack(item) : existing);
    }

    public void onKill() {
        if (!corruptCopMomentActive || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        level.playSound(
                null,
                player.getX(),
                player.getY(),
                player.getZ(),
                SoundEvents.TRIDENT_THROW.value(),
                SoundSource.PLAYERS,
                1.0F,
                1.0F);
    }

    @Override
    public void serverTick() {
        if (player.level().isClientSide) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        if (game == null
                || !game.isRunning()
                || CorruptCopRole.INSTANCE == null
                || !game.isRole(player, CorruptCopRole.INSTANCE)
                || !PlayerParticipation.isActive(player)) {
            if (corruptCopMomentActive) {
                endCorruptCopMoment();
            }
            return;
        }

        if (!thresholdInitialized && player.level() instanceof ServerLevel level) {
            int total = game.getStartingPlayerCount();
            if (total <= 0) {
                for (ServerPlayer p : level.players()) {
                    if (PlayerParticipation.isActive(p)) {
                        total++;
                    }
                }
            }
            initializeForGame(total);
        }

        if (player.level() instanceof ServerLevel level) {
            int alive = 0;
            for (ServerPlayer p : level.players()) {
                if (PlayerParticipation.isActive(p)) {
                    alive++;
                }
            }
            checkAndTriggerMoment(alive);
        }

        darknessBlindnessCheckTimer++;
        if (darknessBlindnessCheckTimer >= 20) {
            darknessBlindnessCheckTimer = 0;
            handleDarknessAndBlindnessEffects();
        }

        if (corruptCopMomentActive) {
            visionCycleTimer++;
            if (infiniteStaminaActive && player instanceof ServerPlayer serverPlayer) {
                if (serverPlayer instanceof PlayerStaminaGetter staminaGetter) {
                    staminaGetter.starrailexpress$setStamina(1000.0F);
                }
                serverPlayer.addEffect(new MobEffectInstance(
                        MobEffects.MOVEMENT_SPEED, 40, 0, false, false, false));
            }
        }
    }

    private void handleDarknessAndBlindnessEffects() {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        MobEffectInstance darknessEffect = serverPlayer.getEffect(MobEffects.DARKNESS);
        MobEffectInstance blindnessEffect = serverPlayer.getEffect(MobEffects.BLINDNESS);
        boolean hasDarkness = darknessEffect != null;
        boolean hasBlindness = blindnessEffect != null;
        if (!hasDarkness && !hasBlindness) {
            return;
        }
        int darknessDuration = hasDarkness ? darknessEffect.getDuration() : 0;
        int blindnessDuration = hasBlindness ? blindnessEffect.getDuration() : 0;
        boolean capDarkness = hasDarkness && (darknessEffect.isInfiniteDuration() || darknessDuration > MAX_DARKNESS_BLINDNESS_TICKS);
        boolean capBlindness = hasBlindness && (blindnessEffect.isInfiniteDuration() || blindnessDuration > MAX_DARKNESS_BLINDNESS_TICKS);
        if (capDarkness || capBlindness) {
            if (capDarkness) {
                int amp = darknessEffect.getAmplifier();
                boolean ambient = darknessEffect.isAmbient();
                boolean visible = darknessEffect.isVisible();
                boolean showIcon = darknessEffect.showIcon();
                serverPlayer.removeEffect(MobEffects.DARKNESS);
                serverPlayer.addEffect(new MobEffectInstance(
                        MobEffects.DARKNESS, MAX_DARKNESS_BLINDNESS_TICKS, amp, ambient, visible, showIcon));
            }
            if (capBlindness) {
                int amp = blindnessEffect.getAmplifier();
                boolean ambient = blindnessEffect.isAmbient();
                boolean visible = blindnessEffect.isVisible();
                boolean showIcon = blindnessEffect.showIcon();
                serverPlayer.removeEffect(MobEffects.BLINDNESS);
                serverPlayer.addEffect(new MobEffectInstance(
                        MobEffects.BLINDNESS, MAX_DARKNESS_BLINDNESS_TICKS, amp, ambient, visible, showIcon));
            }
            serverPlayer.displayClientMessage(
                    Component.translatable("message.habi_role_port.corrupt_cop.darkness_cleared")
                            .withStyle(ChatFormatting.GREEN),
                    true);
        }
    }

    @Override
    public boolean shouldSyncWith(ServerPlayer viewer) {
        return viewer == player || corruptCopMomentActive || broadcastMomentEnd;
    }

    @Override
    public void writeToNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        writeToSyncNbt(tag, registryLookup);
    }

    @Override
    public void readFromNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        readFromSyncNbt(tag, registryLookup);
    }

    @Override
    public void writeToSyncNbtWithPlayer(
            @NotNull CompoundTag tag, HolderLookup.Provider registryLookup, ServerPlayer recipient) {
        if (recipient == player) {
            writeToSyncNbt(tag, registryLookup);
        } else {
            tag.putBoolean("corruptCopMomentActive", corruptCopMomentActive);
        }
    }

    @Override
    public void writeToSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        tag.putBoolean("corruptCopMomentActive", corruptCopMomentActive);
        tag.putInt("triggerThreshold", triggerThreshold);
        tag.putInt("visionCycleTimer", visionCycleTimer);
        tag.putBoolean("infiniteStaminaActive", infiniteStaminaActive);
        tag.putBoolean("hasInstinctVision", hasInstinctVision);
        tag.putInt("darknessBlindnessCheckTimer", darknessBlindnessCheckTimer);
        tag.putBoolean("suppressorOwned", suppressorOwned);
        tag.putBoolean("suppressorEquipped", suppressorEquipped);
    }

    @Override
    public void readFromSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        corruptCopMomentActive = tag.getBoolean("corruptCopMomentActive");
        if (tag.contains("triggerThreshold")) {
            triggerThreshold = tag.getInt("triggerThreshold");
        }
        if (tag.contains("visionCycleTimer")) {
            visionCycleTimer = tag.getInt("visionCycleTimer");
        }
        if (tag.contains("infiniteStaminaActive")) {
            infiniteStaminaActive = tag.getBoolean("infiniteStaminaActive");
        }
        if (tag.contains("hasInstinctVision")) {
            hasInstinctVision = tag.getBoolean("hasInstinctVision");
        }
        if (tag.contains("darknessBlindnessCheckTimer")) {
            darknessBlindnessCheckTimer = tag.getInt("darknessBlindnessCheckTimer");
        }
        if (tag.contains("suppressorOwned")) {
            suppressorOwned = tag.getBoolean("suppressorOwned");
        }
        if (tag.contains("suppressorEquipped")) {
            suppressorEquipped = tag.getBoolean("suppressorEquipped");
        }
    }

    /** 结束黑警时刻（游戏结束、玩家阵亡或转职时调用）。 */
    public void endCorruptCopMoment() {
        if (!corruptCopMomentActive) {
            return;
        }
        corruptCopMomentActive = false;
        infiniteStaminaActive = false;
        hasInstinctVision = false;

        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.removeEffect(MobEffects.MOVEMENT_SPEED);
            serverPlayer.removeEffect(MobEffects.NIGHT_VISION);
            if (serverPlayer instanceof PlayerStaminaGetter staminaGetter) {
                int maxStamina = CorruptCopRole.INSTANCE != null
                        ? CorruptCopRole.INSTANCE.getMaxSprintTime(serverPlayer)
                        : TMMRoles.CIVILIAN.getMaxSprintTime() * 2;
                staminaGetter.starrailexpress$setStamina(maxStamina);
            }
            serverPlayer.displayClientMessage(
                    Component.translatable("message.habi_role_port.corrupt_cop.moment_ended")
                            .withStyle(ChatFormatting.GRAY),
                    true);
        }

        broadcastMomentEnd = true;
        sync();
        broadcastMomentEnd = false;
    }

    @Override
    public void clear() {
        endCorruptCopMoment();
        init();
    }
}
