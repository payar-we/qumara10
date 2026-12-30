package com.qumara.mod;

import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;

/** Humo morado de polvora. */
public class Humo {
    public static final SimpleParticleType TIPO =
            Registry.register(BuiltInRegistries.PARTICLE_TYPE, Qumara.id("humo"), FabricParticleTypes.simple(true));

    public static void nube(ServerLevel level, double x, double y, double z, int count, double spread) {
        level.sendParticles(TIPO, x, y, z, count, spread, spread * 0.5, spread, 0.04);
    }
}
