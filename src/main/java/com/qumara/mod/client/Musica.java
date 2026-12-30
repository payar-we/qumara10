package com.qumara.mod.client;

import com.qumara.mod.Qumara;
import com.qumara.mod.entity.QumaraEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;

/** Musica de la batalla: se repite hasta que Qumara muere o te alejas. */
public class Musica extends AbstractTickableSoundInstance {
    private static Musica playing;

    private Musica() {
        super(SoundEvent.createVariableRangeEvent(Qumara.id("musica")), SoundSource.RECORDS, SoundInstance.createUnseededRandom());
        looping = true;
        relative = true;
        attenuation = SoundInstance.Attenuation.NONE;
        volume = 0.8f;
    }

    @Override
    public void tick() { }

    public static void update(Minecraft mc) {
        boolean fight = false;
        if (mc.level != null && mc.player != null) {
            for (Entity e : mc.level.entitiesForRendering()) {
                if (e instanceof QumaraEntity q && q.isAlive() && q.distanceTo(mc.player) < 120) fight = true;
            }
        }
        if (!fight) {
            if (playing != null) mc.getSoundManager().stop(playing);
            playing = null;
            return;
        }
        mc.getMusicManager().stopPlaying();
        if (playing == null || (!mc.isPaused() && mc.player.tickCount % 40 == 0 && !mc.getSoundManager().isActive(playing))) {
            playing = new Musica();
            mc.getSoundManager().play(playing);
        }
    }
}
