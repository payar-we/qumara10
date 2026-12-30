package com.qumara.mod.mixin;

import com.qumara.mod.entity.QumaraEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** El gancho empuja mas fuerte y sirve para soltarse del agarre de Qumara. */
@Pseudo
@Mixin(targets = "net.mindssafio.gancho.Lanzar", remap = false)
public class GanchoMixin {
    @ModifyVariable(method = "empujar", at = @At("HEAD"), argsOnly = true, remap = false)
    private static Vec3 qumara$fuerte(Vec3 v) {
        return v.multiply(1.6, 1.25, 1.6);
    }

    @Inject(method = "empujar", at = @At("HEAD"), remap = false)
    private static void qumara$soltar(Player player, Vec3 v, CallbackInfo info) {
        if (!(player instanceof ServerPlayer server)) return;
        for (QumaraEntity boss : server.serverLevel().getEntitiesOfClass(QumaraEntity.class, player.getBoundingBox().inflate(160))) {
            boss.free(player);
        }
    }
}
