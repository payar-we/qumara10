package com.qumara.mod.client;

import net.fabricmc.fabric.api.client.particle.v1.FabricSpriteProvider;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/** Bocanadas que crecen, giran, frenan, suben y se desvanecen. */
public class HumoParticle extends TextureSheetParticle {
    private final SpriteSet sprites;
    private final float size;
    private final float spin;

    private HumoParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites) {
        super(level, x, y, z);
        this.sprites = sprites;
        this.xd = vx;
        this.yd = vy * 0.4 + 0.012;
        this.zd = vz;
        this.friction = 0.92f;
        this.gravity = -0.01f;
        this.lifetime = 45 + random.nextInt(35);
        this.size = 0.5f + random.nextFloat() * 0.6f;
        this.spin = (random.nextFloat() - 0.5f) * 0.05f;
        this.roll = this.oRoll = random.nextFloat() * 6.28f;
        float shade = 0.75f + random.nextFloat() * 0.35f;
        setColor(Math.min(1f, 0.46f * shade), 0.10f * shade, Math.min(1f, 0.66f * shade));
        this.quadSize = size * 0.5f;
        this.alpha = 0f;
        setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        if (!isAlive()) return;
        float p = age / (float) lifetime;
        quadSize = size * (0.5f + 1.8f * (float) Math.sqrt(p));
        alpha = 0.8f * Math.min(1f, p * 6f) * (1f - p);
        oRoll = roll;
        roll += spin;
        setSpriteFromAge(sprites);
    }

    @Override
    public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }

    public static ParticleProvider<SimpleParticleType> provider(FabricSpriteProvider sprites) {
        return (type, level, x, y, z, vx, vy, vz) -> (Particle) new HumoParticle(level, x, y, z, vx, vy, vz, sprites);
    }
}
