package com.example.relicmod.network;

import com.example.relicmod.RelicMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public class ModNetwork {
    private static final String PROTOCOL = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(RelicMod.MODID, "main"),
            () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private static boolean registered;

    public static void register() {
        if (registered) return;
        registered = true;
        CHANNEL.registerMessage(0, ShakePacket.class, ShakePacket::encode, ShakePacket::decode, ShakePacket::handle);
    }

    /** 반경 40칸 안의 플레이어에게 화면 흔들림을 보내요 */
    public static void sendShake(ServerLevel level, Vec3 pos, int ticks) {
        CHANNEL.send(PacketDistributor.NEAR.with(
                        () -> new PacketDistributor.TargetPoint(pos.x, pos.y, pos.z, 40.0D, level.dimension())),
                new ShakePacket(pos.x, pos.y, pos.z, ticks));
    }
}
