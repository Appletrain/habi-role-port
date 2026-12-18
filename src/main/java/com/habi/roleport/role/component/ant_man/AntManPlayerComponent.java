package com.habi.roleport.role.component.ant_man;

import com.habi.roleport.HabiRolePort;
import com.habi.roleport.role.catalog.AntManRole;
import com.habi.roleport.role.component.PortComponents;
import io.wifi.starrailexpress.api.RoleComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;
import org.ladysnake.cca.api.v3.component.sync.AutoSyncedComponent;
import org.ladysnake.cca.api.v3.component.tick.ServerTickingComponent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * 蚁人：巨大化（周围他人 1.35x）/ 缩小化（自己 0.55x）。
 * 使用按施法者 UUID 隔离的属性修饰符与精准受影响玩家集合，互不干扰多蚁人。
 */
public class AntManPlayerComponent implements RoleComponent, ServerTickingComponent, AutoSyncedComponent {
    public static final int SKILL_COOLDOWN_SECONDS = 90;
    public static final int SKILL_DURATION_TICKS = 45 * 20;
    public static final double SKILL_RADIUS = 8.0;

    public enum SkillType {
        GIGANTIFY,
        SHRINK
    }

    private final Player player;
    private SkillType currentSkillType = SkillType.GIGANTIFY;
    private SkillType activeSkillType = SkillType.GIGANTIFY;
    private boolean skillActive;
    private int activeTicks;
    private final Set<UUID> affectedPlayers = new HashSet<>();

    public AntManPlayerComponent(Player player) {
        this.player = player;
    }

    @Override
    public Player getPlayer() {
        return player;
    }

    private ResourceLocation gigantifyModifierId() {
        return HabiRolePort.id("ant_man_gigantify_" + player.getUUID());
    }

    private ResourceLocation shrinkModifierId() {
        return HabiRolePort.id("ant_man_shrink_" + player.getUUID());
    }

    @Override
    public void init() {
        currentSkillType = SkillType.GIGANTIFY;
        activeSkillType = SkillType.GIGANTIFY;
        skillActive = false;
        activeTicks = 0;
        removeScaleModifiers();
        sync();
    }

    @Override
    public void clear() {
        init();
    }

    public void sync() {
        if (!player.level().isClientSide) {
            PortComponents.sync(PortComponents.ANT_MAN, player);
        }
    }

    public void toggleSkill() {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        if (currentSkillType == SkillType.GIGANTIFY) {
            currentSkillType = SkillType.SHRINK;
            serverPlayer.displayClientMessage(
                    Component.translatable("message.habi_role_port.ant_man.skill_switched.shrink")
                            .withStyle(ChatFormatting.AQUA),
                    true);
        } else {
            currentSkillType = SkillType.GIGANTIFY;
            serverPlayer.displayClientMessage(
                    Component.translatable("message.habi_role_port.ant_man.skill_switched.gigantify")
                            .withStyle(ChatFormatting.AQUA),
                    true);
        }
        sync();
    }

    public boolean useSkill() {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return false;
        }
        if (skillActive) {
            removeScaleModifiers();
        }

        skillActive = true;
        activeTicks = SKILL_DURATION_TICKS;
        activeSkillType = currentSkillType;

