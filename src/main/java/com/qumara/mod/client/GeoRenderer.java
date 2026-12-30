package com.qumara.mod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.qumara.mod.Qumara;
import com.qumara.mod.entity.Animated;
import com.qumara.mod.entity.AzaleaEntity;
import com.qumara.mod.entity.BulboEntity;
import com.qumara.mod.entity.QumaraEntity;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

public class GeoRenderer<T extends Entity & Animated> extends EntityRenderer<T> {
    private final String model;
    private final float scale;
    private final ResourceLocation texture;

    public GeoRenderer(EntityRendererProvider.Context context, String model, float scale) {
        super(context);
        this.model = model;
        this.scale = scale;
        this.texture = Qumara.id("textures/entity/" + model + ".png");
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return texture;
    }

    @Override
    public boolean shouldRender(T entity, Frustum frustum, double x, double y, double z) {
        return entity instanceof QumaraEntity || super.shouldRender(entity, frustum, x, y, z);
    }

    @Override
    public void render(T entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        // El dino esta bajo tierra hasta que le toca salir
        float buried = 0f;
        if (entity instanceof com.qumara.mod.entity.DinoEntity d && d.state() == com.qumara.mod.entity.DinoEntity.INTRO) {
            float t = d.stateTicks + partialTick;
            if (t < com.qumara.mod.entity.DinoEntity.RISE) return;
            buried = 5f * (1f - Mth.clamp((t - com.qumara.mod.entity.DinoEntity.RISE) / 35f, 0f, 1f));
        }
        Map<String, float[]> extra = new HashMap<>();
        int overlay = OverlayTexture.NO_OVERLAY;
        float bodyYaw = yaw;
        if (entity instanceof LivingEntity living) {
            bodyYaw = Mth.rotLerp(partialTick, living.yBodyRotO, living.yBodyRot);
            overlay = OverlayTexture.pack(OverlayTexture.u(0), OverlayTexture.v(living.hurtTime > 0));
        }
        if (entity instanceof AzaleaEntity zombie) {
            float swing = zombie.walkAnimation.position(partialTick);
            float amount = zombie.walkAnimation.speed(partialTick);
            float leg = Mth.cos(swing * 0.66f) * 60f * amount;
            extra.put("left_leg", new float[] {leg, 0, 0});
            extra.put("right_leg", new float[] {-leg, 0, 0});
            extra.put("left_arm", new float[] {80, 0, 0});
            extra.put("right_arm", new float[] {80, 0, 0});
            float headYaw = Mth.wrapDegrees(Mth.rotLerp(partialTick, zombie.yHeadRotO, zombie.yHeadRot) - bodyYaw);
            extra.put("head", new float[] {-zombie.getViewXRot(partialTick), -headYaw, 0});
        }

        if (entity instanceof QumaraEntity q && (q.state() == QumaraEntity.SWEEP || q.state() == QumaraEntity.CLOSE)) {
            int start = q.state() == QumaraEntity.CLOSE ? QumaraEntity.CLOSE_HIT - 10 : QumaraEntity.SWEEP_HIT - 10;
            float p = Mth.clamp((q.stateTicks + partialTick - start) / 24f, 0f, 1f);
            // Estira el brazo y lo recoge (4.o valor = escala)
            extra.put("right_arm", new float[] {0, 0, 0, 1f + 1.1f * Mth.sin(p * Mth.PI)});
        }
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180f - bodyYaw));
        if (entity instanceof BulboEntity) {
            float breath = 1f + Mth.sin((entity.tickCount + partialTick) * 0.1f) * 0.03f;
            pose.scale(breath, breath, breath);
        }
        if (entity instanceof QumaraEntity q && q.tired() > 0) {
            float breath = Mth.sin((q.tickCount + partialTick) * 0.2f) * 0.04f;
            pose.scale(1f - breath * 0.5f, 1f + breath, 1f - breath * 0.5f);
            GeoModel.red = 150;
            GeoModel.green = 225;
        }
        pose.translate(0f, -buried, 0f);
        float s = scale / 16f;
        pose.scale(s, s, s);
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
        GeoModel geo = GeoModel.get(model);
        if (entity instanceof QumaraEntity q && q.isAlive()
                && q.state() == QumaraEntity.INTRO && q.stateTicks < 60) {
            // Primero sale solo la mano desde la tierra (unidades del modelo)
            float up = Mth.clamp((q.stateTicks + partialTick) / 50f, 0f, 1f);
            pose.pushPose();
            pose.translate(0f, -150f + 70f * up, 0f);
            geo.renderPart("right_arm", pose, out, light, overlay, "idle_original", q.stateTicks / 20f);
            pose.popPose();
        } else {
            geo.render(pose, out, light, overlay, entity.animName(), entity.animSeconds(partialTick), extra);
        }
        GeoModel.red = 255;
        GeoModel.green = 255;
        pose.popPose();

        if (entity instanceof QumaraEntity boss && boss.isAlive()
                && boss.state() == QumaraEntity.SWEEP && boss.stateTicks < QumaraEntity.SWEEP_HIT) {
            float progress = (boss.stateTicks + partialTick) / QumaraEntity.SWEEP_HIT;
            drawDanger(pose, buffers, QumaraEntity.SWEEP_RADIUS, Math.min(1f, progress));
        }
        if (entity instanceof QumaraEntity q && q.isAlive() && q.state() == QumaraEntity.CLOSE
                && q.stateTicks < QumaraEntity.CLOSE_HIT) {
            drawDanger(pose, buffers, QumaraEntity.CLOSE_RADIUS,
                    Math.min(1f, (q.stateTicks + partialTick) / QumaraEntity.CLOSE_HIT));
        }
        super.render(entity, yaw, partialTick, pose, buffers, light);
    }

    /** Circulo rojo en el suelo antes del barrido: borde fijo y relleno que crece. */
    static void drawDanger(PoseStack pose, MultiBufferSource buffers, float r, float progress) {
        VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucent(Qumara.id("textures/entity/red.png")));
        ring(pose, out, r - 0.35f, r, 0.08f, 230);
        ring(pose, out, 0f, r * progress, 0.06f, 90);
    }

    private static void ring(PoseStack pose, VertexConsumer out, float inner, float outer, float y, int alpha) {
        PoseStack.Pose last = pose.last();
        int steps = 48;
        for (int i = 0; i < steps; i++) {
            float a = Mth.TWO_PI * i / steps;
            float b = Mth.TWO_PI * (i + 1) / steps;
            float[][] points = {
                {Mth.cos(a) * inner, Mth.sin(a) * inner}, {Mth.cos(a) * outer, Mth.sin(a) * outer},
                {Mth.cos(b) * outer, Mth.sin(b) * outer}, {Mth.cos(b) * inner, Mth.sin(b) * inner}
            };
            for (float[] p : points) {
                out.addVertex(last, p[0], y, p[1])
                        .setColor(255, 255, 255, alpha)
                        .setUv(0.5f, 0.5f)
                        .setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(LightTexture.FULL_BRIGHT)
                        .setNormal(last, 0f, 1f, 0f);
            }
        }
    }
}
