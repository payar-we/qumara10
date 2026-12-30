package com.qumara.mod.client;

import com.qumara.mod.Lanzar;
import com.qumara.mod.Qumara;
import com.qumara.mod.Salto;
import com.qumara.mod.entity.FrutaEntity;
import com.qumara.mod.entity.QumaraEntity;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Agarre de Qumara (arrastre y barra) y brazos en primera persona al llevar la fruta. */
public class AgarreHud {
    private static QumaraEntity holder;
    private static int roar; // ticks que quedan de temblor y borde blanco

    /** Antes de cada tick: agarrado no puedes andar ni saltar (las pulsaciones si cuentan). */
    public static void block(Minecraft mc) {
        // Con fruta encima, clic derecho la lanza
        if (mc.player != null && mc.level != null && mc.screen == null && FrutaEntity.carriedBy(mc.level, mc.player) != null) {
            while (mc.options.keyUse.consumeClick()) ClientPlayNetworking.send(new Lanzar());
        }
        if (holder == null || holder.state() != QumaraEntity.GRAB) return;
        var o = mc.options;
        o.keyUp.setDown(false);
        o.keyDown.setDown(false);
        o.keyLeft.setDown(false);
        o.keyRight.setDown(false);
        o.keyJump.setDown(false);
        o.keySprint.setDown(false);
    }

    public static void tick(Minecraft mc) {
        holder = null;
        if (mc.level == null || mc.player == null) return;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof QumaraEntity q && q.isAlive() && q.state() == QumaraEntity.POUND
                    && q.stateTicks >= 28 && q.stateTicks < 44 && q.distanceTo(mc.player) < 60 && !mc.isPaused()) {
                float force = (44 - q.stateTicks) * 0.22f * (q.stateTicks % 2 == 0 ? 1f : -1f);
                mc.player.setXRot(mc.player.getXRot() + force);
                mc.player.setYRot(mc.player.getYRot() + force * 0.6f);
            }
        }
        if (roar > 0 && !mc.isPaused()) roar--;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof QumaraEntity q && q.isAlive() && (q.state() == QumaraEntity.ROAR || q.state() == QumaraEntity.DINOS)
                    && q.stateTicks >= 5 && q.stateTicks < 45 && q.distanceTo(mc.player) < 90 && !mc.isPaused()) {
                roar = 45 - q.stateTicks;
                float force = Math.min(2.5f, roar * 0.08f) * (q.stateTicks % 2 == 0 ? 1f : -1f);
                mc.player.setXRot(mc.player.getXRot() + force);
                mc.player.setYRot(mc.player.getYRot() + force * 0.7f);
            }
        }
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof QumaraEntity q && q.isAlive() && q.state() == QumaraEntity.GRAB && q.held() == mc.player.getId()) holder = q;
        }
        while (mc.options.keyJump.consumeClick()) {
            if (holder != null) ClientPlayNetworking.send(new Salto());
        }
        if (holder == null || mc.isPaused()) return;
        // Te jala hasta su mano y te sujeta alli
        float yaw = holder.getYRot() * net.minecraft.util.Mth.DEG_TO_RAD;
        Vec3 ahead = new Vec3(-net.minecraft.util.Mth.sin(yaw), 0, net.minecraft.util.Mth.cos(yaw));
        Vec3 right = new Vec3(-net.minecraft.util.Mth.cos(yaw), 0, -net.minecraft.util.Mth.sin(yaw));
        Vec3 hand = holder.position().add(ahead.scale(11.7)).add(right.scale(5.0)).add(0, 12, 0);
        Vec3 pull = hand.subtract(mc.player.position()).scale(0.2);
        if (pull.length() > 0.2) pull = pull.normalize().scale(0.2); // jala despacio
        mc.player.setDeltaMovement(pull);
    }

    public static void render(GuiGraphics gui) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        int w = gui.guiWidth();
        int h = gui.guiHeight();
        if (roar > 0) {
            com.mojang.blaze3d.systems.RenderSystem.enableBlend();
            gui.setColor(1f, 1f, 1f, Math.min(1f, roar / 15f));
            gui.blit(Qumara.id("textures/gui/borde.png"), 0, 0, w, h, 0f, 0f, 128, 128, 128, 128);
            gui.setColor(1f, 1f, 1f, 1f);
            com.mojang.blaze3d.systems.RenderSystem.disableBlend();
        }
        if (holder != null) {
            int done = holder.presses();
            boolean down = mc.level.getGameTime() % 8 < 4; // el boton late
            int bw = down ? 112 : 120;
            int bh = down ? 31 : 33;
            int y = h / 2 + 24;
            gui.blit(Qumara.id("textures/gui/boton.png"), w / 2 - bw / 2, y + (33 - bh) / 2, bw, bh, 0f, 0f, 160, 44, 160, 44);
            gui.fill(w / 2 - 60, y + 36, w / 2 + 60, y + 40, 0xFF444444);
            gui.fill(w / 2 - 60, y + 36, w / 2 - 60 + 120 * done / QumaraEntity.PRESSES, y + 40, 0xFFFF5FB0);
            gui.drawCenteredString(mc.font, Component.translatable("qumara.soltar"), w / 2, y + 45, 0xFFFFFF);
        }
    }
}