        if (currentSkillType == SkillType.GIGANTIFY) {
            serverPlayer.displayClientMessage(
                    Component.translatable("message.habi_role_port.ant_man.skill_activated.gigantify")
                            .withStyle(ChatFormatting.GOLD),
                    true);
            applySkillEffect(SkillType.GIGANTIFY);
        } else {
            serverPlayer.displayClientMessage(
                    Component.translatable("message.habi_role_port.ant_man.skill_activated.shrink")
                            .withStyle(ChatFormatting.GOLD),
                    true);
            applySkillEffect(SkillType.SHRINK);
        }
        sync();
        return true;
    }

    private void applySkillEffect(SkillType skillType) {
        float scale = skillType == SkillType.GIGANTIFY ? 1.35f : 0.55f;
        ResourceLocation modifierId =
                skillType == SkillType.GIGANTIFY ? gigantifyModifierId() : shrinkModifierId();
        String messageKey = skillType == SkillType.GIGANTIFY
                ? "message.habi_role_port.ant_man.affected_by_gigantify"
                : "message.habi_role_port.ant_man.affected_by_shrink";

        for (Player otherPlayer : player.level().players()) {
            if (otherPlayer.level() != player.level() || !PlayerParticipation.isActive(otherPlayer)) {
                continue;
            }
            if (player.distanceTo(otherPlayer) > SKILL_RADIUS) {
                continue;
            }
            if (skillType == SkillType.GIGANTIFY && otherPlayer.getUUID().equals(player.getUUID())) {
                continue;
            }
            if (skillType == SkillType.SHRINK && !otherPlayer.getUUID().equals(player.getUUID())) {
                continue;
            }
            applyScaleModifier(otherPlayer, scale, modifierId, messageKey, skillType);
        }
    }

    private void applyScaleModifier(
            Player target, float scale, ResourceLocation modifierId, String messageKey, SkillType skillType) {
        if (!(target instanceof ServerPlayer serverTarget)) {
            return;
        }
        float scaleChange = scale - 1.0f;
        var scaleAttribute = target.getAttribute(Attributes.SCALE);
        if (scaleAttribute != null) {
            scaleAttribute.removeModifier(gigantifyModifierId());
            scaleAttribute.removeModifier(shrinkModifierId());
            scaleAttribute.addTransientModifier(new AttributeModifier(
                    modifierId, scaleChange, AttributeModifier.Operation.ADD_VALUE));
            affectedPlayers.add(serverTarget.getUUID());
        }
        ChatFormatting color =
                skillType == SkillType.GIGANTIFY ? ChatFormatting.YELLOW : ChatFormatting.LIGHT_PURPLE;
        serverTarget.displayClientMessage(Component.translatable(messageKey).withStyle(color), true);
    }

    private void removeScaleModifiers() {
        if (affectedPlayers.isEmpty()) {
            return;
        }
        ResourceLocation gigId = gigantifyModifierId();
        ResourceLocation shrinkId = shrinkModifierId();
        MinecraftServer server = player.getServer();
        for (UUID targetId : new ArrayList<>(affectedPlayers)) {
            Player target = server != null
                    ? server.getPlayerList().getPlayer(targetId)
                    : player.level().getPlayerByUUID(targetId);
            if (target == null) {
                continue;
            }
            var scaleAttribute = target.getAttribute(Attributes.SCALE);
            if (scaleAttribute != null) {
                scaleAttribute.removeModifier(gigId);
                scaleAttribute.removeModifier(shrinkId);
            }
        }
        affectedPlayers.clear();
    }

    @Override
    public void serverTick() {
        if (player.level().isClientSide()) {
            return;
        }
        SREGameWorldComponent gameWorld = SREGameWorldComponent.KEY.get(player.level());
        if (gameWorld == null
                || !gameWorld.isRunning()
                || AntManRole.INSTANCE == null
                || !gameWorld.isRole(player, AntManRole.INSTANCE)
                || !PlayerParticipation.isActive(player)) {
            if (skillActive) {
                skillActive = false;
                activeTicks = 0;
                removeScaleModifiers();
                sync();
            }
            return;
        }

        if (skillActive) {
            activeTicks--;
            if (activeTicks <= 0) {
                skillActive = false;
                activeTicks = 0;
                removeScaleModifiers();
                String endKey = activeSkillType == SkillType.GIGANTIFY
                        ? "message.habi_role_port.ant_man.skill_ended.gigantify"
                        : "message.habi_role_port.ant_man.skill_ended.shrink";
                player.displayClientMessage(
                        Component.translatable(endKey).withStyle(ChatFormatting.GOLD), true);
                sync();
            }
        }
    }

    public SkillType getCurrentSkillType() {
        return currentSkillType;
    }

    public boolean isSkillActive() {
        return skillActive;
    }

    @Override
    public boolean shouldSyncWith(ServerPlayer viewer) {
        return viewer == player;
    }

    @Override
    public void writeToSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        tag.putBoolean("skillActive", skillActive);
        tag.putInt("activeTicks", activeTicks);
        tag.putString("currentSkillType", currentSkillType.name());
        tag.putString("activeSkillType", activeSkillType.name());
    }

    @Override
    public void readFromSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        skillActive = tag.getBoolean("skillActive");
        activeTicks = tag.getInt("activeTicks");
        try {
            currentSkillType = SkillType.valueOf(tag.getString("currentSkillType"));
        } catch (IllegalArgumentException e) {
            currentSkillType = SkillType.GIGANTIFY;
        }
        try {
            activeSkillType = SkillType.valueOf(tag.getString("activeSkillType"));
        } catch (IllegalArgumentException e) {
            activeSkillType = SkillType.GIGANTIFY;
        }
    }

    @Override
    public void writeToNbt(CompoundTag tag, HolderLookup.Provider registryLookup) {
        writeToSyncNbt(tag, registryLookup);
        ListTag list = new ListTag();
        for (UUID id : affectedPlayers) {
            list.add(StringTag.valueOf(id.toString()));
        }
        tag.put("affectedPlayers", list);
    }

    @Override
    public void readFromNbt(CompoundTag tag, HolderLookup.Provider registryLookup) {
        readFromSyncNbt(tag, registryLookup);
        affectedPlayers.clear();
        if (tag.contains("affectedPlayers", Tag.TAG_LIST)) {
            ListTag list = tag.getList("affectedPlayers", Tag.TAG_STRING);
            for (int i = 0; i < list.size(); i++) {
                try {
                    affectedPlayers.add(UUID.fromString(list.getString(i)));
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
    }
}
