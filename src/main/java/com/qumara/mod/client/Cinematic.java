package com.qumara.mod.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.qumara.mod.Qumara;
import com.qumara.mod.entity.QumaraEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;

/** Cinematica de aparicion: una camara falsa gira alrededor del boss. */
public class Cinematic {
    private static QumaraEntity boss;
    private static ArmorStand camera;
    private static int lastSeen = -1;
    private static boolean hidden;
    private static int shot = -1;
    private static int mode; // INTRO o DINOS
    private static final int LOGO_W = 374, LOGO_H = 377;

    public static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            if (boss != null) mc.options.hideGui = hidden;
            boss = null;
            camera = null;
            return;
        }
        if (mc.isPaused()) return;
        if (boss == null) {
            for (Entity e : mc.level.entitiesForRendering()) {
                if (e instanceof QumaraEntity q && q.getId() * 100 + q.state() != lastSeen && q.isAlive()
                        && (q.state() == QumaraEntity.INTRO || q.state() == QumaraEntity.DINOS) && q.stateTicks < 40 && q.distanceTo(mc.player) < 120) {
                    boss = q;
                    mode = q.state();
                    lastSeen = q.getId() * 100 + mode;
                    camera = new ArmorStand(mc.level, q.getX(), q.getY(), q.getZ());
                    shot = -1;
                    move(true);
                    mc.setCameraEntity(camera);
                    hidden = mc.options.hideGui;
                    mc.options.hideGui = true; // sin armas, efectos ni barras
                    break;
                }
            }
            return;
        }
        boolean finished = boss.isRemoved() || boss.state() != mode
                || !mc.player.isAlive();
        if (finished) {
            mc.setCameraEntity(mc.player);
            mc.options.hideGui = hidden;
            boss = null;
            camera = null;
            return;
        }
        move(false);
    }

    private static void move(boolean first) {
        int t = boss.stateTicks;
        float yawRad = boss.getYRot() * Mth.DEG_TO_RAD;
        float front = yawRad + Mth.HALF_PI;
        Vec3 ahead = new Vec3(-Mth.sin(yawRad), 0, Mth.cos(yawRad));
        Vec3 right = new Vec3(-Mth.cos(yawRad), 0, -Mth.sin(yawRad));
        int now = t < 60 ? 0 : t < 108 ? 1 : t < 165 ? 2 : t < 240 ? 3 : 4;
        if (mode == QumaraEntity.INTRO) {
            first = first || now != shot; // cambio de plano: corte limpio
            shot = now;
        }
        Vec3 look;
        Vec3 eye;
        if (mode == QumaraEntity.DINOS) {
            now = t < 45 ? 10 : t < 130 ? 11 : 12;
            first = first || now != shot;
            shot = now;
            Vec3 dinos = boss.position().add(ahead.scale(21));
            if (now == 10) {        // Qumara grita
                look = boss.position().add(ahead.scale(5)).add(0, 15, 0);
                eye = look.add(ahead.scale(24)).add(right.scale(8)).add(0, 8, 0);
            } else if (now == 11) { // los dinos salen y rugen
                look = dinos.add(0, 2.5, 0);
                eye = dinos.add(ahead.scale(19)).add(right.scale(9)).add(0, 4, 0);
            } else {                // caminan hacia delante
                look = dinos.add(ahead.scale(5)).add(0, 2.5, 0);
                eye = dinos.add(ahead.scale(26)).add(0, 3.5, 0);
            }
        } else if (now == 0) {          // solo la mano
            look = boss.position().add(right.scale(4.3)).add(ahead.scale(3.7)).add(0, 3.5, 0);
            eye = look.add(ahead.scale(17)).add(right.scale(5)).add(0, 2, 0);
        } else if (now == 1 || now == 3) {   // el cuerpo, la camara gira
            float p = now == 1 ? (t - 60) / 48f : (t - 165) / 75f;
            float angle = now == 1 ? front + 0.9f - 0.7f * p : front - 0.8f + 0.7f * p;
            look = boss.position().add(0, 11, 0);
            eye = boss.position().add(Mth.cos(angle) * 40, 8 + 6 * p, Mth.sin(angle) * 40);
        } else if (now == 2) {   // rugido: arriba de el, viendo su cara
            look = boss.position().add(ahead.scale(5)).add(0, 15, 0);
            eye = look.add(ahead.scale(19)).add(0, 15, 0);
            eye = eye.add((boss.level().random.nextFloat() - 0.5f) * 1.0, 0, (boss.level().random.nextFloat() - 0.5f) * 1.0);
        } else {                 // de frente: Qumara a la derecha, logo a la izquierda
            look = boss.position().add(right.scale(18)).add(0, 14, 0);
            eye = look.add(ahead.scale(48)).add(0, 3, 0);
        }
        // Si hay una pared en medio, acerca la camara
        var hit = boss.level().clip(new net.minecraft.world.level.ClipContext(look, eye,
                net.minecraft.world.level.ClipContext.Block.VISUAL,
                net.minecraft.world.level.ClipContext.Fluid.NONE, boss));
        eye = look.add(hit.getLocation().subtract(look).scale(0.9));
        Vec3 d = look.subtract(eye);
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90f;
        float pitch = (float) -(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG);
        double y = eye.y - camera.getEyeHeight();

        float oldYaw = first ? yaw : camera.getYRot();
        camera.xo = first ? eye.x : camera.getX();
        camera.yo = first ? y : camera.getY();
        camera.zo = first ? eye.z : camera.getZ();
        camera.xOld = camera.xo;
        camera.yOld = camera.yo;
        camera.zOld = camera.zo;
        camera.xRotO = first ? pitch : camera.getXRot();
        yaw = oldYaw + Mth.wrapDegrees(yaw - oldYaw);
        camera.yRotO = oldYaw;
        camera.yHeadRotO = oldYaw;
        camera.setPos(eye.x, y, eye.z);
        camera.setYRot(yaw);
        camera.setXRot(pitch);
        camera.yHeadRot = yaw;
    }

    public static void overlay(GuiGraphics gui) {
        if (boss == null) return;
        Minecraft mc = Minecraft.getInstance();
        int w = gui.guiWidth();
        int h = gui.guiHeight();
        RenderSystem.enableBlend();
        if (mode == QumaraEntity.INTRO && boss.stateTicks >= 110 && boss.stateTicks < 165) {
            gui.blit(Qumara.id("textures/gui/baba.png"), 0, 0, w, h, 0f, 0f, 256, 144, 256, 144);
        }
        if (mode == QumaraEntity.INTRO && boss.stateTicks >= 250) {
            int lw = Math.min(h / 2, w * 3 / 10);
            int lh = lw * LOGO_H / LOGO_W;
            gui.blit(Qumara.id("textures/gui/logo.png"), 8, (h - lh) / 2, lw, lh, 0f, 0f, LOGO_W, LOGO_H, LOGO_W, LOGO_H);
        }
        RenderSystem.disableBlend();
    }
}
