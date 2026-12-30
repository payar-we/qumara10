package com.qumara.mod.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.qumara.mod.entity.FrutaEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Al llevar el pimpollo se ven tus dos manos levantandolo. */
@Mixin(ItemInHandRenderer.class)
public class ManosMixin {
    @Inject(method = "renderHandsWithItems", at = @At("HEAD"), cancellable = true)
    private void qumara$manos(float partialTicks, PoseStack pose, MultiBufferSource.BufferSource buffers,
                              LocalPlayer player, int light, CallbackInfo info) {
        if (FrutaEntity.carriedBy(player.level(), player) == null || player.isInvisible()) return;
        PlayerRenderer renderer = (PlayerRenderer) Minecraft.getInstance().getEntityRenderDispatcher()
                .<net.minecraft.client.player.AbstractClientPlayer>getRenderer(player);
        for (int side = -1; side <= 1; side += 2) {
            pose.pushPose();
            pose.translate(side * 0.5f, -0.75f, -0.75f);
            pose.mulPose(Axis.XP.rotationDegrees(-40f));
            pose.translate(side > 0 ? 0.375f : -0.375f, -0.1f, 0f);
            if (side > 0) renderer.renderRightHand(pose, buffers, light, player);
            else renderer.renderLeftHand(pose, buffers, light, player);
            pose.popPose();
        }
        buffers.endBatch();
        info.cancel();
    }
}
