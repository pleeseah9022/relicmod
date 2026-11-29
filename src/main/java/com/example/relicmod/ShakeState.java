package com.example.relicmod;

import net.minecraft.world.phys.Vec3;

/** 땅 내려치기 화면 흔들림 상태 (클라이언트가 읽고, 엔티티 이벤트가 채워줘요) */
public class ShakeState {
    public static int ticksLeft = 0;
    public static int duration = 1;
    public static Vec3 origin = Vec3.ZERO;

    public static void start(Vec3 pos, int ticks) {
        origin = pos;
        duration = Math.max(1, ticks);
        ticksLeft = ticks;
    }
}
