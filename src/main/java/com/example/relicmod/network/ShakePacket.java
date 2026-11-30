package com.example.relicmod.network;

import com.example.relicmod.ShakeState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 서버 → 클라이언트: 화면 흔들림 시작 */
public class ShakePacket {
    private final double x;
    private final double y;
    private final double z;
    private final int ticks;

    public ShakePacket(double x, double y, double z, int ticks) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.ticks = ticks;
    }

    public static void encode(ShakePacket msg, FriendlyByteBuf buf) {
        buf.writeDouble(msg.x);
        buf.writeDouble(msg.y);
        buf.writeDouble(msg.z);
        buf.writeInt(msg.ticks);
    }

    public static ShakePacket decode(FriendlyByteBuf buf) {
        return new ShakePacket(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readInt());
    }

    public static void handle(ShakePacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> ShakeState.start(new Vec3(msg.x, msg.y, msg.z), msg.ticks));
        ctx.get().setPacketHandled(true);
    }
}
