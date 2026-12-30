package com.qumara.mod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** El cliente pide lanzar la fruta que lleva. */
public record Lanzar() implements CustomPacketPayload {
    public static final Type<Lanzar> TYPE = new Type<>(Qumara.id("lanzar"));
    public static final StreamCodec<RegistryFriendlyByteBuf, Lanzar> CODEC = StreamCodec.unit(new Lanzar());

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
