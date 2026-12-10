package com.habi.roleport.net.payload;

import com.habi.roleport.HabiRolePort;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

/** 静语者：背包点击玩家头像 C2S。 */
public record SilencerSelectC2SPacket(UUID targetPlayer) implements CustomPacketPayload {
    public static final ResourceLocation PACKET_ID = HabiRolePort.id("silencer_select");
    public static final Type<SilencerSelectC2SPacket> ID = new Type<>(PACKET_ID);
    public static final StreamCodec<RegistryFriendlyByteBuf, SilencerSelectC2SPacket> CODEC =
            StreamCodec.ofMember(SilencerSelectC2SPacket::write, SilencerSelectC2SPacket::read);

    public void write(RegistryFriendlyByteBuf buf) {
        buf.writeUUID(targetPlayer);
    }

    public static SilencerSelectC2SPacket read(RegistryFriendlyByteBuf buf) {
        return new SilencerSelectC2SPacket(buf.readUUID());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
