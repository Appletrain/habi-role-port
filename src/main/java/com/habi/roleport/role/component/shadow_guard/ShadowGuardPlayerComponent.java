package com.habi.roleport.role.component.shadow_guard;

import com.habi.roleport.HabiRolePort;
import com.habi.roleport.role.catalog.ShadowGuardRole;
import com.habi.roleport.role.component.PortComponents;
import io.wifi.starrailexpress.api.RoleComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.Enchantments;
import org.agmas.noellesroles.utils.RoleUtils;
import org.jetbrains.annotations.NotNull;
import org.ladysnake.cca.api.v3.component.tick.ServerTickingComponent;

/** 暗卫：熄灯时免疫黑暗/失明，获得夜视与一把临时击退木锄。 */
public class ShadowGuardPlayerComponent implements RoleComponent, ServerTickingComponent {
    private final Player player;
    private boolean inBlackout;
    private int blackoutRemaining;
    private int hoeSlot = -1;

    public ShadowGuardPlayerComponent(Player player) {
        this.player = player;
    }

    @Override
    public Player getPlayer() {
        return player;
    }

    @Override
    public void init() {
        inBlackout = false;
        blackoutRemaining = 0;
        hoeSlot = -1;
        removeKnockbackHoe();
        sync();
    }

    @Override
    public void clear() {
        init();
    }

    public void sync() {
        if (!player.level().isClientSide) {
            PortComponents.sync(PortComponents.SHADOW_GUARD, player);
        }
    }

    @Override
    public void serverTick() {
        if (player.level().isClientSide) {
            return;
        }
        SREGameWorldComponent world = SREGameWorldComponent.KEY.get(player.level());
        if (world == null
                || !world.isRunning()
                || ShadowGuardRole.INSTANCE == null
                || !world.isRole(player, ShadowGuardRole.INSTANCE)
                || !GameUtils.isPlayerAliveAndSurvival(player)) {
            if (inBlackout) {
                onBlackoutEnd();
            }
            return;
        }

        boolean hasBlackoutEffect =
                player.hasEffect(MobEffects.DARKNESS) || player.hasEffect(MobEffects.BLINDNESS);

        if (hasBlackoutEffect && !inBlackout) {
            onBlackoutStart();
        }

        if (player.hasEffect(MobEffects.DARKNESS)) {
            player.removeEffect(MobEffects.DARKNESS);
        }
        if (player.hasEffect(MobEffects.BLINDNESS)) {
            player.removeEffect(MobEffects.BLINDNESS);
        }

        if (inBlackout) {
            blackoutRemaining--;
            if (!player.hasEffect(MobEffects.NIGHT_VISION)
                    || player.getEffect(MobEffects.NIGHT_VISION).getDuration() < 20) {
                player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 60, 0, false, false, true));
            }
            if (blackoutRemaining <= 0) {
                onBlackoutEnd();
            }
        }
    }

    private void onBlackoutStart() {
        inBlackout = true;
        blackoutRemaining = 400;
        player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 400, 0, false, false, true));
        giveKnockbackHoe();
        sync();
    }

    private void onBlackoutEnd() {
        inBlackout = false;
        blackoutRemaining = 0;
        removeKnockbackHoe();
        sync();
    }

    private void giveKnockbackHoe() {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        try {
            ItemStack hoe = new ItemStack(Items.WOODEN_HOE);
            hoe.set(DataComponents.MAX_DAMAGE, 2);
            hoe.set(DataComponents.DAMAGE, 0);

            var enchantmentRegistry =
                    serverPlayer.level().registryAccess().registryOrThrow(Registries.ENCHANTMENT);
            enchantmentRegistry.holders()
                    .filter(holder -> holder.is(Enchantments.KNOCKBACK))
                    .findFirst()
                    .ifPresent(holder -> hoe.enchant(holder, 2));

            CompoundTag tag = CustomData.EMPTY.copyTag();
            tag.putBoolean("shadow_guard_hoe", true);
            hoe.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));

            if (!RoleUtils.insertStackInFreeSlot(serverPlayer, hoe)
                    && !serverPlayer.getInventory().add(hoe)) {
                serverPlayer.drop(hoe, false);
            }
        } catch (RuntimeException e) {
            HabiRolePort.LOGGER.error("[shadow_guard] failed to give knockback hoe", e);
        }
    }

    private void removeKnockbackHoe() {
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (ShadowGuardHoeHandler.isShadowGuardHoe(stack)) {
                inv.setItem(i, ItemStack.EMPTY);
            }
        }
        if (player instanceof ServerPlayer sp
                && sp.containerMenu != null
                && ShadowGuardHoeHandler.isShadowGuardHoe(sp.containerMenu.getCarried())) {
            sp.containerMenu.setCarried(ItemStack.EMPTY);
        }
        hoeSlot = -1;
    }

    @Override
    public boolean shouldSyncWith(ServerPlayer viewer) {
        return viewer == player;
    }

    @Override
    public void writeToSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        tag.putBoolean("inBlackout", inBlackout);
        tag.putInt("blackoutRemaining", blackoutRemaining);
        tag.putInt("hoeSlot", hoeSlot);
    }

    @Override
    public void readFromSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        inBlackout = tag.contains("inBlackout") && tag.getBoolean("inBlackout");
        if (tag.contains("blackoutRemaining")) {
            blackoutRemaining = tag.getInt("blackoutRemaining");
        }
        if (tag.contains("hoeSlot")) {
            hoeSlot = tag.getInt("hoeSlot");
        }
    }
}
