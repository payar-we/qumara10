package com.qumara.mod.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.qumara.mod.Qumara;
import com.qumara.mod.entity.QumaraEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

/** Barra de vida de Qumara con sus tres nudos. */
public class BossHud {
    private static final ResourceLocation FULL = Qumara.id("textures/gui/boss_full.png");
    private static final ResourceLocation EMPTY = Qumara.id("textures/gui/boss_empty.png");
    // Posiciones en la textura de 512x128: vida 0, 25, 50, 75 y 100 %
    private static final int[] FILL = {116, 207, 307, 406, 502};
    private static final int[][] KNOTS = {{189, 229}, {289, 328}, {388, 428}};

    public static void render(GuiGraphics gui) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.options.hideGui) return;
        QumaraEntity boss = null;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof QumaraEntity q && q.isAlive() && q.distanceTo(mc.player) < 120) boss = q;
        }
        if (boss == null || mc.getCameraEntity() != mc.player) return;
        float health = Math.max(0f, Math.min(1f, boss.getHealth() / boss.getMaxHealth()));
        int part = Math.min(3, (int) (health * 4));
        int cut = Math.round(FILL[part] + (FILL[part + 1] - FILL[part]) * (health * 4 - part));

        float scale = Math.min(0.5f, gui.guiWidth() * 0.6f / 512f);
        gui.pose().pushPose();
        gui.pose().translate(gui.guiWidth() / 2f - 256 * scale, 4, 0);
        gui.pose().scale(scale, scale, 1f);
        RenderSystem.enableBlend();
        draw(gui, EMPTY, 0, 0, 512, 128);
        draw(gui, FULL, 0, 0, cut, 128);
        for (int i = 0; i < 3; i++) {
            boolean passed = health <= (i + 1) * 0.25f + 0.002f;
            draw(gui, passed ? EMPTY : FULL, KNOTS[i][0], 40, KNOTS[i][1] - KNOTS[i][0], 62);
        }
        RenderSystem.disableBlend();
        gui.pose().popPose();

        // Vida de los dinos: barras pequenas bajo la de Qumara
        int dinoY = 8 + Math.round(128 * scale) + (boss.buds() > 0 ? 32 : 0);
        int dw = Math.min(130, gui.guiWidth() / 3);
        int dh = dw * 54 / 382;
        int shown = 0;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof com.qumara.mod.entity.DinoEntity d) || !d.isAlive() || d.distanceTo(mc.player) > 120) continue;
            float life = Math.max(0f, Math.min(1f, d.getHealth() / d.getMaxHealth()));
            int cutPx = Math.round(59 + (373 - 59) * life); // trozo relleno de la textura
            int x = gui.guiWidth() / 2 - dw / 2;
            int y = dinoY + shown++ * (dh + 2);
            RenderSystem.enableBlend();
            gui.blit(Qumara.id("textures/gui/dino_empty.png"), x, y, dw, dh, 0f, 0f, 382, 54, 382, 54);
            gui.blit(Qumara.id("textures/gui/dino_full.png"), x, y, Math.round(dw * cutPx / 382f), dh, 0f, 0f, cutPx, 54, 382, 54);
            RenderSystem.disableBlend();
        }

        // Inconsciente: las frutas amarillas que faltan, bajo la barra
        int buds = boss.buds();
        if (buds > 0) {
            int y = 8 + Math.round(128 * scale);
            int x = gui.guiWidth() / 2 - buds * 26 / 2;
            RenderSystem.enableBlend();
            for (int i = 0; i < buds; i++) {
                boolean broken = i >= buds - boss.cracked();
                gui.blit(Qumara.id("textures/gui/" + (broken ? "fruta_rota" : "fruta_icono") + ".png"),
                        x + i * 26, y, 22, 29, 0f, 0f, 44, 58, 44, 58);
            }
            RenderSystem.disableBlend();
        }
    }

    private static void draw(GuiGraphics gui, ResourceLocation texture, int x, int y, int w, int h) {
        gui.blit(texture, x, y, w, h, x, y, w, h, 512, 128);
    }
}
