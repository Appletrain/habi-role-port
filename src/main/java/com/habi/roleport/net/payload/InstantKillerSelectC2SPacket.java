package com.habi.roleport.net.payload;

import com.habi.roleport.HabiRolePort;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

/** 瞬杀师：背包点击玩家头像 C2S（瞬移到目标身后）。 */
public record InstantKillerSelectC2SPacket(UUID targetPlayer) implements CustomPacketPayload {
    public static final ResourceLocation PACKET_ID = HabiRolePort.id("instant_killer_select");
    public static final Type<InstantKillerSelectC2SPacket> ID = new Type<>(PACKET_ID);
    public static final StreamCodec<RegistryFriendlyByteBuf, InstantKillerSelectC2SPacket> CODEC =
            StreamCodec.ofMember(InstantKillerSelectC2SPacket::write, InstantKillerSelectC2SPacket::read);

    public void write(RegistryFriendlyByteBuf buf) {
        buf.writeUUID(targetPlayer);
    }

    public static InstantKillerSelectC2SPacket read(RegistryFriendlyByteBuf buf) {
        return new InstantKillerSelectC2SPacket(buf.readUUID());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
